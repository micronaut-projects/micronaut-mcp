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
package io.micronaut.mcp.server.json;

import io.micronaut.core.annotation.Internal;
import io.micronaut.core.type.Argument;
import io.micronaut.core.util.clhm.ConcurrentLinkedHashMap;
import io.micronaut.json.JsonMapper;
import io.micronaut.json.tree.JsonNode;
import io.micronaut.jsonschema.validation.JsonSchemaValidator;
import io.micronaut.jsonschema.validation.ValidationMessage;
import io.micronaut.jsonschema.validation.engine.CompiledJsonSchema;
import io.micronaut.jsonschema.validation.engine.Dialect;
import io.micronaut.jsonschema.validation.engine.JsonSchemaEngine;
import io.micronaut.jsonschema.validation.engine.SchemaRetriever;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * A {@link JsonSchemaValidator} for use without a bean context. It validates against the schemas it is given, and
 * retrieves no other: neither the schemas of types on the classpath nor the documents a {@code $ref} may name, since the
 * schemas of a remote server are not trusted.
 */
@Internal
final class EngineJsonSchemaValidator implements JsonSchemaValidator {
    private static final int SCHEMA_CACHE_CAPACITY = 256;
    private static final Argument<JsonNode> JSON_NODE = Argument.of(JsonNode.class);

    private final JsonMapper jsonMapper;
    private final JsonSchemaEngine engine;
    private final Map<String, CompiledJsonSchema> compiledSchemas = new ConcurrentLinkedHashMap.Builder<String, CompiledJsonSchema>()
        .maximumWeightedCapacity(SCHEMA_CACHE_CAPACITY)
        .build();

    EngineJsonSchemaValidator(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
        this.engine = new JsonSchemaEngine(jsonMapper, SchemaRetriever.NONE, Dialect.DRAFT_2020_12, JsonSchemaEngine.DEFAULT_BASE_URI);
    }

    @Override
    public <T> Set<? extends ValidationMessage> validate(String json, Class<T> type) {
        throw typeSchemasUnsupported();
    }

    @Override
    public <T> Set<? extends ValidationMessage> validate(Object value, Class<T> type) {
        throw typeSchemasUnsupported();
    }

    @Override
    public Set<? extends ValidationMessage> validate(Object value, Map<String, Object> schema) throws IOException {
        return validate(value, jsonMapper.writeValueAsString(schema));
    }

    @Override
    public Set<? extends ValidationMessage> validate(Object value, String schema) throws IOException {
        CompiledJsonSchema compiled = compiledSchemas.get(schema);
        if (compiled == null) {
            compiled = engine.compile(jsonMapper.readValue(schema, JSON_NODE));
            compiledSchemas.put(schema, compiled);
        }
        // As in the validators of Micronaut JSON Schema, a String is JSON text
        JsonNode tree = value instanceof String json ? jsonMapper.readValue(json, JSON_NODE) : jsonMapper.writeValueToTree(value);
        return new LinkedHashSet<>(engine.validate(compiled, tree != null ? tree : JsonNode.nullNode()));
    }

    private static UnsupportedOperationException typeSchemasUnsupported() {
        return new UnsupportedOperationException("The JSON schema of a type can only be read in a bean context");
    }
}
