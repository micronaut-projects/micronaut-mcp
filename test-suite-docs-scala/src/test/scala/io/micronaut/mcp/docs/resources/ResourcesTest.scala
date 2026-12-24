package io.micronaut.mcp.docs.resources

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.mcp.docs.JsonRpcMessages.{EXPECTED_RESOURCES_LIST_HELLO, EXPECTED_RESOURCES_READ_HELLO, RESOURCES_LIST, RESOURCES_READ_HELLO}
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "ResourcesTest")
@MicronautTest
class ResourcesTest:

  @Test
  def resourcesList(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", RESOURCES_LIST))
    JSONAssert.assertEquals(EXPECTED_RESOURCES_LIST_HELLO, result, true)

  @Test
  def resourcesRead(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_HELLO))
    JSONAssert.assertEquals(EXPECTED_RESOURCES_READ_HELLO, result, true)
