package io.micronaut.mcp.docs.metadata

import io.micronaut.context.annotation.Requires
//tag::imports[]
import io.micronaut.mcp.annotations.{Icon, Meta, Tool}
import jakarta.inject.Singleton
//end::imports[]

@Requires(property = "spec.name", value = "MetadataTest")
//tag::clazz[]
@Singleton
class WeatherTools:

  @Tool
  @Icon(src = "https://example.com/sun-light.svg", mimeType = "image/svg+xml", sizes = Array("any"), theme = "light")
  @Icon(src = "https://example.com/sun-dark.svg", mimeType = "image/svg+xml", sizes = Array("any"), theme = "dark")
  @Meta(key = "com.example/category", value = "weather")
  def forecast(city: String): String = "sunny"
//end::clazz[]
