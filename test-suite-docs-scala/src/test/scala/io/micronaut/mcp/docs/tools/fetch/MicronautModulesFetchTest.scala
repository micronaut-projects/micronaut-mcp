package io.micronaut.mcp.docs.tools.fetch

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.mcp.docs.JsonRpcMessages.{EXPECTED_FETCH_TOOL_CALL, FETCH_TOOL_CALL, TOOLS_LIST}
import io.micronaut.mcp.server.tools.fetch.FetchTool
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.{assertEquals, assertTrue}
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "MicronautModulesFetchTest")
@MicronautTest
class MicronautModulesFetchTest:

  @Test
  def fetchTool(@Client("/") httpClient: HttpClient, tool: FetchTool): Unit =
    assertEquals("fetch", tool.getName())
    assertEquals("Fetch", tool.getTitle())
    val client = httpClient.toBlocking()
    val json = client.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST))
    assertTrue(json.contains("\"name\":\"fetch\""), json)
    val result = client.retrieve(HttpRequest.POST("/mcp", FETCH_TOOL_CALL))
    JSONAssert.assertEquals(EXPECTED_FETCH_TOOL_CALL, result, true)
