package io.micronaut.mcp.docs.completions.resources

//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.annotations.ResourceTemplate
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "MyResourceCompletionsTest")
//tag::clazz[]
@Singleton
class MyResourceTemplates:

  @ResourceTemplate(
    uriTemplate = "file:///home/user/documents/{fileName}",
    name = "userDocument",
    title = "User Document"
  )
  def ref(fileName: String): String =
    fileName match
      case "report.pdf" => "Report PDF"
      case "data.csv" => "Data CSV"
      case "notes.txt" => "Notes TXT"
      case _ => ""
//end::clazz[]
