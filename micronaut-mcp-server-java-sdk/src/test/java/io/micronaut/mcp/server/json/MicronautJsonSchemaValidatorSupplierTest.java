package io.micronaut.mcp.server.json;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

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
    void itDoesNotRetrieveOtherSchemas() {
        assertFalse(validator.validate(Map.of("$ref", "http://localhost:1/schema.json"), Map.of("age", 3)).valid());
    }
}
