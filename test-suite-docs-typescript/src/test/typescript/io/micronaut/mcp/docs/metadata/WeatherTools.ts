import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { Icon, Meta, Tool } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "MetadataTest" })
//tag::clazz[]
@Singleton
export class WeatherTools {

    @Tool
    @Icon({ src: "https://example.com/sun-light.svg", mimeType: "image/svg+xml", sizes: ["any"], theme: "light" })
    @Icon({ src: "https://example.com/sun-dark.svg", mimeType: "image/svg+xml", sizes: ["any"], theme: "dark" })
    @Meta({ key: "com.example/category", value: "weather" })
    forecast(city: string): string {
        return "sunny";
    }
}
//end::clazz[]
