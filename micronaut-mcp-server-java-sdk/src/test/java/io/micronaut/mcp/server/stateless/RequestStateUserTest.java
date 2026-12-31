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
import io.micronaut.mcp.server.context.MicronautMcpTransportContext;
import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.security.filters.AuthenticationFetcher;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Singleton;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.reactivestreams.Publisher;

import java.security.Principal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
    @CsvSource({"false,none", "false,map", "false,wrapper", "true,none", "true,map", "true,wrapper"})
    void theStateBelongsToTheUser(boolean reactive, String customContext) {
        try (EmbeddedServer server = server(reactive, customContext);
             HttpClient client = server.getApplicationContext().createBean(HttpClient.class, server.getURL())) {
            Map<String, Object> asked = ask(client, "ada", "https://one.example", "1", Map.of());
            assertEquals("input_required", asked.get("resultType"));
            Map<String, Object> answer = Map.of("inputResponses", Map.of("input-0", Map.of("action", "accept")), "requestState", asked.get("requestState"));

            assertInvalidState(client, "alan", "https://one.example", answer);
            assertInvalidState(client, "ada", "https://two.example", answer);
            assertInvalidState(client, "ada", null, answer);
            assertInvalidState(client, null, null, answer);
            // A state issued without a user is not for one
            Map<String, Object> anonymous = new HashMap<>(answer);
            anonymous.put("requestState", ask(client, null, null, "1", Map.of()).get("requestState"));
            assertInvalidState(client, "ada", "https://one.example", anonymous);
            assertTrue(ask(client, null, null, "1", anonymous).toString().contains("ACCEPT"));
            // With a new token
            assertTrue(ask(client, "ada", "https://one.example", "2", answer).toString().contains("ACCEPT"));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aToolTakesTheContextOfTheExtractorByItsType(boolean reactive) {
        try (EmbeddedServer server = server(reactive, "wrapper");
             HttpClient client = server.getApplicationContext().createBean(HttpClient.class, server.getURL())) {
            for (String user : Arrays.asList("ada", null)) {
                String result = ask(client, "host", user, null, "1", Map.of()).toString();
                assertTrue(result.contains("example.com"), result);
            }
        }
    }

    private static EmbeddedServer server(boolean reactive, String customContext) {
        return ApplicationContext.run(EmbeddedServer.class, Map.of(
            "spec.name", "RequestStateUserTest",
            "custom-context", customContext,
            "micronaut.server.port", -1,
            "micronaut.mcp.server.reactive", reactive,
            "micronaut.mcp.server.transport", "HTTP"));
    }

    private static void assertInvalidState(HttpClient client, String user, String issuer, Map<String, Object> answer) {
        HttpClientResponseException e = assertThrows(HttpClientResponseException.class, () -> ask(client, user, issuer, "1", answer));
        String body = e.getResponse().getBody(String.class).orElseThrow();
        assertTrue(body.contains("-32602") && body.contains("requestState"), body);
    }

    private static Map<String, Object> ask(HttpClient client, String user, String issuer, String expiry, Map<String, Object> more) {
        return ask(client, "confirm", user, issuer, expiry, more);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> ask(HttpClient client, String tool, String user, String issuer, String expiry, Map<String, Object> more) {
        Map<String, Object> params = new LinkedHashMap<>(more);
        params.put("name", tool);
        params.put("_meta", Map.of("io.modelcontextprotocol/protocolVersion", VERSION,
            "io.modelcontextprotocol/clientCapabilities", Map.of("elicitation", Map.of())));
        MutableHttpRequest<?> request = HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/call", "params", params))
            .header("MCP-Protocol-Version", VERSION).header("Mcp-Method", "tools/call").header("Mcp-Name", tool);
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
                return Publishers.empty();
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
    @Requires(property = "custom-context", value = "map")
    @Replaces(McpTransportContextExtractor.class)
    @Singleton
    static class CustomExtractor implements McpTransportContextExtractor<HttpRequest<?>> {
        @Override
        public McpTransportContext extract(HttpRequest<?> request) {
            return McpTransportContext.create(Map.of("tenant", "acme"));
        }
    }

    /**
     * Has the attributes of the request, but not its user.
     */
    @Requires(property = "spec.name", value = "RequestStateUserTest")
    @Requires(property = "custom-context", value = "wrapper")
    @Replaces(McpTransportContextExtractor.class)
    @Singleton
    static class WrappingExtractor implements McpTransportContextExtractor<HttpRequest<?>> {
        @Override
        public McpTransportContext extract(HttpRequest<?> request) {
            return new WrappingContext(request);
        }
    }

    record WrappingContext(HttpRequest<?> request) implements MicronautMcpTransportContext {
        @Override
        public Object get(String key) {
            return key.equals("micronaut.AUTHENTICATION") ? null : request.getAttribute(key).orElse(null);
        }

        @Override
        public Locale locale() {
            return Locale.ROOT;
        }

        @Override
        public String host() {
            return "example.com";
        }

        @Override
        public Principal principal() {
            return () -> "shared";
        }

        @Override
        public String lastEventId() {
            return null;
        }

        @Override
        public String sessionId() {
            return null;
        }

        @Override
        public String protocolVersion() {
            return VERSION;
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

    @Requires(property = "spec.name", value = "RequestStateUserTest")
    @Requires(property = "custom-context", value = "wrapper")
    @Singleton
    static class ContextTools {
        @Tool
        String host(WrappingContext context) {
            return context.host();
        }
    }
}
