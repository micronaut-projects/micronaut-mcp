import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Tool, ToolArg } from "java:io.micronaut.mcp.annotations";
import { McpError, McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "WeatherToolsTest" })
//tag::clazz[]
@Singleton
export class WeatherTools {

    private static readonly TEMPERATURES = new Map([["Madrid", 21], ["London", 14]]);

    @Tool({ description: "Returns the temperature of a city in degrees Celsius" })
    temperature(@ToolArg({ description: "Madrid or London" }) city: string): McpSchema.CallToolResult {
        const temperature = WeatherTools.TEMPERATURES.get(city);
        if (temperature === undefined) {
            return McpSchema.CallToolResult.builder()
                .addTextContent(`Unknown city ${city}, use Madrid or London`)
                .isError(true)
                .build();
        }
        return McpSchema.CallToolResult.builder()
            .addTextContent(`${temperature}`)
            .build();
    }

    @Tool({ description: "Returns the forecast of a city" })
    forecast(@ToolArg city: string): string {
        throw new Error("The forecast service is not available");
    }

    @Tool({ description: "Returns the weather alerts of a city" })
    alerts(@ToolArg city: string): string {
        throw McpError.builder(McpSchema.ErrorCodes.INTERNAL_ERROR)
            .message("Weather alerts are disabled on this server")
            .build();
    }
}
//end::clazz[]
