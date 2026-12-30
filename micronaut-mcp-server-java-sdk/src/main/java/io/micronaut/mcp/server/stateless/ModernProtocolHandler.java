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

import io.micronaut.context.BeanProvider;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.util.StringUtils;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.json.JsonMapper;
import io.micronaut.json.tree.JsonNode;
import io.micronaut.mcp.conf.server.McpServerConfiguration;
import io.micronaut.mcp.conf.server.McpServerInfoConfiguration;
import io.micronaut.mcp.conf.server.ModernProtocolConfiguration;
import io.micronaut.mcp.conf.server.ResourcesConfiguration;
import io.micronaut.mcp.server.context.McpNotificationEmitter;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.JsonRpc;
import io.modelcontextprotocol.modern.McpHttp;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.McpSchema.ErrorCodes;
import io.modelcontextprotocol.modern.McpSchema.MetaKeys;
import io.modelcontextprotocol.modern.server.McpFeature;
import io.modelcontextprotocol.modern.server.McpHeaders;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.McpTransportResponse;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import io.modelcontextprotocol.modern.server.SubscriptionRestriction;
import io.modelcontextprotocol.modern.server.feature.McpChangePublisher;
import io.modelcontextprotocol.modern.server.transport.McpHeaderDecoder;
import io.modelcontextprotocol.server.McpStatelessAsyncServer;
import io.modelcontextprotocol.server.McpStatelessServerHandler;
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.server.transport.HeaderAccessor;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCNotification;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCRequest;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCResponse;
import io.modelcontextprotocol.spec.McpSchema.LoggingLevel;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import io.modelcontextprotocol.spec.McpStatelessServerTransport;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Serves protocol version 2026-07-28 with the server of the SDK, on the same endpoint as the earlier versions. The
 * version is stateless: each request carries its version and the capabilities of the client, and there is no
 * {@code initialize}.
 *
 * @see <a href="https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http">Streamable HTTP</a>
 */
@Singleton
@Requires(property = ModernProtocolConfiguration.PROPERTY_ENABLED, notEquals = StringUtils.FALSE)
@Internal
final class ModernProtocolHandler {
    /**
     * The request attribute {@link McpTransportSecurityFilter} stores a protocol version in that the server does not support.
     */
    static final String UNSUPPORTED_VERSION_ATTRIBUTE = ModernProtocolHandler.class.getName() + ".unsupportedVersion";
    private static final String KEY_META = "_meta";
    private static final String KEY_NAME = "name";
    private static final String KEY_URI = "uri";
    private static final byte[] KEEP_ALIVE = ":\n\n".getBytes(StandardCharsets.US_ASCII);

    private final McpStatelessServerHandler handler;
    private final JsonMapper jsonMapper;
    private final McpJsonMapper mcpJsonMapper;
    private final ModernProtocolConfiguration configuration;
    private final ResourcesConfiguration resourcesConfiguration;
    private final @Nullable McpServerInfoConfiguration serverInfoConfiguration;
    private final Supplier<LegacyServer> legacyServer;
    private final List<McpFeature> features;
    private final RequestStateCodec requestStateCodec;
    private final @Nullable McpChangePublisher changePublisher;
    private final @Nullable SubscriptionRestriction subscriptionRestriction;
    private final List<String> legacyVersions;
    private final List<String> supportedVersions;
    private volatile @Nullable McpServer server;

    @SuppressWarnings({"java:S107", "ParameterNumber"})
    ModernProtocolHandler(McpStatelessServerHandler handler,
                          McpStatelessServerTransport transport,
                          JsonMapper jsonMapper,
                          McpJsonMapper mcpJsonMapper,
                          McpServerConfiguration serverConfiguration,
                          ModernProtocolConfiguration configuration,
                          ResourcesConfiguration resourcesConfiguration,
                          @Nullable McpServerInfoConfiguration serverInfoConfiguration,
                          BeanProvider<McpStatelessSyncServer> syncServer,
                          BeanProvider<McpStatelessAsyncServer> asyncServer,
                          List<McpFeature> features,
                          RequestStateCodec requestStateCodec,
                          @Nullable McpChangePublisher changePublisher,
                          @Nullable SubscriptionRestriction subscriptionRestriction) {
        this.handler = handler;
        this.jsonMapper = jsonMapper;
        this.mcpJsonMapper = mcpJsonMapper;
        this.configuration = configuration;
        this.resourcesConfiguration = resourcesConfiguration;
        this.serverInfoConfiguration = serverInfoConfiguration;
        // Creating a server makes it the one that handles the requests, so only the configured one may be created
        this.legacyServer = serverConfiguration.isReactive()
            ? () -> LegacyServer.of(asyncServer.get())
            : () -> LegacyServer.of(syncServer.get());
        this.features = features;
        this.requestStateCodec = requestStateCodec;
        this.changePublisher = changePublisher;
        this.subscriptionRestriction = subscriptionRestriction;
        this.legacyVersions = transport.protocolVersions();
        this.supportedVersions = supportedVersions(legacyVersions);
    }

