package io.micronaut.mcp.server.stateless.sync.tools.toolarglist;

import io.micronaut.serde.annotation.Serdeable;

@Serdeable
record Item(String name) {
}
