package io.micronaut.mcp.docs.tools.search

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.mcp.docs.JsonRpcMessages.{EXPECTED_SEARCH_TOOL_CALL, SEARCH_TOOL_CALL, TOOLS_LIST}
import io.micronaut.mcp.server.tools.search.SearchTool
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.{assertEquals, assertTrue}
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "MicronautModulesSearchTest")
@MicronautTest
class MicronautModulesSearchTest:

  @Test
  def searchTool(@Client("/") httpClient: HttpClient, tool: SearchTool): Unit =
    assertEquals("search", tool.getName())
    assertEquals("Search", tool.getTitle())
    val client = httpClient.toBlocking()
    val json = client.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST))
    assertTrue(json.contains("\"name\":\"search\""), json)
    val result = client.retrieve(HttpRequest.POST("/mcp", SEARCH_TOOL_CALL))
    JSONAssert.assertEquals(EXPECTED_SEARCH_TOOL_CALL, result, true)
