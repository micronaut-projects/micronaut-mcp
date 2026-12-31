package io.micronaut.mcp.docs.resources

import io.micronaut.context.annotation.{EachProperty, Parameter, Requires}
import io.micronaut.core.naming.Named

/**
 * Configuration of a PGN file: `pgn.<name>.path` and `pgn.<name>.round`.
 */
@Requires(property = "spec.name", value = "ResourcesFactoryTest")
@EachProperty("pgn")
class PgnFile(@Parameter name: String) extends Named:

  var path: String = null

  var round: Int = 0

  override def getName: String = name
