package io.micronaut.mcp.server.stateless;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Replaces;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.async.publisher.Publishers;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.mcp.annotations.Tool;
import io.micronaut.mcp.server.context.McpRequestContext;
import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.security.filters.AuthenticationFetcher;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Singleton;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.reactivestreams.Publisher;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The state of a request that waits for input is only accepted from the user it was issued to.
 */
class RequestStateUserTest {
    private static final String VERSION = "2026-07-28";

    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void theStateBelongsToTheUser(boolean reactive, boolean customContext) {
        try (EmbeddedServer server = ApplicationContext.run(EmbeddedServer.class, Map.of(
                "spec.name", "RequestStateUserTest",
                "custom-context", customContext,
                "micronaut.server.port", -1,
                "micronaut.mcp.server.reactive", reactive,
                "micronaut.mcp.server.transport", "HTTP"));
             HttpClient client = server.getApplicationContext().createBean(HttpClient.class, server.getURL())) {
            Map<String, Object> asked = ask(client, "ada", "https://one.example", "1", Map.of());
            assertEquals("input_required", asked.get("resultType"));
            Map<String, Object> answer = Map.of("inputResponses", Map.of("input-0", Map.of("action", "accept")), "requestState", asked.get("requestState"));

            assertInvalidState(client, "alan", "https://one.example", answer);
            assertInvalidState(client, "ada", "https://two.example", answer);
            assertInvalidState(client, "ada", null, answer);
            assertInvalidState(client, null, null, answer);
            // With a new token
            assertTrue(ask(client, "ada", "https://one.example", "2", answer).toString().contains("ACCEPT"));
        }
    }

    private static void assertInvalidState(HttpClient client, String user, String issuer, Map<String, Object> answer) {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class, () -> ask(client, user, issuer, "1", answer));
        String body = e.getResponse().getBody(String.class).orElseThrow();
        assertTrue(body.contains("-32602") && body.contains("requestState"), body);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> ask(HttpClient client, String user, String issuer, String expiry, Map<String, Object> more) {
        Map<String, Object> params = new LinkedHashMap<>(more);
        params.put("name", "confirm");
        params.put("_meta", Map.of("io.modelcontextprotocol/protocolVersion", VERSION,
            "io.modelcontextprotocol/clientCapabilities", Map.of("elicitation", Map.of())));
        MutableHttpRequest<?> request = HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/call", "params", params))
            .header("MCP-Protocol-Version", VERSION).header("Mcp-Method", "tools/call").header("Mcp-Name", "confirm");
        if (user != null) {
            request.header("X-User", user).header("X-Expiry", expiry);
        }
        if (issuer != null) {
            request.header("X-Issuer", issuer);
        }
        return (Map<String, Object>) client.toBlocking().retrieve(request, Argument.mapOf(String.class, Object.class), Argument.STRING).get("result");
    }

    @Requires(property = "spec.name", value = "RequestStateUserTest")
    @Singleton
    static class HeaderAuthentication implements AuthenticationFetcher<HttpRequest<?>> {
        @Override
        public Publisher<Authentication> fetchAuthentication(HttpRequest<?> request) {
            String user = request.getHeaders().get("X-User");
            if (user == null) {
                return Publishers.just(Authentication.build("anonymous"));
            }
            Map<String, Object> attributes = new HashMap<>();
            attributes.put("exp", request.getHeaders().get("X-Expiry"));
            if (request.getHeaders().contains("X-Issuer")) {
                attributes.put("iss", request.getHeaders().get("X-Issuer"));
            }
            return Publishers.just(Authentication.build(user, attributes));
        }
    }

    @Requires(property = "spec.name", value = "RequestStateUserTest")
    @Requires(property = "custom-context", value = "true")
    @Replaces(McpTransportContextExtractor.class)
    @Singleton
    static class CustomExtractor implements McpTransportContextExtractor<HttpRequest<?>> {
        @Override
        public McpTransportContext extract(HttpRequest<?> request) {
            return McpTransportContext.create(Map.of("tenant", "acme"));
        }
    }

    @Requires(property = "spec.name", value = "RequestStateUserTest")
    @Singleton
    static class Tools {
        @Tool
        String confirm(McpRequestContext context) {
            return context.elicit(McpSchema.ElicitFormRequest.builder("Sure?", Map.of("type", "object", "properties", Map.of(), "required", List.of())).build())
                .action().name();
        }
    }
}
