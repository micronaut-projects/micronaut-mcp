import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { SearchTool } from "java:io.micronaut.mcp.server.tools.search";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_SEARCH_TOOL_CALL, SEARCH_TOOL_CALL, TOOLS_LIST } from "../../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "MicronautModulesSearchTest" })
@MicronautTest
export class MicronautModulesSearchTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Inject
    private tool!: SearchTool;

    @Test
    async searchTool(): Promise<void> {
        Assertions.assertEquals("search", this.tool.getName());
        Assertions.assertEquals("Search", this.tool.getTitle());

        const json = `${await this.httpClient.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST))}`;
        Assertions.assertTrue(json.includes('"name":"search"'), json);

        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", SEARCH_TOOL_CALL));
        JSONAssert.assertEquals(EXPECTED_SEARCH_TOOL_CALL, result!, true);
    }
}
