package io.micronaut.mcp.server.stateless;

import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Property;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.util.StringUtils;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.modelcontextprotocol.server.McpStatelessServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Singleton;

@Property(name = AbstractModernProtocolTest.PROPERTY, value = StringUtils.TRUE)
@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "micronaut.mcp.server.reactive", value = "false")
@Property(name = "micronaut.mcp.server.info.name", value = "modern-test")
@Property(name = "micronaut.mcp.server.info.version", value = "1.0")
@Property(name = "micronaut.mcp.server.info.instructions", value = "Be nice")
@Property(name = "micronaut.mcp.server.modern-protocol.cache-ttl", value = "5s")
@Property(name = "micronaut.mcp.server.modern-protocol.keep-alive-interval", value = "200ms")
@Property(name = "micronaut.mcp.server.resources.subscribe", value = StringUtils.TRUE)
@MicronautTest
class BlockingModernProtocolTest extends AbstractModernProtocolTest {

    @Requires(property = PROPERTY, value = StringUtils.TRUE)
    @Requires(property = "micronaut.mcp.server.reactive", value = "false")
    @Factory
    static class Tools {
        @Singleton
        @Bean
        McpStatelessServerFeatures.SyncToolSpecification regional() {
            return McpStatelessServerFeatures.SyncToolSpecification.builder()
                .tool(regionalTool())
                .callHandler((context, request) -> McpSchema.CallToolResult.builder().addTextContent((String) request.arguments().get("region")).build())
                .build();
        }

        @Singleton
        @Bean
        McpStatelessServerFeatures.SyncCompletionSpecification items() {
            return new McpStatelessServerFeatures.SyncCompletionSpecification(new McpSchema.ResourceReference("test://items/{id}"),
                (context, request) -> completionWithMetadata());
        }
    }
}
