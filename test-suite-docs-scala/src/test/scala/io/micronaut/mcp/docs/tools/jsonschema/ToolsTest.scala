package io.micronaut.mcp.docs.tools.jsonschema

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.mcp.docs.JsonRpcMessages.{EXPECTED_TOOLS_CALL, EXPECTED_TOOLS_LIST_WITH_INPUT_SCHEMA, TOOLS_CALL, TOOLS_LIST}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "JsonSchemaToolsTest")
@MicronautTest
class ToolsTest:

  @Test
  def toolsList(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST))
    JSONAssert.assertEquals(EXPECTED_TOOLS_LIST_WITH_INPUT_SCHEMA, result, true)

  @Test
  def toolsCall(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", TOOLS_CALL))
    JSONAssert.assertEquals(EXPECTED_TOOLS_CALL, result, true)
