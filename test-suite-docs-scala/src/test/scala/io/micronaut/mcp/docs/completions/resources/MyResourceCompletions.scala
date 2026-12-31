package io.micronaut.mcp.docs.completions.resources

//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.annotations.ResourceCompletion
import jakarta.inject.Singleton

import java.util.List as JList
import scala.jdk.CollectionConverters.*
//end::imports[]

@Requires(property = "spec.name", value = "MyResourceCompletionsTest")
//tag::clazz[]
@Singleton
class MyResourceCompletions:

  @ResourceCompletion(uri = "file:///home/user/documents/{fileName}")
  def resourcesCompletions(fileName: String): JList[String] =
    List("report.pdf", "data.csv", "notes.txt")
      .filter(_.startsWith(fileName))
      .asJava
//end::clazz[]
