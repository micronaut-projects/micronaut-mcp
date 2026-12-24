package io.micronaut.mcp.docs.resources

/*
//tag::fakepackage[]
package example.micronaut

//end::fakepackage[]
 */
//tag::imports[]
import io.micronaut.context.annotation.{Factory, Requires}
import io.modelcontextprotocol.server.McpStatelessServerFeatures
import io.modelcontextprotocol.spec.McpSchema
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "ResourcesFactoryTest")
//tag::clazz[]
@Factory
class ResourcesTemplatesFactory(pgnLoader: PgnLoader):

  @Singleton
  def pgnResourceTemplateSpecification(): McpStatelessServerFeatures.SyncResourceTemplateSpecification =
    McpStatelessServerFeatures.SyncResourceTemplateSpecification(
      pgnResourceTemplate,
      (_, request) => ResourcesFactory.readResourceResult(request.uri(), pgnLoader.loadPgn(round(request.uri()))))

  private def round(uri: String): Int = uri.substring(uri.lastIndexOf('/') + 1).toInt

  private def pgnResourceTemplate: McpSchema.ResourceTemplate =
    McpSchema.ResourceTemplate(
      "pgn://round/{round}",
      "2024ChessChampionshipRoundPgn",
      "PGN of a round World Chess Championship 2024",
      "Given a round, it returns a PGN of the World Chess Championship 2024 between Ding Liren and Gukesh Dommaraju",
      ResourcesFactory.PgnMimeType,
      null,
      null)
//end::clazz[]
