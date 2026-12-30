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
import io.micronaut.core.util.LocaleResolver;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.server.util.HttpHostResolver;
import io.modelcontextprotocol.modern.server.McpHeaders;
import io.modelcontextprotocol.spec.ProtocolVersions;
import org.jspecify.annotations.Nullable;

import java.security.Principal;
import java.util.Locale;

/**
 * A {@link MicronautMcpTransportContext} backed by the HTTP request. Each value is read from the request when it is first
 * asked for, so requests whose handlers never read the host, the locale or the principal do not pay for resolving them.
 *
 * <p>The context keeps the request reachable for as long as the context itself is reachable. It reads the headers and
 * the attributes of the request, and the {@link HttpHostResolver} and {@link LocaleResolver} beans read what they need;
 * the default resolvers read only the headers and the URI. None of them reads the body, so a context that a primitive
 * keeps and reads after the response is written still sees the values of its request.</p>
 *
 * <p>The resolved values are memoized in plain fields: concurrent first reads may resolve a value twice, which is
 * harmless because the resolution has no side effects and always gives the same value.</p>
 */
@Internal
final class HttpRequestMcpTransportContext implements MicronautMcpTransportContext {
    /**
     * The key of the authenticated principal, the name of the request attribute Micronaut Security stores it in.
     */
    static final String PRINCIPAL_KEY = "micronaut.AUTHENTICATION";

    private static final Object UNRESOLVED = new Object();

    private final HttpRequest<?> request;
    private final HttpHostResolver hostResolver;
    private final LocaleResolver<HttpRequest<?>> localeResolver;
    private @Nullable Object host = UNRESOLVED;
    private @Nullable Object locale = UNRESOLVED;
    private @Nullable Object principal = UNRESOLVED;

    HttpRequestMcpTransportContext(HttpRequest<?> request,
                                   HttpHostResolver hostResolver,
                                   LocaleResolver<HttpRequest<?>> localeResolver) {
        this.request = request;
        this.hostResolver = hostResolver;
        this.localeResolver = localeResolver;
    }

    @Override
    public @Nullable Object get(String key) {
        return switch (key) {
            case io.modelcontextprotocol.spec.HttpHeaders.PROTOCOL_VERSION -> protocolVersion();
            case io.modelcontextprotocol.spec.HttpHeaders.MCP_SESSION_ID -> sessionId();
            case io.modelcontextprotocol.spec.HttpHeaders.LAST_EVENT_ID -> lastEventId();
            case HttpHeaders.HOST -> host();
            case HttpHeaders.ACCEPT_LANGUAGE -> locale();
            case PRINCIPAL_KEY -> principal();
            // The headers that mirror the body, which the controller decodes for the protocol versions that have them
            default -> McpHeaders.TRANSPORT_CONTEXT_KEY.equals(key) ? request.getAttribute(key).orElse(null) : null;
        };
    }

    /**
     * @return The emitter of the notifications of the request, when its response can be upgraded to a stream
     */
    @Nullable McpNotificationEmitter emitter() {
        return request.getAttribute(McpNotificationEmitter.ATTRIBUTE, McpNotificationEmitter.class).orElse(null);
    }

    /**
     * @return What asks the client of the request for input, when its protocol version allows it
     */
    @Nullable McpInputRequester inputRequester() {
        return request.getAttribute(McpInputRequester.ATTRIBUTE, McpInputRequester.class).orElse(null);
    }

    @Override
    public @Nullable Locale locale() {
        Object value = locale;
        if (value == UNRESOLVED) {
            value = localeResolver.resolve(request).orElse(null);
            locale = value;
        }
        return (Locale) value;
    }

    @Override
    public @Nullable String host() {
        Object value = host;
        if (value == UNRESOLVED) {
            value = hostResolver.resolve(request);
            host = value;
        }
        return (String) value;
    }

    @Override
    public @Nullable Principal principal() {
        Object value = principal;
        if (value == UNRESOLVED) {
            value = request.getUserPrincipal().orElse(null);
            principal = value;
        }
        return (Principal) value;
    }

    @Override
    public @Nullable String lastEventId() {
        return request.getHeaders().get(io.modelcontextprotocol.spec.HttpHeaders.LAST_EVENT_ID);
    }

    @Override
    public @Nullable String sessionId() {
        return request.getHeaders().get(io.modelcontextprotocol.spec.HttpHeaders.MCP_SESSION_ID);
    }

    @Override
    public String protocolVersion() {
        String protocolVersion = request.getHeaders().get(io.modelcontextprotocol.spec.HttpHeaders.PROTOCOL_VERSION);
        return protocolVersion != null ? protocolVersion : ProtocolVersions.MCP_2025_03_26;
    }
}
