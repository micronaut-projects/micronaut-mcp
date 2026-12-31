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
import io.micronaut.http.HttpRequest;
import io.micronaut.json.JsonMapper;
import io.micronaut.json.tree.JsonNode;
import io.micronaut.mcp.server.context.McpInputRequester;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import io.modelcontextprotocol.modern.JsonRpc;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.server.McpAsyncResponse;
import io.modelcontextprotocol.modern.server.McpFeature;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.feature.McpAsyncTool;
import io.modelcontextprotocol.modern.server.feature.McpAsyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.ToolsFeature;
import io.modelcontextprotocol.modern.server.feature.ToolsPage;
import io.modelcontextprotocol.server.McpStatelessServerHandler;
import io.modelcontextprotocol.spec.McpSchema.CompleteResult;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCRequest;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCResponse;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.time.Duration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Serves the tools, prompts, resources and completions of the server to clients of protocol version 2026-07-28. It hands
 * each request to the handler that serves the earlier versions, so that both see the same primitives, including those
 * added at runtime, with the same validation, error mapping and observers, and it translates what differs: the members
 * every result has, the error codes, and the requests for input.
 */
@Internal
final class PrimitivesFeature implements McpFeature {
    private static final Logger LOG = LoggerFactory.getLogger(PrimitivesFeature.class);
    private static final String INTERNAL_ERROR = "Internal error";
    private static final String CACHE_SCOPE_PRIVATE = "private";
    // The error codes of the earlier versions that 2026-07-28 does not allow
    private static final int LEGACY_RESOURCE_NOT_FOUND = -32002;
    private static final int LEGACY_URL_ELICITATION_REQUIRED = -32042;
    private static final Set<String> INPUT_METHODS = Set.of(McpSchema.METHOD_TOOLS_CALL, McpSchema.METHOD_PROMPTS_GET, McpSchema.METHOD_RESOURCES_READ);

    private final McpStatelessServerHandler handler;
    private final JsonMapper jsonMapper;
    private final McpJsonMapper mcpJsonMapper;
    private final io.modelcontextprotocol.spec.McpSchema.ServerCapabilities capabilities;
    private final boolean resourceSubscriptions;
    private final long cacheTtlMillis;
    private final ToolsFeature tools;
    private final Set<String> methods;

    /**
     * @param handler The handler of the earlier protocol versions
     * @param capabilities The capabilities the server advertises to clients of the earlier versions
     * @param resourceSubscriptions Whether clients may subscribe to the updates of a resource, which the capabilities never
     * say, as a server without connections cannot send them to clients of the earlier versions
     * @param tools The tools the server has when it is asked
     */
    PrimitivesFeature(McpStatelessServerHandler handler,
                      JsonMapper jsonMapper,
                      McpJsonMapper mcpJsonMapper,
                      io.modelcontextprotocol.spec.McpSchema.ServerCapabilities capabilities,
                      boolean resourceSubscriptions,
                      Duration cacheTtl,
                      Supplier<Flux<Tool>> tools) {
        this.handler = handler;
        this.jsonMapper = jsonMapper;
        this.mcpJsonMapper = mcpJsonMapper;
        this.capabilities = capabilities;
        this.resourceSubscriptions = resourceSubscriptions;
        this.cacheTtlMillis = cacheTtl.toMillis();
        // The SDK checks the Mcp-Param headers of a call. The handler validates the arguments and the output
        this.tools = ToolsFeature.ofAsync(new CalledTools(tools), new ModernJsonMapper(mcpJsonMapper, false),
            (schema, content) -> JsonSchemaValidator.ValidationResponse.asValid(null), 0, McpSchema.CacheScope.PRIVATE);
        this.methods = methods(capabilities);
    }

