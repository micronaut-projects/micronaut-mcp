import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_RESOURCES_LIST_HELLO, EXPECTED_RESOURCES_READ_HELLO, RESOURCES_LIST, RESOURCES_READ_HELLO } from "../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "ResourcesTest" })
@MicronautTest
export class ResourcesTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async resourcesList(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_LIST));
        JSONAssert.assertEquals(EXPECTED_RESOURCES_LIST_HELLO, result!, true);
    }

    @Test
    async resourcesRead(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_HELLO));
        JSONAssert.assertEquals(EXPECTED_RESOURCES_READ_HELLO, result!, true);
    }
}
