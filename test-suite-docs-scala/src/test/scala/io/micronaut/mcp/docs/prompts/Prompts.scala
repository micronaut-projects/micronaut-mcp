package io.micronaut.mcp.docs.prompts

import io.micronaut.context.annotation.Requires
//tag::imports[]
import io.micronaut.mcp.annotations.{Prompt, PromptArg}
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "PromptsTest")
//tag::clazz[]
@Singleton
class Prompts:

  /**
   * @return Chess statistics
   */
  @Prompt(name = "chess-statistics", description = "Displays statistics for chess games")
  def prompt(@PromptArg(description = "Player Name") name: String): String =
    s"You generate chess statistics for $name ...."
//end::clazz[]
