package io.micronaut.mcp.docs.tools.search

//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.server.tools.search.{SearchRequest, SearchResponse, SearchResult, SearchTool}
import io.modelcontextprotocol.common.McpTransportContext
import jakarta.inject.Singleton

import java.util.List as JList
//end::imports[]

@Requires(property = "spec.name", value = "MicronautModulesSearchTest")
//tag::clazz[]
@Singleton
class MicronautModulesSearch extends SearchTool:

  override def search(request: SearchRequest, transportContext: McpTransportContext): SearchResponse =
    SearchResponse(JList.of(SearchResult.builder()
      .id("micronaut-security")
      .title("Micronaut Security")
      .url("https://micronaut-projects.github.io/micronaut-security/latest/guide")
      .build()))
//end::clazz[]