    private static Set<String> methods(io.modelcontextprotocol.spec.McpSchema.ServerCapabilities capabilities) {
        Set<String> methods = new HashSet<>();
        if (capabilities.tools() != null) {
            methods.add(McpSchema.METHOD_TOOLS_LIST);
            methods.add(McpSchema.METHOD_TOOLS_CALL);
        }
        if (capabilities.prompts() != null) {
            methods.add(McpSchema.METHOD_PROMPTS_LIST);
            methods.add(McpSchema.METHOD_PROMPTS_GET);
        }
        if (capabilities.resources() != null) {
            methods.add(McpSchema.METHOD_RESOURCES_LIST);
            methods.add(McpSchema.METHOD_RESOURCES_TEMPLATES_LIST);
            methods.add(McpSchema.METHOD_RESOURCES_READ);
        }
        return Set.copyOf(methods);
    }

    @Override
    public Set<String> methods() {
        return methods;
    }

    @Override
    public Set<String> inputRequiredMethods() {
        Set<String> supported = new HashSet<>(INPUT_METHODS);
        supported.retainAll(methods);
        return supported;
    }

    @Override
    public void capabilities(McpSchema.ServerCapabilities.Builder builder) {
        // The SDK advertises list changes itself, when there is something to subscribe to
        if (capabilities.tools() != null) {
            builder.tools(false);
        }
        if (capabilities.prompts() != null) {
            builder.prompts(false);
        }
        if (capabilities.resources() != null) {
            builder.resources(resourceSubscriptions, false);
        }
        if (capabilities.experimental() != null) {
            builder.experimental(capabilities.experimental());
        }
    }

    @Override
    public Set<String> completionRefTypes() {
        return capabilities.completions() != null ? Set.of(McpSchema.PromptReference.TYPE, McpSchema.ResourceReference.TYPE) : Set.of();
    }

    @Override
    public Mono<? extends McpAsyncResponse<? extends McpSchema.Result>> handle(McpRequestContext ctx, Object params) {
        if (McpSchema.METHOD_TOOLS_CALL.equals(ctx.method())) {
            return tools.handle(ctx, params).contextWrite(context -> context.put(OpenedParams.class, new OpenedParams((Map<?, ?>) params)));
        }
        return result(ctx, (Map<?, ?>) params).map(McpAsyncResponse::result);
    }

    @Override
    public Mono<McpSchema.CompleteResult> complete(McpRequestContext ctx, McpSchema.CompleteRequest request) {
        return call(ctx).map(result -> {
            CompleteResult completed = (CompleteResult) result;
            CompleteResult.CompleteCompletion completion = completed.completion();
            return new McpSchema.CompleteResult(new McpSchema.CompleteResult.Completion(completion.values(), completion.total(), completion.hasMore()),
                McpSchema.ResultType.COMPLETE, completed.meta());
        });
    }

    /**
     * @param params The parameters, with the state of the request as the server issued it
     */
    private Mono<McpSchema.CallToolOutcome> result(McpRequestContext ctx, Map<?, ?> params) {
        if (!INPUT_METHODS.contains(ctx.method())) {
            return call(ctx).map(result -> complete(ctx, result));
        }
        return Mono.deferContextual(context -> {
            MultiRoundTripInput input = new MultiRoundTripInput(jsonMapper, mcpJsonMapper, ctx.clientCapabilities(), params);
            context.get(ModernCall.class).request().setAttribute(McpInputRequester.ATTRIBUTE, input);
            return call(ctx)
                .<McpSchema.CallToolOutcome>map(result -> inputOr(input, () -> complete(ctx, result)))
                // However the run ended, it cannot be complete when it needs input
                .onErrorResume(e -> Mono.fromSupplier(() -> inputOr(input, () -> {
                    throw e instanceof RuntimeException failure ? failure : new IllegalStateException(e);
                })));
        });
    }

    private static McpSchema.CallToolOutcome inputOr(MultiRoundTripInput input, Supplier<McpSchema.CallToolOutcome> outcome) {
        ModernResults.InputRequired inputRequired = input.result();
        return inputRequired != null ? inputRequired : outcome.get();
    }

    /**
     * Calls the handler of the earlier protocol versions with the parameters as the client sent them.
     *
     * @return The result, or an {@link McpException}
     */
    private Mono<Object> call(McpRequestContext ctx) {
        return Mono.deferContextual(context -> {
            ModernCall modernCall = context.get(ModernCall.class);
            return handler.handleRequest(modernCall.transportContext(), modernCall.message())
                .contextWrite(c -> c.put(McpTransportContext.KEY, modernCall.transportContext()));
        }).map(response -> {
            if (response.error() != null) {
                throw new McpException(error(ctx, response.error()));
            }
            return response.result();
        });
    }

