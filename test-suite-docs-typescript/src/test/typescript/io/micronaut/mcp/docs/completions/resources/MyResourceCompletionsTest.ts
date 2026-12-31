import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_RESOURCES_READ_REPORT, EXPECTED_RESOURCE_COMPLETION, RESOURCES_READ_REPORT, RESOURCE_COMPLETION_REQUEST } from "../../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "MyResourceCompletionsTest" })
@MicronautTest
export class MyResourceCompletionsTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async resourceCompletion(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCE_COMPLETION_REQUEST));
        JSONAssert.assertEquals(EXPECTED_RESOURCE_COMPLETION, result!, true);
    }

    @Test
    async resourceTemplateRead(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_REPORT));
        JSONAssert.assertEquals(EXPECTED_RESOURCES_READ_REPORT, result!, true);
    }
}
