package io.micronaut.mcp.server.stateless.sync.tools.jsonschema.nested;

import io.micronaut.context.annotation.Requires;
import io.micronaut.mcp.annotations.Tool;
import jakarta.inject.Singleton;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Singleton
@Requires(property = "spec.name", value = "NestedOutputSchemaTest")
class NestedTools {
    @Tool
    ParentView nestedView() {
        return new ParentView(List.of(new ChildView("excerpt", new DetailView("source"))));
    }

    @Tool
    CompletableFuture<ParentView> nestedViewAsync() {
        return CompletableFuture.completedFuture(nestedView());
    }
}
