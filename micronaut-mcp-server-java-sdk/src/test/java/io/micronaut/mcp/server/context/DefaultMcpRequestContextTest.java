package io.micronaut.mcp.server.context;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpLoggableSession;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultMcpRequestContextTest {
    private static final McpSchema.CallToolRequest REQUEST = McpSchema.CallToolRequest.builder()
        .name("tool")
        .arguments(Map.of())
        .progressToken("token")
        .build();
    private static final McpSchema.ElicitRequest ELICIT = McpSchema.ElicitRequest.builder()
        .message("Name?")
        .requestedSchema(Map.of("type", "object"))
        .build();
    private static final McpSchema.CreateMessageRequest SAMPLE = McpSchema.CreateMessageRequest.builder()
        .messages(List.of())
        .maxTokens(10)
        .build();

    @Test
    void theSyncExchangeSendsNotificationsAndRequests() {
        RecordingSession session = new RecordingSession();
        McpSyncServerExchange exchange = new McpSyncServerExchange(exchange(session));
        McpRequestContext context = DefaultMcpRequestContext.of(exchange, REQUEST, false);
        assertNotificationsAndRequests(context, session);
        assertSame(exchange.transportContext(), context.transportContext());
    }

    @Test
    void theAsyncExchangeSendsNotificationsAndRequests() {
        RecordingSession session = new RecordingSession();
        McpRequestContext context = DefaultMcpRequestContext.of(exchange(session), REQUEST, false);
        assertNotificationsAndRequests(context, session);
    }

    @Test
    void theAsyncExchangeDoesNotWaitForTheClientOnTheReceivingThread() {
        McpRequestContext context = DefaultMcpRequestContext.of(exchange(new RecordingSession()), REQUEST, true);
        IllegalStateException elicit = assertThrows(IllegalStateException.class, () -> context.elicit(ELICIT));
        assertTrue(elicit.getMessage().startsWith("Elicitation waits") && elicit.getMessage().contains("@ExecuteOn"), elicit.getMessage());
        IllegalStateException sample = assertThrows(IllegalStateException.class, () -> context.sample(SAMPLE));
        assertTrue(sample.getMessage().startsWith("Sampling waits"), sample.getMessage());
        assertEquals(McpSchema.ElicitResult.Action.ACCEPT, CompletableFuture.supplyAsync(() -> context.elicit(ELICIT)).join().action());
    }

    @Test
    void onlyAStringOfAtMost256CharactersOrAnIntegerIsAProgressToken() {
        assertEquals("t".repeat(256), DefaultMcpRequestContext.progressToken(withToken("t".repeat(256))));
        assertEquals(7, DefaultMcpRequestContext.progressToken(withToken(7)));
        assertEquals(7L, DefaultMcpRequestContext.progressToken(withToken(7L)));
        // each progress notification would repeat a long token, or one of a type the protocol does not allow
        assertNull(DefaultMcpRequestContext.progressToken(withToken("t".repeat(257))));
        assertNull(DefaultMcpRequestContext.progressToken(withToken(Map.of("o", "AAAA"))));
        assertNull(DefaultMcpRequestContext.progressToken(withToken(List.of(1, 2))));
        assertNull(DefaultMcpRequestContext.progressToken(withToken(true)));
        assertNull(DefaultMcpRequestContext.progressToken(withToken(1.5e300)));
        assertNull(DefaultMcpRequestContext.progressToken("not a request"));
        RecordingSession session = new RecordingSession();
        McpRequestContext context = DefaultMcpRequestContext.of(exchange(session), withToken(Map.of("o", "AAAA")), false);
        assertNull(context.progressToken());
        context.progress(1);
        assertEquals(List.of(), session.notifications);
    }

    @Test
    void theMetadataOfTheRequestIsReadOnlyAndMayHoldNullValues() {
        Map<String, Object> sent = new HashMap<>();
        sent.put("example.com/trace", "t1");
        sent.put("example.com/parent", null);
        McpSchema.CallToolRequest request = McpSchema.CallToolRequest.builder().name("tool").arguments(Map.of()).meta(sent).build();
        for (Object transport : List.of(McpTransportContext.EMPTY, exchange(new RecordingSession()),
            new McpSyncServerExchange(exchange(new RecordingSession())))) {
            Map<String, Object> meta = DefaultMcpRequestContext.of(transport, request, false).meta();
            assertEquals(sent, meta);
            assertThrows(UnsupportedOperationException.class, () -> meta.put("k", "v"));
        }
    }

    @Test
    void withoutMetadataOrASessionHeaderThereIsNone() {
        McpSchema.CallToolRequest request = McpSchema.CallToolRequest.builder().name("tool").arguments(Map.of()).build();
        McpRequestContext context = DefaultMcpRequestContext.of(exchange(new RecordingSession()), request, false);
        assertEquals(Map.of(), context.meta());
        assertNull(context.sessionId());
    }

    private static McpSchema.CallToolRequest withToken(Object token) {
        return McpSchema.CallToolRequest.builder().name("tool").arguments(Map.of()).meta(Map.of("progressToken", token)).build();
    }

    @Test
    void withoutAProgressTokenTheExchangesSendNoProgress() {
        McpSchema.CallToolRequest withoutToken = McpSchema.CallToolRequest.builder().name("tool").arguments(Map.of()).build();
        RecordingSession syncSession = new RecordingSession();
        DefaultMcpRequestContext.of(new McpSyncServerExchange(exchange(syncSession)), withoutToken, false).progress(1, 2, "half");
        RecordingSession asyncSession = new RecordingSession();
        DefaultMcpRequestContext.of(exchange(asyncSession), withoutToken, false).progress(1, 2, "half");
        assertEquals(List.of(), syncSession.notifications);
        assertEquals(List.of(), asyncSession.notifications);
    }

    @Test
    void aNotificationTheAsyncExchangeFailsToSendDoesNotFailTheMethod() {
        RecordingSession session = new RecordingSession();
        session.failNotifications = true;
        McpRequestContext context = DefaultMcpRequestContext.of(exchange(session), REQUEST, false);
        assertDoesNotThrow(() -> context.progress(1));
        assertDoesNotThrow(() -> context.log(McpSchema.LoggingLevel.INFO, "message"));
        assertEquals(List.of(), session.notifications);
    }

    @Test
    void theEmitterOfTheHttpRequestSendsNotifications() {
        RecordingEmitter emitter = new RecordingEmitter();
        MutableHttpRequest<?> request = HttpRequest.POST("/mcp", "");
        request.setAttribute(McpNotificationEmitter.ATTRIBUTE, emitter);
        McpRequestContext context = DefaultMcpRequestContext.of(
            new HttpRequestMcpTransportContext(request, r -> null, new NoLocale()), REQUEST, false);
        context.progress(1);
        context.log(McpSchema.LoggingLevel.INFO, "message");
        assertEquals(List.of(McpSchema.METHOD_NOTIFICATION_PROGRESS, McpSchema.METHOD_NOTIFICATION_MESSAGE),
            emitter.notifications.stream().map(McpSchema.JSONRPCNotification::method).toList());
        assertFalse(context.isClientDisconnected());
        emitter.disconnected = true;
        assertTrue(context.isClientDisconnected());
    }

    @Test
    void withoutAnExchangeOrAnEmitterNotificationsAreDroppedAndRequestsUnsupported() {
        McpRequestContext context = DefaultMcpRequestContext.of(null, null, false);
        assertSame(McpTransportContext.EMPTY, context.transportContext());
        assertNull(context.progressToken());
        context.progress(1);
        context.log(McpSchema.LoggingLevel.INFO, "message");
        assertFalse(context.isClientDisconnected());
        assertEquals("Elicitation is not supported over the stateless HTTP transport",
            assertThrows(UnsupportedOperationException.class, () -> context.elicit(ELICIT)).getMessage());
        assertEquals("Sampling is not supported over the stateless HTTP transport",
            assertThrows(UnsupportedOperationException.class, () -> context.sample(SAMPLE)).getMessage());
        McpRequestContext withToken = DefaultMcpRequestContext.of(McpTransportContext.EMPTY, REQUEST, false);
        assertEquals("token", withToken.progressToken());
        withToken.progress(1);
    }

    private static void assertNotificationsAndRequests(McpRequestContext context, RecordingSession session) {
        assertEquals("token", context.progressToken());
        context.progress(1);
        context.log(McpSchema.LoggingLevel.INFO, "message");
        assertEquals(List.of(McpSchema.METHOD_NOTIFICATION_PROGRESS, McpSchema.METHOD_NOTIFICATION_MESSAGE), session.notifications);
        assertEquals(McpSchema.ElicitResult.Action.ACCEPT, context.elicit(ELICIT).action());
        assertEquals("sampled", ((McpSchema.TextContent) context.sample(SAMPLE).content()).text());
        assertFalse(context.isClientDisconnected());
    }

    private static McpAsyncServerExchange exchange(RecordingSession session) {
        McpSchema.ClientCapabilities capabilities = McpSchema.ClientCapabilities.builder().elicitation().sampling().build();
        return new McpAsyncServerExchange("session", session, capabilities, new McpSchema.Implementation("client", "1.0"),
            McpTransportContext.create(Map.of()));
    }

    private static final class RecordingSession implements McpLoggableSession {
        private final List<String> notifications = new ArrayList<>();

        @Override
        @SuppressWarnings("unchecked")
        public <T> Mono<T> sendRequest(String method, Object requestParams, TypeRef<T> typeRef) {
            Object result = McpSchema.METHOD_ELICITATION_CREATE.equals(method)
                ? new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.ACCEPT, Map.of())
                : McpSchema.CreateMessageResult.builder().content(new McpSchema.TextContent("sampled")).model("model").build();
            return Mono.just((T) result);
        }

        private boolean failNotifications;

        @Override
        public Mono<Void> sendNotification(String method, Object params) {
            if (failNotifications) {
                return Mono.error(new IllegalStateException("the client is gone"));
            }
            notifications.add(method);
            return Mono.empty();
        }

        @Override
        public Mono<Void> closeGracefully() {
            return Mono.empty();
        }

        @Override
        public void close() {
            // nothing to release
        }

        @Override
        public void setMinLoggingLevel(McpSchema.LoggingLevel minLoggingLevel) {
            // every level is sent
        }

        @Override
        public boolean isNotificationForLevelAllowed(McpSchema.LoggingLevel loggingLevel) {
            return true;
        }
    }

    private static final class RecordingEmitter implements McpNotificationEmitter {
        private final List<McpSchema.JSONRPCNotification> notifications = new ArrayList<>();
        private boolean disconnected;

        @Override
        public void emit(McpSchema.JSONRPCNotification notification) {
            notifications.add(notification);
        }

        @Override
        public boolean isClientDisconnected() {
            return disconnected;
        }
    }

    private static final class NoLocale implements io.micronaut.core.util.LocaleResolver<HttpRequest<?>> {
        @Override
        public Optional<Locale> resolve(HttpRequest<?> request) {
            return Optional.empty();
        }

        @Override
        public Locale resolveOrDefault(HttpRequest<?> request) {
            return Locale.ENGLISH;
        }
    }
}
