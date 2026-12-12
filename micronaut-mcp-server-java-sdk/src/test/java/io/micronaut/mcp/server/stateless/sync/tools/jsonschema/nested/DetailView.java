package io.micronaut.mcp.server.stateless.sync.tools.jsonschema.nested;

import io.micronaut.core.annotation.Introspected;
import io.micronaut.jsonschema.JsonSchema;

@Introspected
@JsonSchema
public record DetailView(String id) {
}
