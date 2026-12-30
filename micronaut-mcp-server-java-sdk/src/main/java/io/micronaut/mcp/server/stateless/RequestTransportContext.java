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
import io.micronaut.mcp.server.context.MicronautMcpTransportContext;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.modern.server.McpHeaders;
import org.jspecify.annotations.Nullable;

import java.security.Principal;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Adds to the transport context of a replaced extractor what the server itself needs from the request, so that it does
 * not depend on what the application puts in its context.
 */
@Internal
final class RequestTransportContext {
    /**
     * The key of the authenticated user of the request, an {@link Optional}, so that a request without one is told apart
     * from a context that does not say.
     */
    private static final String USER_KEY = RequestTransportContext.class.getName() + ".user";
    // The name of the request attribute Micronaut Security stores the user in, which is its key in the default context
    private static final String PRINCIPAL_KEY = "micronaut.AUTHENTICATION";

    private RequestTransportContext() {
    }

    /**
     * @param request The HTTP request
     * @param context The context the extractor made for it
     * @param headers The decoded headers of the request
     * @return A context with the headers and the user of the request
     */
    static McpTransportContext of(HttpRequest<?> request, McpTransportContext context, McpHeaders headers) {
        Optional<Principal> user = request.getUserPrincipal();
        if (context.get(McpHeaders.TRANSPORT_CONTEXT_KEY) == headers && context.get(PRINCIPAL_KEY) == user.orElse(null)) {
            return context;
        }
        Map<String, Object> values = Map.of(McpHeaders.TRANSPORT_CONTEXT_KEY, headers, USER_KEY, user);
        return context instanceof MicronautMcpTransportContext micronaut ? new Overlay(micronaut, values) : context.putAll(values);
    }

    /**
     * @param context A context returned by {@link #of}
     * @return The authenticated user of the request
     */
    static @Nullable Principal user(McpTransportContext context) {
        Object user = context.get(USER_KEY) instanceof Optional<?> known ? known.orElse(null) : context.get(PRINCIPAL_KEY);
        return (Principal) user;
    }

    /**
     * Keeps the type of the context, which primitives may rely on.
     *
     * @param delegate The context of the application
     * @param values The values that take precedence
     */
    private record Overlay(MicronautMcpTransportContext delegate, Map<String, Object> values) implements MicronautMcpTransportContext {
        @Override
        public @Nullable Object get(String key) {
            Object value = values.get(key);
            return value != null ? value : delegate.get(key);
        }

        @Override
        public @Nullable Locale locale() {
            return delegate.locale();
        }

        @Override
        public @Nullable String host() {
            return delegate.host();
        }

        @Override
        public @Nullable Principal principal() {
            return delegate.principal();
        }

        @Override
        public @Nullable String lastEventId() {
            return delegate.lastEventId();
        }

        @Override
        public @Nullable String sessionId() {
            return delegate.sessionId();
        }

        @Override
        public @Nullable String protocolVersion() {
            return delegate.protocolVersion();
        }
    }
}
