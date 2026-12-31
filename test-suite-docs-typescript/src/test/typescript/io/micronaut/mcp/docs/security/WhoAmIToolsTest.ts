import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "WhoAmIToolsTest" })
@MicronautTest
export class WhoAmIToolsTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async withoutAnAuthenticatedUser(): Promise<void> {
        const request = JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: "whoami", arguments: {} } });
        const result = `${await this.httpClient.retrieve(HttpRequest.POST("/mcp", request))}`;
        Assertions.assertTrue(result.includes('"text":"anonymous"'), result);
    }
}
