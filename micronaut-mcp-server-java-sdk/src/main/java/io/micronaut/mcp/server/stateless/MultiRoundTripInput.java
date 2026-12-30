/*
 * Copyright 2017-2025 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.mcp.server.stateless;

import io.micronaut.core.annotation.Internal;
import io.micronaut.json.JsonMapper;
import io.micronaut.json.tree.JsonNode;
import io.micronaut.mcp.server.context.InputRequiredException;
import io.micronaut.mcp.server.context.McpInputRequester;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities;
import io.modelcontextprotocol.modern.McpSchema.ResultType;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The input a method gets from the client over the runs of one request. A run ends at the first question the client has
 * not answered. The client then sends the request again, with the answer and with the state of the earlier runs, which
 * holds the earlier answers, since the server keeps nothing between requests. Each run asks the same questions in the
 * same order, so an answer belongs to the question with the same position.
 *
 * <p>The state is signed by the server, so the client cannot change the answers it already gave, and it holds a digest of
 * the parameters of the request and of each question. An answer is therefore only used for the question it was given to,
 * and a state only with the request it was issued for.</p>
 *
 * @see <a href="https://modelcontextprotocol.io/specification/2026-07-28/basic/patterns/mrtr">Multi round-trip requests</a>
 */
@Internal
final class MultiRoundTripInput implements McpInputRequester {
    static final String KEY_INPUT_RESPONSES = "inputResponses";
    static final String KEY_REQUEST_STATE = "requestState";
    private static final String KEY_INPUT_REQUESTS = "inputRequests";
    private static final String KEY_PREFIX = "input-";
    private static final String KEY_META = "_meta";
    private static final String KEY_MODE = "mode";
    private static final String STATE_PARAMS = "p";
    private static final String STATE_QUESTION = "q";
    private static final String STATE_ANSWERS = "a";

    private final JsonMapper jsonMapper;
    private final McpJsonMapper mcpJsonMapper;
    private final ClientCapabilities capabilities;
    private final String paramsDigest;
    private final Map<?, ?> responses;
    private final @Nullable String askedQuestion;
    private final List<Answer> answers;
    private int position;
    private @Nullable Question pending;

    /**
     * @param params The parameters of the request, with the state as the server issued it
     * @throws McpException if the state was issued for other parameters
     */
    MultiRoundTripInput(JsonMapper jsonMapper, McpJsonMapper mcpJsonMapper, ClientCapabilities capabilities, Map<?, ?> params) {
        this.jsonMapper = jsonMapper;
        this.mcpJsonMapper = mcpJsonMapper;
        this.capabilities = capabilities;
        Map<Object, @Nullable Object> own = new LinkedHashMap<>(params);
        own.remove(KEY_META);
        own.remove(KEY_INPUT_RESPONSES);
        own.remove(KEY_REQUEST_STATE);
        this.paramsDigest = JsonTrees.digest(own);
        this.responses = params.get(KEY_INPUT_RESPONSES) instanceof Map<?, ?> map ? map : Map.of();
        this.answers = new ArrayList<>();
        this.askedQuestion = params.get(KEY_REQUEST_STATE) instanceof String state ? readState(state) : null;
    }

    private @Nullable String readState(String state) {
        JsonNode tree;
        try {
            tree = jsonMapper.readValue(state, JsonNode.class);
        } catch (IOException e) {
            // The signature was valid, so another version of the server wrote it
            throw invalidState();
        }
        if (tree == null || !tree.isObject() || !(JsonTrees.toMap(tree) instanceof Map<?, ?> fields)
            || !(fields.get(STATE_ANSWERS) instanceof List<?> earlier) || !paramsDigest.equals(fields.get(STATE_PARAMS))) {
            throw invalidState();
        }
        for (Object answer : earlier) {
            if (!(answer instanceof List<?> pair) || pair.size() != 2 || !(pair.get(0) instanceof String question)) {
                throw invalidState();
            }
            answers.add(new Answer(question, pair.get(1)));
        }
        return fields.get(STATE_QUESTION) instanceof String question ? question : null;
    }

