import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_PROMPT_COMPLETION, PROMPT_COMPLETION_REQUEST } from "../../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "MyPromptsCompletionsTest" })
@MicronautTest
export class MyPromptsCompletionsTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async promptCompletion(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", PROMPT_COMPLETION_REQUEST));
        JSONAssert.assertEquals(EXPECTED_PROMPT_COMPLETION, result!, true);
    }
}
