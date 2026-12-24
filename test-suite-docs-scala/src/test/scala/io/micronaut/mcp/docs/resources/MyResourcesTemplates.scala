package io.micronaut.mcp.docs.resources

//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.annotations.ResourceTemplate
import io.modelcontextprotocol.spec.{McpError, McpSchema}
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "MyResourcesTemplatesTest")
//tag::clazz[]
@Singleton
class MyResourcesTemplates(pgnLoader: PgnLoader):

  @ResourceTemplate(
    uriTemplate = "pgn://round/{round}",
    mimeType = "application/x-chess-pgn",
    name = "2024ChessChampionshipRoundPgn",
    title = "PGN of a round World Chess Championship 2024",
    description = "Given a round, it returns a PGN of the World Chess Championship 2024 between Ding Liren and Gukesh Dommaraju"
  )
  def pgn(round: Int): String =
    pgnLoader.loadPgn(round).getOrElse(
      throw McpError(McpSchema.JSONRPCResponse.JSONRPCError(
        McpSchema.ErrorCodes.RESOURCE_NOT_FOUND, "resource for round not found", null)))
//end::clazz[]
