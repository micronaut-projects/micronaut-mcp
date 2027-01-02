package io.micronaut.mcp.server.stateless.sync.tools.toolarglist;

import io.micronaut.context.annotation.Requires;
import io.micronaut.mcp.annotations.Tool;
import io.micronaut.mcp.annotations.ToolArg;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Requires(property = "spec.name", value = "StatelessSyncToolArgListTest")
@Singleton
class Tools {
    private final AtomicInteger calls = new AtomicInteger();

    int calls() {
        return calls.get();
    }

    @Tool(name = "join", description = "Join the items' names in order.")
    String join(@ToolArg(name = "items") List<Item> items) {
        calls.incrementAndGet();
        return items.stream().map(Item::name).collect(Collectors.joining(","));
    }
}
