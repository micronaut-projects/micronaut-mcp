package io.micronaut.mcp.server.stateless.sync.tools.jsonschema.nested;

import io.micronaut.context.annotation.Property;
import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.json.JsonMapper;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import java.io.IOException;
import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "NestedOutputSchemaTest")
@MicronautTest
class NestedOutputSchemaTest {
    @Test
    void advertisedSchemaResolvesNestedViewsWithoutAnotherServer(@Client("/") HttpClient client,
                                                                    JsonMapper mapper) throws IOException {
        String reply = client.toBlocking().retrieve(HttpRequest.POST("/mcp", """
            {"jsonrpc":"2.0","id":3,"method":"tools/list","params":{}}
            """));
        Map<String, Object> response = mapper.readValue(reply, Argument.mapOf(String.class, Object.class));
        Map<?, ?> result = (Map<?, ?>) response.get("result");
        List<?> tools = (List<?>) result.get("tools");
        assertEquals(2, tools.size());
        for (Object tool : tools) {
            Map<?, ?> schema = (Map<?, ?>) ((Map<?, ?>) tool).get("outputSchema");
            assertFalse(schema.isEmpty());
            Set<String> ids = new HashSet<>();
            collectIds(schema, ids);
            assertReferencesResolve(schema, URI.create((String) schema.get("$id")), ids);
            String advertised = mapper.writeValueAsString(schema);
            assertTrue(advertised.contains("\"text\""), advertised);
            assertTrue(advertised.contains("\"id\""), advertised);
        }
    }

    @Test
    void populatedResultValidatesAgainstTheAdvertisedSchema(@Client("/") HttpClient client,
                                                              JsonMapper mapper) throws IOException {
        String reply = client.toBlocking().retrieve(HttpRequest.POST("/mcp", """
            {"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"nestedView","arguments":{}}}
            """));
        Map<String, Object> response = mapper.readValue(reply, Argument.mapOf(String.class, Object.class));
        Map<?, ?> result = (Map<?, ?>) response.get("result");
        assertEquals(false, result.get("isError"), reply);
        Map<?, ?> content = (Map<?, ?>) result.get("structuredContent");
        Map<?, ?> child = (Map<?, ?>) ((List<?>) content.get("items")).getFirst();
        assertEquals("excerpt", child.get("text"));
        assertEquals("source", ((Map<?, ?>) child.get("source")).get("id"));
    }

    private static void collectIds(Object node, Set<String> ids) {
        if (node instanceof Map<?, ?> object) {
            if (object.get("$id") instanceof String id) {
                ids.add(id);
            }
            object.values().forEach(value -> collectIds(value, ids));
        } else if (node instanceof List<?> list) {
            list.forEach(value -> collectIds(value, ids));
        }
    }

    private static void assertReferencesResolve(Object node, URI base, Set<String> ids) {
        if (node instanceof Map<?, ?> object) {
            URI current = object.get("$id") instanceof String id ? base.resolve(id) : base;
            if (object.get("$ref") instanceof String ref) {
                String document = current.resolve(ref).toString().split("#", 2)[0];
                assertTrue(ids.contains(document), "reference must be self-contained: " + ref);
            }
            object.values().forEach(value -> assertReferencesResolve(value, current, ids));
        } else if (node instanceof List<?> list) {
            list.forEach(value -> assertReferencesResolve(value, base, ids));
        }
    }
}
