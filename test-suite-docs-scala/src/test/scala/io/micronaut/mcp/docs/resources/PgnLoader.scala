package io.micronaut.mcp.docs.resources

import io.micronaut.core.io.ResourceLoader
import jakarta.inject.Singleton

import java.nio.charset.StandardCharsets
import scala.jdk.OptionConverters.*
import scala.util.Using

/**
 * Loads the PGN of a round of the World Chess Championship 2024 from the classpath.
 */
@Singleton
class PgnLoader(resourceLoader: ResourceLoader):

  def loadPgn(round: Int): Option[String] =
    resourceLoader.getResourceAsStream(s"classpath:fidewwc2024/round_$round.pgn").toScala
      .map(inputStream => Using.resource(inputStream)(in => String(in.readAllBytes(), StandardCharsets.UTF_8)))
