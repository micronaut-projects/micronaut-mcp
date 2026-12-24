import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_HELLO_WORLD_TOOL_ANNOTATIONS, TOOLS_LIST } from "../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "HelloWorldToolTest" })
@MicronautTest
export class HelloWorldToolTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async toolAnnotations(): Promise<void> {
        const json = `${await this.httpClient.retrieve(HttpRequest.POST("/mcp", TOOLS_LIST))}`;
        const tools = JSON.parse(json).result.tools;
        Assertions.assertEquals(1, tools.length, json);
        JSONAssert.assertEquals(EXPECTED_HELLO_WORLD_TOOL_ANNOTATIONS, JSON.stringify(tools[0].annotations), true);
    }
}
