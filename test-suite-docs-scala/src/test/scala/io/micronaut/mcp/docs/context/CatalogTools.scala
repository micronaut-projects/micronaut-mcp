package io.micronaut.mcp.docs.context

import io.micronaut.context.annotation.Requires
//tag::imports[]
import io.micronaut.mcp.annotations.Tool
import io.micronaut.mcp.server.context.McpRequestContext
import io.modelcontextprotocol.spec.McpSchema
import jakarta.inject.Singleton
//end::imports[]

import scala.collection.mutable.ListBuffer

@Requires(property = "spec.name", value = "CatalogToolsTest")
//tag::clazz[]
@Singleton
class CatalogTools:

  @Tool(description = "Imports the pages of the catalog")
  def importCatalog(pages: Int, context: McpRequestContext): String =
    for page <- 1 to pages do
      importPage(page)
      context.progress(page, pages, s"Imported page $page") // <1>
    context.log(McpSchema.LoggingLevel.INFO, "catalog", s"Imported $pages pages") // <2>
    "done"
//end::clazz[]

  private val importedPages = ListBuffer.empty[Int]

  private def importPage(page: Int): Unit =
    importedPages += page
