package io.micronaut.mcp.server.stateless.sync.tools.toolarglist;

import io.micronaut.context.annotation.Requires;
import io.micronaut.mcp.annotations.Tool;
import io.micronaut.mcp.annotations.ToolArg;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.stream.Collectors;

@Requires(property = "spec.name", value = "StatelessSyncToolArgListTest")
@Singleton
class Tools {
    @Tool(name = "join", description = "Join the items' names in order.")
    String join(@ToolArg(name = "items") List<Item> items) {
        return items.stream().map(Item::name).collect(Collectors.joining(","));
    }
}
