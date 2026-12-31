package io.micronaut.mcp.docs.resources

import io.micronaut.context.annotation.Property
import io.micronaut.http.HttpRequest
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The name of the configured file does not contain the round. */
@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "pgn.last.path", value = "classpath:fidewwc2024/round_3.pgn")
@Property(name = "pgn.last.round", value = "14")
@Property(name = "spec.name", value = "ResourcesFactoryTest")
@MicronautTest
class ConfiguredPgnTest:

  @Test
  def readsTheConfiguredFile(@Client("/") httpClient: HttpClient): Unit =
    val request = """{"jsonrpc": "2.0", "id": 1, "method": "resources/read", "params": {"uri": "pgn://round/14"}}"""
    val result = httpClient.toBlocking().retrieve(HttpRequest.POST("/mcp", request))
    assertTrue(result.contains("[Round \\\"3\\\"]"), result)
