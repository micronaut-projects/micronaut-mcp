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
import io.micronaut.mcp.server.context.McpNotificationEmitter;
import io.modelcontextprotocol.spec.McpSchema;
import org.jspecify.annotations.Nullable;

/**
 * Sends the client only the log messages it asked for: since protocol version 2026-07-28 each request names the lowest
 * level it wants, and a request that names none gets no log messages.
 *
 * @param emitter The emitter of the request
 * @param level The lowest level the client wants, or {@code null} for no log messages
 */
@Internal
record LogLevelNotificationEmitter(McpNotificationEmitter emitter, McpSchema.@Nullable LoggingLevel level) implements McpNotificationEmitter {

    @Override
    public void emit(McpSchema.JSONRPCNotification notification) {
        if (notification.params() instanceof McpSchema.LoggingMessageNotification message
            && (level == null || message.level().level() < level.level())) {
            return;
        }
        emitter.emit(notification);
    }

    @Override
    public boolean isClientDisconnected() {
        return emitter.isClientDisconnected();
    }
}