    private static JsonRpc.JSONRPCResponse.JSONRPCError error(McpRequestContext ctx, JSONRPCResponse.JSONRPCError error) {
        return switch (error.code()) {
            case LEGACY_RESOURCE_NOT_FOUND -> new JsonRpc.JSONRPCResponse.JSONRPCError(McpSchema.ErrorCodes.INVALID_PARAMS, error.message(),
                error.data() == null && ctx.primitiveName() != null ? Map.of("uri", ctx.primitiveName()) : error.data());
            case LEGACY_URL_ELICITATION_REQUIRED -> {
                if (LOG.isWarnEnabled()) {
                    LOG.warn("{} failed with the error URL elicitation required, which protocol version {} replaces with McpRequestContext.elicit",
                        ctx.method(), ctx.protocolVersion());
                }
                yield new JsonRpc.JSONRPCResponse.JSONRPCError(McpSchema.ErrorCodes.INTERNAL_ERROR, INTERNAL_ERROR);
            }
            default -> new JsonRpc.JSONRPCResponse.JSONRPCError(error.code(), error.message(), error.data());
        };
    }

    private McpSchema.CallToolOutcome complete(McpRequestContext ctx, Object result) {
        JsonNode tree;
        try {
            tree = jsonMapper.writeValueToTree(result);
        } catch (IOException e) {
            throw new IllegalStateException("The result cannot be written as JSON", e);
        }
        Map<String, Object> fields = LinkedHashMap.newLinkedHashMap(tree.size() + 3);
        tree.entries().forEach(entry -> fields.put(entry.getKey(), entry.getValue()));
        if (fields.get(ModernResults.KEY_META) instanceof JsonNode meta) {
            // The SDK adds the server information to it
            fields.put(ModernResults.KEY_META, JsonTrees.toMap(meta));
        }
        fields.put(ModernResults.KEY_RESULT_TYPE, McpSchema.ResultType.COMPLETE);
        if (!McpSchema.METHOD_TOOLS_CALL.equals(ctx.method()) && !McpSchema.METHOD_PROMPTS_GET.equals(ctx.method())) {
            // The content of a resource may change at any time, so only the lists are cached
            fields.put("ttlMs", McpSchema.METHOD_RESOURCES_READ.equals(ctx.method()) ? 0L : cacheTtlMillis);
            fields.put("cacheScope", CACHE_SCOPE_PRIVATE);
        }
        return new ModernResults.Complete(fields);
    }

    /**
     * What a request is served with, in the Reactor context.
     *
     * @param request The HTTP request
     * @param message The message as the handler of the earlier protocol versions takes it
     * @param transportContext The transport context as the extractor made it
     */
    record ModernCall(HttpRequest<?> request, JSONRPCRequest message, McpTransportContext transportContext) {
    }

    /**
     * The parameters of a tool call with the state as the server issued it, which the SDK leaves out of its request.
     *
     * @param params The parameters
     */
    private record OpenedParams(Map<?, ?> params) {
    }

    /**
     * The tools as the SDK needs them to check the headers of a call.
     */
    private final class CalledTools implements McpAsyncToolRepository {
        private final Supplier<Flux<Tool>> available;

        CalledTools(Supplier<Flux<Tool>> available) {
            this.available = available;
        }

        @Override
        public Mono<ToolsPage> list(McpRequestContext ctx, @Nullable String cursor) {
            return Mono.error(new UnsupportedOperationException("The handler lists the tools"));
        }

        @Override
        public Mono<McpAsyncTool> find(McpRequestContext ctx, String name) {
            return available.get()
                .filter(tool -> tool.name().equals(name))
                .next()
                .map(tool -> McpAsyncTool.of(McpSchema.Tool.builder(name, tool.inputSchema()).build(),
                    (context, request) -> Mono.deferContextual(c ->
                        result(context, c.get(OpenedParams.class).params()).map(McpAsyncResponse::result))));
        }
    }
}
