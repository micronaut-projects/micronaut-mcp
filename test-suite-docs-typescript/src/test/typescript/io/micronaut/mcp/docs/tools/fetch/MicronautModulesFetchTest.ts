import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { FetchTool } from "java:io.micronaut.mcp.server.tools.fetch";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_FETCH_TOOL_CALL, FETCH_TOOL_CALL, TOOLS_LIST } from "../../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "MicronautModulesFetchTest" })
@MicronautTest
export class MicronautModulesFetchTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Inject
    private tool!: FetchTool;

    @Test
    async fetchTool(): Promise<void> {
        Assertions.assertEquals("fetch", this.tool.getName());
        Assertions.assertEquals("Fetch", this.tool.getTitle());

        const json = `${await this.httpClient.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST))}`;
        Assertions.assertTrue(json.includes('"name":"fetch"'), json);

        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", FETCH_TOOL_CALL));
        JSONAssert.assertEquals(EXPECTED_FETCH_TOOL_CALL, result!, true);
    }
}