    private static McpException invalidState() {
        return McpException.invalidParams("requestState was not issued for this request");
    }

    @Override
    public McpSchema.ElicitResult elicit(McpSchema.ElicitRequest request) {
        boolean url = request instanceof McpSchema.ElicitUrlRequest;
        if (url ? !capabilities.supportsElicitationUrl() : !capabilities.supportsElicitationForm()) {
            throw new UnsupportedOperationException("The client does not support elicitation in " + (url ? "URL" : "form") + " mode");
        }
        Map<String, @Nullable Object> params = params(request);
        // The SDK reads the mode to check that the client supports it
        params.put(KEY_MODE, url ? McpSchema.ElicitUrlRequest.MODE : "form");
        // Replaced by the key of the input request
        params.remove("elicitationId");
        return answer(McpSchema.METHOD_ELICITATION_CREATE, params, McpSchema.ElicitResult.class);
    }

    @Override
    public McpSchema.CreateMessageResult sample(McpSchema.CreateMessageRequest request) {
        if (!capabilities.supportsSampling()) {
            throw new UnsupportedOperationException("The client does not support sampling");
        }
        return answer(McpSchema.METHOD_SAMPLING_CREATE_MESSAGE, params(request), McpSchema.CreateMessageResult.class);
    }

    private Map<String, @Nullable Object> params(McpSchema.Request request) {
        try {
            return JsonTrees.toMap(jsonMapper.writeValueToTree(request));
        } catch (IOException e) {
            throw new IllegalArgumentException("The request for input cannot be written as JSON", e);
        }
    }

    private synchronized <T> T answer(String method, Map<String, @Nullable Object> params, Class<T> type) {
        if (pending != null) {
            // The method caught the exception that ends its run, or asks from another thread
            throw new InputRequiredException();
        }
        int index = position++;
        String key = KEY_PREFIX + index;
        String question = JsonTrees.digest(List.of(method, params));
        Object answer;
        if (index < answers.size() && answers.get(index).question().equals(question)) {
            answer = answers.get(index).value();
        } else if (index == answers.size() && question.equals(askedQuestion) && responses.get(key) instanceof Map<?, ?> response) {
            answer = response;
            answers.add(new Answer(question, response));
        } else {
            // Not answered yet, or the method took another path than in the run that got the later answers
            answers.subList(Math.min(index, answers.size()), answers.size()).clear();
            pending = new Question(key, method, params, question);
            throw new InputRequiredException();
        }
        try {
            return mcpJsonMapper.convertValue(jsonMapper.writeValueToTree(answer), type);
        } catch (IOException | RuntimeException e) {
            // The message of the mapper describes the answer, so it is not sent
            throw McpError.builder(McpSchema.ErrorCodes.INVALID_PARAMS).message("Malformed inputResponses['" + key + "']").build();
        }
    }

    /**
     * @return The result that asks the client for the input the run ended at, or {@code null} if the run needed no more
     */
    synchronized ModernResults.@Nullable InputRequired result() {
        if (pending == null) {
            return null;
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put(ModernResults.KEY_RESULT_TYPE, ResultType.INPUT_REQUIRED);
        fields.put(KEY_INPUT_REQUESTS, Map.of(pending.key(), Map.of("method", pending.method(), "params", pending.params())));
        Map<String, Object> state = new LinkedHashMap<>();
        state.put(STATE_PARAMS, paramsDigest);
        state.put(STATE_QUESTION, pending.digest());
        state.put(STATE_ANSWERS, answers.stream().map(answer -> List.of(answer.question(), answer.value())).toList());
        try {
            return new ModernResults.InputRequired(fields, jsonMapper.writeValueAsString(state));
        } catch (IOException e) {
            throw new IllegalStateException("The state of the request cannot be written as JSON", e);
        }
    }

    /**
     * @param question The digest of the question
     * @param value The answer
     */
    private record Answer(String question, Object value) {
    }

    /**
     * @param key The key the client answers it by
     * @param method The method
     * @param params The parameters
     * @param digest The digest of the method and the parameters
     */
    private record Question(String key, String method, Map<String, @Nullable Object> params, String digest) {
    }
}
