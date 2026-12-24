import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { FetchRequest, FetchResponse, FetchTool } from "java:io.micronaut.mcp.server.tools.fetch";
import { McpTransportContext } from "java:io.modelcontextprotocol.common";
import { Singleton } from "java:jakarta.inject";
import { Optional } from "java:java.util";
//end::imports[]

@Requires({ property: "spec.name", value: "MicronautModulesFetchTest" })
//tag::clazz[]
@Singleton
export class MicronautModulesFetch implements FetchTool.Required {

    fetch(request: FetchRequest, transportContext: McpTransportContext | null): Optional<FetchResponse> {
        return Optional.of(FetchResponse.builder()
            .id("micronaut-security")
            .title("Micronaut Security")
            .url("https://micronaut-projects.github.io/micronaut-security/latest/guide")
            .text("Built-in security features. Authentication providers and strategies, Token Propagation.")
            .build());
    }
}
//end::clazz[]
