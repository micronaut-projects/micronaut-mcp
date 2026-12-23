package io.micronaut.mcp.docs.tools.toolarg

/*
//tag::fakepackage[]
package example.micronaut

//end::fakepackage[]
 */
//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.annotations.{Tool, ToolArg}
import io.modelcontextprotocol.common.McpTransportContext
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "ToolArgToolsTest")
//tag::clazz[]
@Singleton
class Tools:

  @Tool(name = "fenEvaluation", description = "Evaluate a chess position using a FEN string.")
  def forsythEdwardsNotationEvaluation(
    @ToolArg(name = "fen") forsythEdwardsNotation: String,
    ctx: McpTransportContext
  ): String =
    if forsythEdwardsNotation == "r1bqk2r/ppp2ppp/2n5/1BbpP3/3Nn3/8/PPP2PPP/RNBQK2R w KQkq - 1 8" then "+0.12"
    else "+0.0"
//end::clazz[]
