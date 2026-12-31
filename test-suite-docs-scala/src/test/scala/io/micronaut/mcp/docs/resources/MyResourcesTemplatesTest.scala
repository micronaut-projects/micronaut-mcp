package io.micronaut.mcp.docs.resources

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.mcp.docs.JsonRpcMessages.{EXPECTED_RESOURCES_TEMPLATES_LIST, RESOURCES_READ_ROUND_2, RESOURCES_READ_ROUND_99, RESOURCES_TEMPLATES_LIST}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.{assertThrows, assertTrue}
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "MyResourcesTemplatesTest")
@MicronautTest
class MyResourcesTemplatesTest:

  @Test
  def resourcesTemplatesList(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", RESOURCES_TEMPLATES_LIST))
    JSONAssert.assertEquals(EXPECTED_RESOURCES_TEMPLATES_LIST, result, true)

  @Test
  def resourcesRead(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_ROUND_2))
    assertTrue(result.contains("\"uri\":\"pgn://round/2\""), result)
    assertTrue(result.contains("\"mimeType\":\"application/x-chess-pgn\""), result)
    assertTrue(result.contains("[Round \\\"2\\\"]"), result)

  @Test
  def resourcesReadNotFound(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val ex = assertThrows(classOf[HttpClientResponseException],
      () => client.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_ROUND_99)))
    val body = ex.getResponse().getBody(classOf[String]).orElse("")
    assertTrue(body.contains("\"error\""), body)
    assertTrue(body.contains("resource for round not found"), body)