    /**
     * @param legacyVersions The versions the transport of the SDK supports
     * @return These and the stateless version, the latest first
     */
    static List<String> supportedVersions(List<String> legacyVersions) {
        List<String> versions = new ArrayList<>(legacyVersions);
        versions.add(McpSchema.LATEST_PROTOCOL_VERSION);
        versions.sort(Collections.reverseOrder());
        return List.copyOf(versions);
    }

    // The server is created with the first request, once the context has started the server of the earlier versions
    private McpServer server() {
        McpServer current = server;
        if (current == null) {
            synchronized (this) {
                current = server;
                if (current == null) {
                    current = createServer();
                    server = current;
                }
            }
        }
        return current;
    }

    private McpServer createServer() {
        LegacyServer legacy = legacyServer.get();
        McpServer.Builder builder = McpServer.builder()
            .serverInfo(mcpJsonMapper.convertValue(legacy.info(), McpSchema.Implementation.class))
            .supportedVersions(supportedVersions)
            .jsonMapper(new ModernJsonMapper(mcpJsonMapper, legacy.capabilities().logging() != null))
            .feature(new PrimitivesFeature(handler, jsonMapper, mcpJsonMapper, legacy.capabilities(),
                resourcesConfiguration.isSubscribe(), configuration.getCacheTtl(), legacy.tools()))
            .features(features)
            .requestStateCodec(requestStateCodec)
            .discoverCache(configuration.getCacheTtl().toMillis(), McpSchema.CacheScope.PRIVATE);
        if (serverInfoConfiguration != null && serverInfoConfiguration.getInstructions() != null) {
            builder.instructions(serverInfoConfiguration.getInstructions());
        }
        if (changePublisher != null) {
            builder.subscriptions(changePublisher);
        }
        if (subscriptionRestriction != null) {
            builder.restrictSubscriptions(subscriptionRestriction);
        }
        return builder.build();
    }

    @PreDestroy
    void close() {
        McpServer current = server;
        if (current != null) {
            current.closeGracefully();
        }
    }

    /**
     * Whether a message belongs to the stateless protocol: its metadata names a version other than the earlier ones, or
     * its {@code MCP-Protocol-Version} header names the stateless version. An {@code initialize} without a version in its
     * metadata always belongs to the earlier versions. A message whose header names an unsupported version and whose
     * metadata names another one is taken too, to reject the mismatch.
     *
     * @param request The HTTP request
     * @param method The JSON-RPC method
     * @param params The parameters
     * @return Whether this handler serves the message
     */
    boolean serves(HttpRequest<?> request, String method, @Nullable JsonNode params) {
        boolean statelessHeader = request.getHeaders().getAll(McpHttp.Headers.MCP_PROTOCOL_VERSION).contains(McpSchema.LATEST_PROTOCOL_VERSION);
        String version = protocolVersion(params);
        if (StringUtils.isNotEmpty(version)) {
            return statelessHeader || !legacyVersions.contains(version) || request.getAttribute(UNSUPPORTED_VERSION_ATTRIBUTE).isPresent();
        }
        return statelessHeader && !io.modelcontextprotocol.spec.McpSchema.METHOD_INITIALIZE.equals(method);
    }

    /**
     * @param request The HTTP request
     * @param params The parameters
     * @return The version of a message that names an unsupported version in its {@code MCP-Protocol-Version} header and
     * none in its metadata
     */
    static @Nullable String unsupportedVersion(HttpRequest<?> request, @Nullable JsonNode params) {
        return StringUtils.isNotEmpty(protocolVersion(params)) ? null : request.getAttribute(UNSUPPORTED_VERSION_ATTRIBUTE, String.class).orElse(null);
    }

    /**
     * @param message The request
     * @param version The version it asks for
     * @return The error that tells the client which versions it can use
     */
    HttpResponse<?> unsupportedVersion(JSONRPCRequest message, String version) {
        return error(message, new JSONRPCResponse.JSONRPCError(ErrorCodes.UNSUPPORTED_PROTOCOL_VERSION, "Unsupported protocol version",
            Map.of("supported", supportedVersions, "requested", version)));
    }

    private static @Nullable String protocolVersion(@Nullable JsonNode params) {
        JsonNode version = meta(params, MetaKeys.PROTOCOL_VERSION);
        return version != null && version.isString() ? version.getStringValue().trim() : null;
    }

