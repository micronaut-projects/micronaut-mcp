package io.micronaut.mcp.server.registry;

import io.micronaut.core.type.Argument;
import io.micronaut.json.JsonMapper;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest
class SchemaBundlerTest {
    @Test
    void bundlesAReferencedCycleOnceAndLeavesExternalReferencesAlone(JsonMapper mapper) throws IOException {
        String root = """
            {"$id":"classpath:META-INF/schemas/root.schema.json","type":"object",
             "properties":{"child":{"$ref":"classpath:META-INF/schemas/child.schema.json"},
                           "remote":{"$ref":"https://example.org/external.json"}},
             "$defs":{"__micronaut_1":{"type":"string"}}}
            """;
        String child = """
            {"$id":"classpath:META-INF/schemas/child.schema.json","type":"object",
             "properties":{"parent":{"$ref":"classpath:META-INF/schemas/root.schema.json"}}}
            """;
        ClassLoader resources = new ClassLoader() {
            @Override
            public InputStream getResourceAsStream(String name) {
                if (name.equals("META-INF/schemas/child.schema.json")) {
                    return new ByteArrayInputStream(child.getBytes(StandardCharsets.UTF_8));
                }
                return null;
            }
        };
        var bundler = new SchemaBundler(mapper, resources);
        String bundled = bundler.bundle(root);
        Map<String, Object> schema = mapper.readValue(bundled, Argument.mapOf(String.class, Object.class));
        Map<?, ?> definitions = (Map<?, ?>) schema.get("$defs");
        assertEquals(3, definitions.size());
        assertTrue(definitions.containsKey("__micronaut_1"));
        assertTrue(bundled.contains("https://example.org/external.json"));
        assertTrue(bundled.contains("classpath:META-INF/schemas/child.schema.json"));
        assertEquals("classpath:META-INF/schemas/root.schema.json?bundled", schema.get("$id"));
        assertEquals(mapper.readValue(root, Argument.mapOf(String.class, Object.class)),
            definitions.get("__micronaut_root"));
    }

    @Test
    void anUnreferencedBundledRootTakesItsOwnIdAndIsNotEmbedded(JsonMapper mapper)
        throws IOException {
        String view = """
            {"$id":"classpath:META-INF/schemas/view.schema.json","type":"object",
             "properties":{"leaf":{"$ref":"classpath:META-INF/schemas/leaf.schema.json"}}}
            """;
        String leaf = """
            {"$id":"classpath:META-INF/schemas/leaf.schema.json","type":"string"}
            """;
        ClassLoader resources = new ClassLoader() {
            @Override
            public InputStream getResourceAsStream(String name) {
                return name.equals("META-INF/schemas/leaf.schema.json")
                    ? new ByteArrayInputStream(leaf.getBytes(StandardCharsets.UTF_8)) : null;
            }
        };
        var bundler = new SchemaBundler(mapper, resources);
        Map<String, Object> schema = mapper.readValue(bundler.bundle(view), Argument.mapOf(String.class, Object.class));
        assertEquals("classpath:META-INF/schemas/view.schema.json?bundled", schema.get("$id"));
        assertEquals(1, ((Map<?, ?>) schema.get("$defs")).size());
    }
}
