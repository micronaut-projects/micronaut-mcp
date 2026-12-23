package io.micronaut.mcp.docs.tools.errors

/*
//tag::fakepackage[]
package example.micronaut

//end::fakepackage[]
 */
//tag::imports[]
import io.micronaut.context.annotation.Requires
import io.micronaut.mcp.annotations.{Tool, ToolArg}
import io.modelcontextprotocol.spec.{McpError, McpSchema}
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "WeatherToolsTest")
//tag::clazz[]
@Singleton
class WeatherTools:

  private val temperatures = Map("Madrid" -> 21, "London" -> 14)

  @Tool(description = "Returns the temperature of a city in degrees Celsius")
  def temperature(@ToolArg(description = "Madrid or London") city: String): McpSchema.CallToolResult =
    temperatures.get(city) match
      case Some(temperature) =>
        McpSchema.CallToolResult.builder()
          .addTextContent(temperature.toString)
          .build()
      case None =>
        McpSchema.CallToolResult.builder()
          .addTextContent(s"Unknown city $city, use Madrid or London")
          .isError(true)
          .build()

  @Tool(description = "Returns the forecast of a city")
  def forecast(@ToolArg city: String): String =
    throw IllegalStateException("The forecast service is not available")

  @Tool(description = "Returns the weather alerts of a city")
  def alerts(@ToolArg city: String): String =
    throw McpError.builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
      .message("Weather alerts are disabled on this server")
      .build()
//end::clazz[]