    private static @Nullable JsonNode meta(@Nullable JsonNode params, String key) {
        JsonNode meta = params != null && params.isObject() ? params.get(KEY_META) : null;
        return meta != null && meta.isObject() ? meta.get(key) : null;
    }

    /**
     * @param emitter The emitter of the notifications of the request
     * @param params The parameters of the request
     * @return An emitter that sends only the log messages the request asks for
     */
    static McpNotificationEmitter emitter(McpNotificationEmitter emitter, @Nullable JsonNode params) {
        JsonNode level = meta(params, MetaKeys.LOG_LEVEL);
        LoggingLevel lowest = null;
        if (level != null && level.isString()) {
            for (LoggingLevel candidate : LoggingLevel.values()) {
                if (candidate.name().toLowerCase(Locale.ROOT).equals(level.getStringValue())) {
                    lowest = candidate;
                }
            }
        }
        return new LogLevelNotificationEmitter(emitter, lowest);
    }

    /**
     * @param request The HTTP request
     * @param message The JSON-RPC request
     * @param params Its parameters, as the client sent them
     * @param transportContext The transport context
     * @param blocking Whether the calling thread may block
     * @param onWorker Moves a stream that may block to a thread that may
     * @return The response
     */
    Mono<HttpResponse<?>> handle(HttpRequest<?> request,
                                 JSONRPCRequest message,
                                 @Nullable JsonNode params,
                                 McpTransportContext transportContext,
                                 boolean blocking,
                                 UnaryOperator<Flux<JsonRpc.JSONRPCMessage>> onWorker) {
        String mismatch = headerMismatch(request.getHeaders(), message.method(), params);
        if (mismatch != null) {
            return Mono.just(error(message, new JSONRPCResponse.JSONRPCError(ErrorCodes.HEADER_MISMATCH, mismatch)));
        }
        McpHeaders headers = McpHeaderDecoder.headers(headerAccessor(request.getHeaders()));
        request.setAttribute(McpHeaders.TRANSPORT_CONTEXT_KEY, headers);
        McpTransportContext context = transportContext.get(McpHeaders.TRANSPORT_CONTEXT_KEY) == headers
            ? transportContext
            // The context of a replaced extractor
            : transportContext.putAll(requestValues(request, headers));
        JsonRpc.JSONRPCRequest modern = new JsonRpc.JSONRPCRequest(message.method(), message.id(),
            params != null && params.isObject() ? JsonTrees.toMap(params) : null);
        boolean listen = McpSchema.METHOD_SUBSCRIPTIONS_LISTEN.equals(message.method());
        Mono<McpTransportResponse> response = blocking && !listen ? server().handleBlocking(context, modern) : server().handle(context, modern);
        return response
            .<HttpResponse<?>>map(rsp -> {
                if (rsp instanceof McpTransportResponse.Streaming streaming) {
                    return stream(listen ? streaming.messages() : onWorker.apply(streaming.messages()));
                }
                return rsp instanceof McpTransportResponse.Error error
                    ? error(message, legacy(error.response().error()))
                    : HttpResponse.ok(legacy(((McpTransportResponse.Result) rsp).response()));
            })
            .contextWrite(c -> c.put(McpTransportContext.KEY, context).put(PrimitivesFeature.ModernCall.class, new PrimitivesFeature.ModernCall(request, message)));
    }

    private static Map<String, Object> requestValues(HttpRequest<?> request, McpHeaders headers) {
        Map<String, Object> values = new HashMap<>();
        values.put(McpHeaders.TRANSPORT_CONTEXT_KEY, headers);
        request.getUserPrincipal().ifPresent(principal -> values.put(SignedRequestStateCodec.PRINCIPAL_KEY, principal));
        return values;
    }

    /**
     * Compares the headers that mirror the body, by which a proxy may route or authorize the request, with the body. Each
     * must be sent once, since the server and a proxy may not agree on which one of several counts.
     *
     * @return What is wrong, or {@code null} if they agree
     */
    private static @Nullable String headerMismatch(HttpHeaders headers, String method, @Nullable JsonNode params) {
        String mismatch = headerMismatch(headers, McpHttp.Headers.MCP_METHOD, method, false);
        String version = protocolVersion(params);
        if (mismatch == null && version != null) {
            mismatch = headerMismatch(headers, McpHttp.Headers.MCP_PROTOCOL_VERSION, version, false);
        }
        String key = switch (method) {
            case McpSchema.METHOD_TOOLS_CALL, McpSchema.METHOD_PROMPTS_GET -> KEY_NAME;
            case McpSchema.METHOD_RESOURCES_READ -> KEY_URI;
            default -> null;
        };
        JsonNode name = key != null && params != null && params.isObject() ? params.get(key) : null;
        if (mismatch == null && name != null && name.isString()) {
            mismatch = headerMismatch(headers, McpHttp.Headers.MCP_NAME, name.getStringValue(), true);
        }
        return mismatch;
    }

