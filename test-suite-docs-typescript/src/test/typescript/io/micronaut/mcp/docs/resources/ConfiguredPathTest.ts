import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { RESOURCES_LIST, RESOURCES_READ_ROUND_99 } from "../JsonRpcMessages";

// The name of the file does not follow from the round
@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "pgn.last.path", value: "classpath:fidewwc2024/round_3.pgn" })
@Property({ name: "pgn.last.round", value: "99" })
@Property({ name: "spec.name", value: "ResourcesFactoryTest" })
@MicronautTest
export class ConfiguredPathTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async listAndReadDescribeTheConfiguredFile(): Promise<void> {
        const list = JSON.parse(`${await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_LIST))}`);
        const read = JSON.parse(`${await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_ROUND_99))}`);

        const text: string = read.result.contents[0].text;
        Assertions.assertTrue(text.includes('[Round "3"]'), text);
        Assertions.assertEquals(list.result.resources[0].size, new TextEncoder().encode(text).length);
    }
}
