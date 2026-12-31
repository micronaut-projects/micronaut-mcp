package io.micronaut.mcp.docs.prompts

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

import java.util.List as JList
//end::imports[]

@Requires(property = "spec.name", value = "PromptsFactoryTest")
//tag::clazz[]
@Factory
class PromptsFactory:

  @Singleton
  def prompt(): McpStatelessServerFeatures.SyncPromptSpecification =
    McpStatelessServerFeatures.SyncPromptSpecification(
      McpSchema.Prompt("chess-statistics", "Displays statistics for chess games",
        JList.of(McpSchema.PromptArgument("name", "Player Name", true))),
      (ctx, req) =>
        val playerName = Option(req.arguments().get("name")).fold("")(_.toString)
        val assistantContent = McpSchema.TextContent(s"You generate chess statistics for $playerName ....")
        val assistantMessage = McpSchema.PromptMessage(McpSchema.Role.ASSISTANT, assistantContent)
        McpSchema.GetPromptResult("Chess statistics", JList.of(assistantMessage), null)
    )
//end::clazz[]