    private static @Nullable String headerMismatch(HttpHeaders headers, String header, String expected, boolean encoded) {
        List<String> values = headers.getAll(header);
        if (values.isEmpty()) {
            return "Missing required header: " + header;
        }
        if (values.size() > 1) {
            return header + " header has more than one value";
        }
        String value = encoded ? McpHeaderDecoder.decodeValue(values.getFirst()) : values.getFirst();
        if (value == null) {
            return header + " header has a malformed value";
        }
        return value.equals(expected) ? null : header + " header does not match the body of the request";
    }

    private static HeaderAccessor headerAccessor(HttpHeaders headers) {
        return new HeaderAccessor() {
            @Override
            public List<String> getHeader(String name) {
                return headers.getAll(name);
            }

            @Override
            public List<String> getHeaderNames() {
                // Lower case, as the header lookup ignores the case and would give the values of each spelling twice
                return headers.names().stream().map(name -> name.toLowerCase(Locale.ROOT)).distinct().toList();
            }
        };
    }

    private HttpResponse<?> stream(Flux<JsonRpc.JSONRPCMessage> messages) {
        Flux<byte[]> events = messages.map(this::event);
        Duration interval = configuration.getKeepAliveInterval();
        if (interval.isPositive()) {
            // A comment nobody has requested is dropped, so that a slow client does not fail the stream
            events = events.publish(shared -> shared.mergeWith(Flux.interval(interval)
                .onBackpressureDrop()
                .map(tick -> KEEP_ALIVE)
                .takeUntilOther(shared.ignoreElements().onErrorComplete())));
        }
        return StreamingJsonRpcResponse.eventStream(events);
    }

    private byte[] event(JsonRpc.JSONRPCMessage message) {
        Object body = switch (message) {
            case JsonRpc.JSONRPCNotification notification -> new JSONRPCNotification(notification.jsonrpc(), notification.method(), notification.params());
            case JsonRpc.JSONRPCResponse response -> legacy(response);
            default -> throw new IllegalStateException("A server sends no " + message.getClass().getSimpleName());
        };
        try {
            StringBuilder event = new StringBuilder();
            // The JSON has several lines when the mapper formats it
            jsonMapper.writeValueAsString(body).lines().forEach(line -> event.append("data: ").append(line).append('\n'));
            return event.append('\n').toString().getBytes(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // The envelope is the same in every version, so the types that the application may customize the JSON of are used
    private static JSONRPCResponse legacy(JsonRpc.JSONRPCResponse response) {
        return new JSONRPCResponse(response.jsonrpc(), response.id(), response.result(), response.error() != null ? legacy(response.error()) : null);
    }

    private static JSONRPCResponse.JSONRPCError legacy(JsonRpc.JSONRPCResponse.JSONRPCError error) {
        return new JSONRPCResponse.JSONRPCError(error.code(), error.message(), error.data());
    }

    private static HttpResponse<?> error(JSONRPCRequest request, JSONRPCResponse.JSONRPCError error) {
        return HttpResponse.status(status(error.code()))
            .contentType(MediaType.APPLICATION_JSON_TYPE)
            .body(new JSONRPCResponse(io.modelcontextprotocol.spec.McpSchema.JSONRPC_VERSION, request.id(), null, error));
    }

    /**
     * @param code A JSON-RPC error code
     * @return The status the protocol gives it: {@code 200} for a code the protocol gives none
     */
    private static HttpStatus status(int code) {
        return switch (code) {
            case ErrorCodes.PARSE_ERROR, ErrorCodes.INVALID_REQUEST, ErrorCodes.INVALID_PARAMS, ErrorCodes.HEADER_MISMATCH,
                 ErrorCodes.MISSING_REQUIRED_CLIENT_CAPABILITY, ErrorCodes.UNSUPPORTED_PROTOCOL_VERSION -> HttpStatus.BAD_REQUEST;
            case ErrorCodes.METHOD_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.OK;
        };
    }

    /**
     * What the server of the earlier versions tells about itself.
     *
     * @param info The server information
     * @param capabilities The capabilities
     * @param tools The tools it has when it is asked
     */
    private record LegacyServer(Implementation info, ServerCapabilities capabilities, Supplier<Flux<Tool>> tools) {
        static LegacyServer of(McpStatelessSyncServer server) {
            return new LegacyServer(server.getServerInfo(), server.getServerCapabilities(), () -> Flux.fromIterable(server.listTools()));
        }

        static LegacyServer of(McpStatelessAsyncServer server) {
            return new LegacyServer(server.getServerInfo(), server.getServerCapabilities(), server::listTools);
        }
    }
}
