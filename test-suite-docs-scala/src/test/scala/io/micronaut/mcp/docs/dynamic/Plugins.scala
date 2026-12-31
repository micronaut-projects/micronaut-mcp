package io.micronaut.mcp.docs.dynamic

import io.micronaut.context.annotation.Requires
//tag::imports[]
import io.modelcontextprotocol.server.{McpStatelessServerFeatures, McpStatelessSyncServer}
import io.modelcontextprotocol.spec.McpSchema
import jakarta.inject.Singleton

import java.util.Map as JMap
//end::imports[]

@Requires(property = "spec.name", value = "PluginsTest")
//tag::clazz[]
@Singleton
class Plugins(server: McpStatelessSyncServer):

  def install(name: String): Unit =
    server.addTool(McpStatelessServerFeatures.SyncToolSpecification.builder()
      .tool(McpSchema.Tool.builder().name(name).inputSchema(JMap.of[String, Object]("type", "object")).build())
      .callHandler((context, request) => McpSchema.CallToolResult.builder().addTextContent("installed").build())
      .build())

  def uninstall(name: String): Unit =
    server.removeTool(name)
//end::clazz[]
