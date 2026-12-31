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
package io.micronaut.mcp.server.context;

import io.micronaut.core.annotation.Internal;
import io.modelcontextprotocol.spec.McpSchema;

/**
 * Gets input from the client of an HTTP request with the multi round-trip requests of protocol version 2026-07-28: the
 * first run of a method ends with an {@link InputRequiredException}, and the client sends the request again with the
 * answer, which the next run is given.
 */
@Internal
public interface McpInputRequester {

    /**
     * The request attribute the requester of a request is stored in.
     */
    String ATTRIBUTE = McpInputRequester.class.getName();

    /**
     * @param request The elicitation request
     * @return The user's answer
     * @throws InputRequiredException if the client has not answered it yet
     * @throws UnsupportedOperationException if the client does not support it
     */
    McpSchema.ElicitResult elicit(McpSchema.ElicitRequest request);

    /**
     * @param request The sampling request
     * @return The model's answer
     * @throws InputRequiredException if the client has not answered it yet
     * @throws UnsupportedOperationException if the client does not support it
     */
    McpSchema.CreateMessageResult sample(McpSchema.CreateMessageRequest request);
}
