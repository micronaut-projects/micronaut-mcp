import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { HttpClientResponseException } from "java:io.micronaut.http.client.exceptions";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { McpSchema } from "java:io.modelcontextprotocol.spec";
import { Inject } from "java:jakarta.inject";
import { String as JavaString } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { JSONAssert, JSONCompareMode } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_RESOURCES_LIST_PGN, EXPECTED_RESOURCES_TEMPLATES_LIST, RESOURCES_LIST, RESOURCES_READ_ROUND_2, RESOURCES_READ_ROUND_99, RESOURCES_TEMPLATES_LIST } from "../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "pgn.rounda.path", value: "classpath:fidewwc2024/round_1.pgn" })
@Property({ name: "pgn.rounda.round", value: "1" })
@Property({ name: "pgn.roundb.path", value: "classpath:fidewwc2024/round_2.pgn" })
@Property({ name: "pgn.roundb.round", value: "2" })
@Property({ name: "pgn.roundc.path", value: "classpath:fidewwc2024/round_3.pgn" })
@Property({ name: "pgn.roundc.round", value: "3" })
@Property({ name: "spec.name", value: "ResourcesFactoryTest" })
@MicronautTest
export class ResourcesFactoryTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async resourcesList(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_LIST));
        JSONAssert.assertEquals(EXPECTED_RESOURCES_LIST_PGN, result!, JSONCompareMode.NON_EXTENSIBLE);
    }

    @Test
    async resourcesTemplatesList(): Promise<void> {
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_TEMPLATES_LIST));
        JSONAssert.assertEquals(EXPECTED_RESOURCES_TEMPLATES_LIST, result!, true);
    }

    @Test
    async resourcesRead(): Promise<void> {
        const result = `${await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_ROUND_2))}`;
        Assertions.assertTrue(result.includes('"uri":"pgn://round/2"'), result);
        Assertions.assertTrue(result.includes('"mimeType":"application/x-chess-pgn"'), result);
        Assertions.assertTrue(result.includes('[Round \\"2\\"]'), result);
    }

    @Test
    async resourcesReadNotFound(): Promise<void> {
        try {
            await this.httpClient.retrieve(HttpRequest.POST("/mcp", RESOURCES_READ_ROUND_99));
        } catch (e) {
            if (!(e instanceof HttpClientResponseException)) {
                throw e;
            }
            const body = e.getResponse().getBody(JavaString).orElse("");
            const { error } = JSON.parse(body);
            Assertions.assertEquals(McpSchema.ErrorCodes.RESOURCE_NOT_FOUND, error.code);
            Assertions.assertEquals("resource for round not found", error.message);
            return;
        }
        Assertions.fail("the round does not exist");
    }
}
