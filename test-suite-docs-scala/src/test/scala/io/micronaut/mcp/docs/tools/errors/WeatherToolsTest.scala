package io.micronaut.mcp.docs.tools.errors

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertThrows
import org.skyscreamer.jsonassert.JSONAssert

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "WeatherToolsTest")
@MicronautTest
class WeatherToolsTest:

  @Inject
  @Client("/")
  var httpClient: HttpClient = null

  @Test
  def anExpectedFailureIsAnErrorResult(): Unit =
    JSONAssert.assertEquals("""{"result":{"content":[{"type":"text","text":"Unknown city Paris, use Madrid or London"}],"isError":true}}""",
      call("temperature", "Paris"), false)

  @Test
  def anExceptionIsAToolExecutionError(): Unit =
    JSONAssert.assertEquals("""{"result":{"content":[{"type":"text","text":"Tool forecast failed"}],"isError":true}}""",
      call("forecast", "Madrid"), false)

  @Test
  def anMcpErrorIsAProtocolError(): Unit =
    val client = httpClient.toBlocking()
    val e = assertThrows(classOf[HttpClientResponseException], () => client.retrieve(request("alerts", "Madrid")))
    JSONAssert.assertEquals("""{"error":{"code":-32603,"message":"Weather alerts are disabled on this server"}}""",
      e.getResponse().getBody(classOf[String]).orElseThrow(), false)

  private def call(tool: String, city: String): String =
    httpClient.toBlocking().retrieve(request(tool, city))

  private def request(tool: String, city: String): HttpRequest[String] =
    HttpRequest.POST("/mcp", s"""{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$tool","arguments":{"city":"$city"}}}""")
