package io.micronaut.mcp.docs.tools.jsonschema.output

/*
//tag::fakepackage[]
package example.micronaut

//end::fakepackage[]
 */
//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.annotations.Tool
import io.micronaut.mcp.docs.tools.jsonschema.FenEvaluationRequest
import io.micronaut.mcp.server.context.MicronautMcpTransportContext
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "OutputJsonSchemaToolsTest")
//tag::clazz[]
@Singleton
class Tools:

  @Tool(description = "Evaluate a chess position using a FEN string.")
  def fenEvaluation(req: FenEvaluationRequest, ctx: MicronautMcpTransportContext): FenEvaluationResponse =
    if req.fen == "r1bqk2r/ppp2ppp/2n5/1BbpP3/3Nn3/8/PPP2PPP/RNBQK2R w KQkq - 1 8" then
      FenEvaluationResponse(req.fen, "+0.12")
    else
      FenEvaluationResponse(req.fen, "+0.0")
//end::clazz[]
