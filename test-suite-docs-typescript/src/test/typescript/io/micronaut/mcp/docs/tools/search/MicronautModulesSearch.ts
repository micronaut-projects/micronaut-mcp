import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { SearchRequest, SearchResponse, SearchResult, SearchTool } from "java:io.micronaut.mcp.server.tools.search";
import { McpTransportContext } from "java:io.modelcontextprotocol.common";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "MicronautModulesSearchTest" })
//tag::clazz[]
@Singleton
export class MicronautModulesSearch implements SearchTool.Required {

    search(request: SearchRequest, transportContext: McpTransportContext | null): SearchResponse {
        return new SearchResponse([SearchResult.builder()
            .id("micronaut-security")
            .title("Micronaut Security")
            .url("https://micronaut-projects.github.io/micronaut-security/latest/guide")
            .build()]);
    }
}
//end::clazz[]
