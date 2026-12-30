package io.micronaut.mcp.server.stateless;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.exceptions.ConfigurationException;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.json.JsonMapper;
import io.micronaut.mcp.annotations.Tool;
import io.micronaut.mcp.server.context.McpRequestContext;
import io.micronaut.runtime.server.EmbeddedServer;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Singleton;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModernProtocolConfigurationTest {
    private static final String SPEC = "ModernProtocolConfigurationTest";
    private static final String PREFIX = "micronaut.mcp.server.modern-protocol.";
    private static final String VERSION = "2026-07-28";
    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @Test
    void theVersionCanBeTurnedOff() {
        try (EmbeddedServer server = server(Map.of(PREFIX + "enabled", false)); HttpClient client = client(server)) {
            assertFalse(server.getApplicationContext().containsBean(ModernProtocolHandler.class));
            HttpClientResponseException e = assertThrows(HttpClientResponseException.class, () -> ask(client, Map.of()));
            assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
            String body = e.getResponse().getBody(String.class).orElseThrow();
            assertTrue(body.contains("-32600") && body.contains("Unsupported protocol version: " + VERSION), body);
        }
    }

    @Test
    void instancesWithTheSameSecretAcceptTheStateOfEachOther() {
        try (EmbeddedServer first = server(Map.of(PREFIX + "request-state-secret", SECRET));
             EmbeddedServer second = server(Map.of(PREFIX + "request-state-secret", SECRET));
             EmbeddedServer other = server(Map.of());
             HttpClient firstClient = client(first);
             HttpClient secondClient = client(second);
             HttpClient otherClient = client(other)) {
            Map<String, Object> answer = answer(ask(firstClient, Map.of()));
            assertTrue(ask(secondClient, answer).toString().contains("ACCEPT"));
            assertInvalidState(otherClient, answer);
        }
    }

    @Test
    void eachLineOfFormattedJsonIsPartOfTheEvent() throws IOException {
        try (EmbeddedServer server = server(Map.of("micronaut.serde.jackson.pretty-print", true, AbstractModernProtocolTest.PROPERTY, true));
             HttpClient client = client(server)) {
            String body = client.toBlocking().retrieve(HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "example/echo", "params",
                    Map.of("text", "hi", "_meta", Map.of("io.modelcontextprotocol/protocolVersion", VERSION, "io.modelcontextprotocol/clientCapabilities", Map.of()))))
                .accept("application/json", "text/event-stream")
                .header("MCP-Protocol-Version", VERSION).header("Mcp-Method", "example/echo"));
            List<List<String>> events = Stream.of(body.split("\n\n")).map(event -> event.lines().filter(line -> !line.startsWith(":")).toList())
                .filter(lines -> !lines.isEmpty()).toList();
            assertEquals(2, events.size(), body);
            for (List<String> lines : events) {
                assertTrue(lines.size() > 1 && lines.stream().allMatch(line -> line.startsWith("data: ")), body);
                String json = lines.stream().map(line -> line.substring("data: ".length())).collect(Collectors.joining("\n"));
                assertEquals("2.0", server.getApplicationContext().getBean(JsonMapper.class).readValue(json, Argument.mapOf(String.class, Object.class)).get("jsonrpc"));
            }
        }
    }

    @Test
    void theStateExpires() {
        try (EmbeddedServer server = server(Map.of(PREFIX + "request-state-ttl", "-1s")); HttpClient client = client(server)) {
            assertInvalidState(client, answer(ask(client, Map.of())));
        }
    }

    @Test
    void aShortSecretIsRejected() {
        try (EmbeddedServer server = server(Map.of())) {
            ApplicationContext context = server.getApplicationContext();
            assertInstanceOf(SignedRequestStateCodec.class, context.getBean(RequestStateCodec.class));
        }
        Throwable failure = assertThrows(RuntimeException.class, () -> server(Map.of(PREFIX + "request-state-secret", "short")).close());
        while (failure.getCause() != null && !(failure instanceof ConfigurationException)) {
            failure = failure.getCause();
        }
        assertTrue(failure.getMessage().contains("request-state-secret must have at least 32 bytes"), failure.getMessage());
    }

    private static void assertInvalidState(HttpClient client, Map<String, Object> answer) {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class, () -> ask(client, answer));
        String body = e.getResponse().getBody(String.class).orElseThrow();
        assertTrue(body.contains("-32602") && body.contains("requestState"), body);
    }

    private static Map<String, Object> answer(Map<String, Object> asked) {
        assertEquals("input_required", asked.get("resultType"), asked.toString());
        return Map.of("inputResponses", Map.of("input-0", Map.of("action", "accept")), "requestState", asked.get("requestState"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> ask(HttpClient client, Map<String, Object> more) {
        Map<String, Object> params = new LinkedHashMap<>(more);
        params.put("name", "confirm");
        params.put("_meta", Map.of("io.modelcontextprotocol/protocolVersion", VERSION,
            "io.modelcontextprotocol/clientCapabilities", Map.of("elicitation", Map.of())));
        HttpResponse<Map<String, Object>> response = client.toBlocking().exchange(
            HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/call", "params", params))
                .header("MCP-Protocol-Version", VERSION).header("Mcp-Method", "tools/call").header("Mcp-Name", "confirm"),
            Argument.mapOf(String.class, Object.class), Argument.STRING);
        return (Map<String, Object>) response.body().get("result");
    }

    private static HttpClient client(EmbeddedServer server) {
        return server.getApplicationContext().createBean(HttpClient.class, server.getURL());
    }

    private static EmbeddedServer server(Map<String, Object> properties) {
        Map<String, Object> all = new HashMap<>(properties);
        all.put("spec.name", SPEC);
        all.put("micronaut.server.port", -1);
        all.put("micronaut.mcp.server.transport", "HTTP");
        return ApplicationContext.run(EmbeddedServer.class, all);
    }

    @Requires(property = "spec.name", value = SPEC)
    @Singleton
    static class Tools {
        @Tool
        String confirm(McpRequestContext context) {
            return context.elicit(McpSchema.ElicitFormRequest.builder("Sure?", Map.of("type", "object", "properties", Map.of(), "required", List.of())).build())
                .action().name();
        }
    }
}
