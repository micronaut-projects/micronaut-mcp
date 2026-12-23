package io.micronaut.mcp.docs.completions.prompts

//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.annotations.PromptCompletion
import jakarta.inject.Singleton

import java.util.List as JList
//end::imports[]

@Requires(property = "spec.name", value = "MyPromptsCompletionsTest")
//tag::clazz[]
@Singleton
class MyPromptsCompletions:

  @PromptCompletion(name = "code_review")
  def languages(language: String): JList[String] =
    if language != null && language.startsWith("py") then
      JList.of("python", "pytorch", "pyside")
    else
      JList.of()
//end::clazz[]
