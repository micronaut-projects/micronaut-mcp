import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_TOOLS_CALL_WITH_OUTPUT_SCHEMA, EXPECTED_TOOLS_LIST_WITH_INPUT_AND_OUTPUT_SCHEMA, TOOLS_CALL, TOOLS_LIST } from "../../../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "OutputJsonSchemaToolsTest" })
@MicronautTest
export class ToolsTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async toolsList(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST));
        JSONAssert.assertEquals(EXPECTED_TOOLS_LIST_WITH_INPUT_AND_OUTPUT_SCHEMA, result!, true);
    }

    @Test
    async toolsCall(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", TOOLS_CALL));
        JSONAssert.assertEquals(EXPECTED_TOOLS_CALL_WITH_OUTPUT_SCHEMA, result!, true);
    }
}
