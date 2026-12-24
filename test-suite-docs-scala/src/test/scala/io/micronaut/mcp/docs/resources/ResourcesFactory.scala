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

import java.nio.charset.StandardCharsets
import scala.jdk.CollectionConverters.*
import scala.jdk.OptionConverters.*
import scala.util.Using
//end::imports[]

@Requires(property = "spec.name", value = "ResourcesFactoryTest")
//tag::clazz[]
@Context
@Factory
class ResourcesFactory(resourceLoader: ResourceLoader):

  @EachBean(classOf[PgnFile])
  @Singleton
  def createPgnSyncResourceSpecification(pgnFile: PgnFile): McpStatelessServerFeatures.SyncResourceSpecification =
    McpStatelessServerFeatures.SyncResourceSpecification(
      resource(pgnFile),
      (_, request) => ResourcesFactory.readResourceResult(request.uri(), pgnText(pgnFile.path)))

  private def resource(pgnFile: PgnFile): McpSchema.Resource =
    val round = pgnFile.round
    val title = s"PGN of the Round $round game of the World Chess Championship"
    val size = pgn(pgnFile.path).map(_.length.toLong).getOrElse(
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

  private def pgnText(path: String): Option[String] =
    pgn(path).map(bytes => String(bytes, StandardCharsets.UTF_8))

  private def pgn(path: String): Option[Array[Byte]] =
    resourceLoader.getResourceAsStream(path).toScala
      .map(inputStream => Using.resource(inputStream)(_.readAllBytes()))

object ResourcesFactory:

  val PgnMimeType = "application/x-chess-pgn"

  def readResourceResult(uri: String, pgn: Option[String]): McpSchema.ReadResourceResult =
    val contents: List[McpSchema.ResourceContents] = pgn
      .map(text => McpSchema.TextResourceContents(uri, PgnMimeType, text))
      .toList
    McpSchema.ReadResourceResult(contents.asJava)
//end::clazz[]
