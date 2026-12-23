package io.micronaut.mcp.docs.resources

/*
//tag::fakepackage[]
package example.micronaut

//end::fakepackage[]
 */
//tag::imports[]
import io.micronaut.context.annotation.{Context, EachBean, Factory, Requires}
import io.micronaut.context.exceptions.ConfigurationException
import io.micronaut.core.io.ResourceLoader
import io.modelcontextprotocol.server.McpStatelessServerFeatures
import io.modelcontextprotocol.spec.McpSchema
import jakarta.inject.Singleton

import scala.jdk.CollectionConverters.*
import scala.jdk.OptionConverters.*
import scala.util.Using
//end::imports[]

@Requires(property = "spec.name", value = "ResourcesFactoryTest")
//tag::clazz[]
@Context
@Factory
class ResourcesFactory(resourceLoader: ResourceLoader, pgnLoader: PgnLoader):

  @EachBean(classOf[PgnFile])
  @Singleton
  def createPgnSyncResourceSpecification(pgnFile: PgnFile): McpStatelessServerFeatures.SyncResourceSpecification =
    McpStatelessServerFeatures.SyncResourceSpecification(
      resource(pgnFile),
      (_, request) => ResourcesFactory.readResourceResult(request.uri(), pgnLoader))

  private def resource(pgnFile: PgnFile): McpSchema.Resource =
    val round = pgnFile.round
    val title = s"PGN of the Round $round game of the World Chess Championship"
    val size = pgnSize(pgnFile.path).getOrElse(
      throw ConfigurationException(s"unable find resource for path ${pgnFile.path}"))
    McpSchema.Resource(
      s"pgn://round/$round",
      s"round${round}PgnFideWCC2024",
      title,
      s"$title between Ding Liren and Gukesh Dommaraju",
      ResourcesFactory.PgnMimeType,
      size,
      null,
      null)

  private def pgnSize(path: String): Option[Long] =
    resourceLoader.getResourceAsStream(path).toScala
      .map(inputStream => Using.resource(inputStream)(_.readAllBytes().length.toLong))

object ResourcesFactory:

  val PgnMimeType = "application/x-chess-pgn"

  def readResourceResult(uri: String, pgnLoader: PgnLoader): McpSchema.ReadResourceResult =
    val round = uri.substring(uri.lastIndexOf('/') + 1).toInt
    val contents: List[McpSchema.ResourceContents] = pgnLoader.loadPgn(round)
      .map(text => McpSchema.TextResourceContents(uri, PgnMimeType, text))
      .toList
    McpSchema.ReadResourceResult(contents.asJava)
//end::clazz[]
