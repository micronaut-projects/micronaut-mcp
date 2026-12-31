package io.micronaut.mcp.docs.resources

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.mcp.docs.JsonRpcMessages.*
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertTrue
import org.skyscreamer.jsonassert.{JSONAssert, JSONCompareMode}

@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "pgn.rounda.path", value = "classpath:fidewwc2024/round_1.pgn")
@Property(name = "pgn.rounda.round", value = "1")
@Property(name = "pgn.roundb.path", value = "classpath:fidewwc2024/round_2.pgn")
@Property(name = "pgn.roundb.round", value = "2")
@Property(name = "pgn.roundc.path", value = "classpath:fidewwc2024/round_3.pgn")
@Property(name = "pgn.roundc.round", value = "3")
@Property(name = "spec.name", value = "ResourcesFactoryTest")
@MicronautTest
class ResourcesFactoryTest:

  @Test
  def resourcesList(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", RESOURCES_LIST))
    JSONAssert.assertEquals(EXPECTED_RESOURCES_LIST_PGN, result, JSONCompareMode.NON_EXTENSIBLE)

  @Test
  def resourcesTemplatesList(@Client("/") httpClient: HttpClient): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", RESOURCES_TEMPLATES_LIST))
    JSONAssert.assertEquals(EXPECTED_RESOURCES_TEMPLATES_LIST, result, true)

  @Test
  def resourcesRead(@Client("/") httpClient: HttpClient, pgnLoader: PgnLoader): Unit =
    val client = httpClient.toBlocking()
    val result = client.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_ROUND_2))
    assertTrue(result.contains("\"uri\":\"pgn://round/2\""), result)
    assertTrue(result.contains("\"mimeType\":\"application/x-chess-pgn\""), result)
    assertTrue(result.contains("[Round \\\"2\\\"]"), result)
    assertTrue(pgnLoader.loadPgn(2).get.startsWith("[Event \"FIDE World Championship Match 2024\"]"))
