package io.micronaut.mcp.docs.tools

/*
//tag::fakepackage[]
package example.micronaut

//end::fakepackage[]
 */
//tag::imports[]
import io.micronaut.context.annotation.{Factory, Requires}
import io.modelcontextprotocol.common.McpTransportContext
import io.modelcontextprotocol.server.McpStatelessServerFeatures
import io.modelcontextprotocol.spec.McpSchema
import jakarta.inject.Singleton

import java.util.{List as JList, Map as JMap}
import java.util.function.BiFunction
//end::imports[]

@Requires(property = "spec.name", value = "ToolsFactoryTest")
//tag::clazz[]
@Factory
class ToolsFactory:

  @Singleton
  def fenEvaluationTool(): McpStatelessServerFeatures.SyncToolSpecification =
    McpStatelessServerFeatures.SyncToolSpecification.builder()
      .tool(tool)
      .callHandler(callHandler)
      .build()

  private def tool: McpSchema.Tool =
    McpSchema.Tool.builder()
      .name("fenEvaluation")
      .description("Evaluate a chess position using a FEN string.")
      .inputSchema(inputSchema)
      .build()

  private def inputSchema: McpSchema.JsonSchema =
    val fenSchema = McpSchema.JsonSchema("string", null, null, null, null, null)
    McpSchema.JsonSchema("object", JMap.of("fen", fenSchema), JList.of("fen"), null, null, null)

  private def callHandler: BiFunction[McpTransportContext, McpSchema.CallToolRequest, McpSchema.CallToolResult] =
    (ctx, req) =>
      val content = evaluation(req.arguments().get("fen").toString)
      McpSchema.CallToolResult.builder().addTextContent(content).isError(false).build()

  private def evaluation(fen: String): String =
    if fen == "r1bqk2r/ppp2ppp/2n5/1BbpP3/3Nn3/8/PPP2PPP/RNBQK2R w KQkq - 1 8" then "+0.12"
    else "+0.0"
//end::clazz[]
