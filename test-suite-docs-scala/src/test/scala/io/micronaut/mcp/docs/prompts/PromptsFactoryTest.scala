package io.micronaut.mcp.docs.prompts

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.mcp.docs.JsonRpcMessages.{EXPECTED_PROMPTS_GET_FACTORY, EXPECTED_PROMPTS_LIST, PROMPTS_GET, PROMPTS_LIST}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "PromptsFactoryTest")
@MicronautTest
class PromptsFactoryTest:

  @Test
  def promptsList(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", PROMPTS_LIST))
    JSONAssert.assertEquals(EXPECTED_PROMPTS_LIST, result, true)

  @Test
  def promptsGet(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", PROMPTS_GET))
    JSONAssert.assertEquals(EXPECTED_PROMPTS_GET_FACTORY, result, true)
