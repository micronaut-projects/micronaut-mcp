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
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;

/**
 * Ends a run of a method that needs input the client has not sent yet. It is not a failure: the client is asked for the
 * input, and the method runs again with it. It is an {@link McpError} so that the registries pass it on as it is, without
 * logging it, and it has no stack trace.
 */
@Internal
public final class InputRequiredException extends McpError {

    /**
     * Default constructor.
     */
    public InputRequiredException() {
        super(new McpSchema.JSONRPCResponse.JSONRPCError(McpSchema.ErrorCodes.INTERNAL_ERROR, "Input required"));
    }

    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
