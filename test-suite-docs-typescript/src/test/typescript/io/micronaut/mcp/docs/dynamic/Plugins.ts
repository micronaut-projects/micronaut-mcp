import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { McpStatelessServerFeatures, McpStatelessSyncServer } from "java:io.modelcontextprotocol.server";
import { McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "PluginsTest" })
//tag::clazz[]
@Singleton
export class Plugins {

    constructor(private readonly server: McpStatelessSyncServer) {
    }

    install(name: string): void {
        this.server.addTool(McpStatelessServerFeatures.SyncToolSpecification.builder()
            .tool(McpSchema.Tool.builder().name(name).inputSchema({ type: "object" }).build())
            .callHandler((context, request) => McpSchema.CallToolResult.builder().addTextContent("installed").build())
            .build());
    }

    uninstall(name: string): void {
        this.server.removeTool(name);
    }
}
//end::clazz[]
