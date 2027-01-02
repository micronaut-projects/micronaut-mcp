package io.micronaut.mcp.server.stateless.sync.tools.jsonschema.nested;

import io.micronaut.core.annotation.Introspected;
import io.micronaut.jsonschema.JsonSchema;
import java.util.List;

@Introspected
@JsonSchema
public record ParentView(List<ChildView> items) {
}
