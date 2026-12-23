package io.micronaut.mcp.docs.tools.jsonschema.output

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.mcp.docs.JsonRpcMessages.{EXPECTED_TOOLS_CALL_WITH_OUTPUT_SCHEMA, EXPECTED_TOOLS_LIST_WITH_INPUT_AND_OUTPUT_SCHEMA, TOOLS_CALL, TOOLS_LIST}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "OutputJsonSchemaToolsTest")
@MicronautTest
class ToolsTest:

  @Test
  def toolsList(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST))
    JSONAssert.assertEquals(EXPECTED_TOOLS_LIST_WITH_INPUT_AND_OUTPUT_SCHEMA, result, true)

  @Test
  def toolsCall(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", TOOLS_CALL))
    JSONAssert.assertEquals(EXPECTED_TOOLS_CALL_WITH_OUTPUT_SCHEMA, result, true)
