package io.micronaut.mcp.server.json;

import com.sun.net.httpserver.HttpServer;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MicronautJsonSchemaValidatorSupplierTest {
    private static final Map<String, Object> SCHEMA = Map.of(
        "type", "object", "properties", Map.of("age", Map.of("type", "integer", "minimum", 0)), "required", List.of("age"));

    private final JsonSchemaValidator validator = McpJsonDefaults.getSchemaValidator();

    @Test
    void theSdkLoadsTheValidatorAsAService() {
        assertInstanceOf(MicronautJsonSchemaValidator.class, validator);
    }

    @Test
    void itValidatesWithoutABeanContext() {
        assertTrue(validator.validate(SCHEMA, Map.of("age", 3)).valid());
        assertTrue(validator.validate(SCHEMA, Map.of("age", 4)).valid());
        JsonSchemaValidator.ValidationResponse invalid = validator.validate(SCHEMA, Map.of("age", -1));
        assertFalse(invalid.valid());
        assertTrue(invalid.errorMessage().contains("age"), invalid.errorMessage());
        assertFalse(validator.validate(SCHEMA, Map.of()).valid());
        assertTrue(validator.validate(Map.of("type", "string"), "text").valid());
    }

    @Test
    void itDoesNotRetrieveOtherSchemas() throws IOException {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            byte[] schema = "{\"type\": \"object\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, schema.length);
            exchange.getResponseBody().write(schema);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/schema.json";
            assertFalse(validator.validate(Map.of("$ref", url), Map.of("age", 3)).valid());
            assertEquals(0, requests.get());
        } finally {
            server.stop(0);
        }
    }
}
