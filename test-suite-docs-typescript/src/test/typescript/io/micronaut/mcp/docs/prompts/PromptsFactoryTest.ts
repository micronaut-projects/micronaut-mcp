import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_PROMPTS_GET_FACTORY, EXPECTED_PROMPTS_LIST, PROMPTS_GET, PROMPTS_LIST } from "../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "PromptsFactoryTest" })
@MicronautTest
export class PromptsFactoryTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async promptsList(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", PROMPTS_LIST));
        JSONAssert.assertEquals(EXPECTED_PROMPTS_LIST, result!, true);
    }

    @Test
    async promptsGet(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", PROMPTS_GET));
        JSONAssert.assertEquals(EXPECTED_PROMPTS_GET_FACTORY, result!, true);
    }
}
