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
package io.micronaut.mcp.server.registry;

import io.micronaut.core.type.Argument;
import io.micronaut.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Makes generated references in an advertised schema usable without the server's classpath.
 *
 * <p>Generated schemas name each other by classpath location, {@code classpath:META-INF/schemas/<name>.schema.json},
 * which a client cannot resolve; every such document reachable from the root is copied into its {@code $defs}.
 *
 * <p>A bundled root takes its own {@code $id}, the generated one plus {@code ?bundled}: with the
 * added {@code $defs} it no longer equals the generated document, and clients such as Ajv share one
 * {@code $id} registry across every tool, so a copy embedded verbatim by another tool would
 * otherwise resolve ambiguously. A root that is referred to is embedded verbatim as a definition.
 */
final class SchemaBundler {
    private static final String CLASSPATH = "classpath";

    private final JsonMapper mapper;
    private final ClassLoader classLoader;

    SchemaBundler(JsonMapper mapper, ClassLoader classLoader) {
        this.mapper = mapper;
        this.classLoader = classLoader;
    }

    String bundle(String json) {
        try {
            Map<String, Object> root = mapper.readValue(json, Argument.mapOf(String.class, Object.class));
            if (!(root.get("$id") instanceof String id)) {
                return json;
            }
            URI rootUri = URI.create(id);
            if (!rootUri.isAbsolute()) {
                return json;
            }
            Map<String, Object> definitions = new LinkedHashMap<>();
            if (root.get("$defs") instanceof Map<?, ?> existing) {
                existing.forEach((key, value) -> definitions.put((String) key, value));
            }
            Set<URI> loaded = new HashSet<>();
            indexIds(root, rootUri, loaded);
            int originalSize = loaded.size();
            collect(root, rootUri, definitions, loaded);
            if (loaded.size() == originalSize) {
                return json;
            }
            root.put("$defs", definitions);
            if (refersTo(root, rootUri, rootUri)) {
                String key = "__micronaut_root";
                while (definitions.containsKey(key)) {
                    key += "_";
                }
                definitions.put(key, mapper.readValue(json, Argument.mapOf(String.class, Object.class)));
            }
            root.put("$id", id + "?bundled");
            return mapper.writeValueAsString(root);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot bundle generated tool output schema", e);
        }
    }

    private void indexIds(Object value, URI base, Set<URI> loaded) {
        if (value instanceof Map<?, ?> object) {
            URI current = object.get("$id") instanceof String id ? base.resolve(id) : base;
            if (object.containsKey("$id")) {
                loaded.add(current);
            }
            object.values().forEach(child -> indexIds(child, current, loaded));
        } else if (value instanceof List<?> list) {
            list.forEach(child -> indexIds(child, base, loaded));
        }
    }

    private static boolean refersTo(Object value, URI current, URI target) {
        if (value instanceof Map<?, ?> object) {
            URI base = object.get("$id") instanceof String id ? current.resolve(id) : current;
            if (object.get("$ref") instanceof String reference
                && URI.create(base.resolve(reference).toString().split("#", 2)[0]).equals(target)) {
                return true;
            }
            return object.values().stream().anyMatch(child -> refersTo(child, base, target));
        }
        return value instanceof List<?> list && list.stream().anyMatch(child -> refersTo(child, current, target));
    }

    private void collect(Object value, URI current, Map<String, Object> definitions, Set<URI> loaded)
        throws IOException {
        if (value instanceof Map<?, ?> raw) {
            Map<?, ?> object = raw;
            URI base = object.get("$id") instanceof String id ? current.resolve(id) : current;
            if (object.get("$ref") instanceof String reference) {
                URI resolved = base.resolve(reference);
                URI document = URI.create(resolved.toString().split("#", 2)[0]);
                if (!loaded.contains(document)) {
                    load(document, definitions, loaded);
                }
            }
            for (Object child : object.values()) {
                collect(child, base, definitions, loaded);
            }
        } else if (value instanceof List<?> list) {
            for (Object child : list) {
                collect(child, current, definitions, loaded);
            }
        }
    }

    private void load(URI document, Map<String, Object> definitions, Set<URI> loaded) throws IOException {
        if (!CLASSPATH.equals(document.getScheme()) || !document.getSchemeSpecificPart().endsWith(".schema.json")) {
            return;
        }
        String path = document.getSchemeSpecificPart();
        try (InputStream stream = classLoader.getResourceAsStream(path)) {
            if (stream == null) {
                return;
            }
            Map<String, Object> schema = mapper.readValue(new String(stream.readAllBytes(), StandardCharsets.UTF_8),
                Argument.mapOf(String.class, Object.class));
            if (!document.toString().equals(schema.get("$id"))) {
                return;
            }
            String key = "__micronaut_" + loaded.size();
            while (definitions.containsKey(key)) {
                key += "_";
            }
            loaded.add(document);
            definitions.put(key, schema);
            collect(schema, document, definitions, loaded);
        }
    }
}
