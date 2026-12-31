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
import io.modelcontextprotocol.modern.McpSchema;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Results of protocol version 2026-07-28 given by their JSON members.
 */
@Internal
final class ModernResults {
    static final String KEY_RESULT_TYPE = "resultType";
    static final String KEY_META = "_meta";

    private ModernResults() {
    }

    /**
     * A result given by its members, which {@link ModernJsonMapper} hands to the SDK as they are.
     */
    interface MapResult extends McpSchema.Result {

        /**
         * @return The members of the result
         */
        Map<String, Object> fields();

        @Override
        default String resultType() {
            return (String) fields().get(KEY_RESULT_TYPE);
        }

        @Override
        @SuppressWarnings("unchecked")
        default @Nullable Map<String, Object> meta() {
            return (Map<String, Object>) fields().get(KEY_META);
        }
    }

    /**
     * The result of a request that is complete.
     *
     * @param fields The members of the result
     */
    record Complete(Map<String, Object> fields) implements MapResult, McpSchema.CallToolOutcome {
    }

    /**
     * A result that asks the client for input.
     *
     * @param fields The members of the result, without the state
     * @param requestState The state, which the server signs
     */
    record InputRequired(Map<String, Object> fields, String requestState) implements MapResult, McpSchema.InputRequired, McpSchema.CallToolOutcome {
        @Override
        public Map<String, McpSchema.InputRequest> inputRequests() {
            // The SDK reads them from the members of the result
            return Map.of();
        }
    }
}
