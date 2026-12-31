import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { HttpClientResponseException } from "java:io.micronaut.http.client.exceptions";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { String as JavaString } from "java:java.lang";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { JSONAssert } from "java:org.skyscreamer.jsonassert";
import { EXPECTED_RESOURCES_TEMPLATES_LIST, RESOURCES_READ_ROUND_2, RESOURCES_READ_ROUND_99, RESOURCES_TEMPLATES_LIST } from "../JsonRpcMessages";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "MyResourcesTemplatesTest" })
@MicronautTest
export class MyResourcesTemplatesTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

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
            Assertions.assertTrue(body.includes('"error"'), body);
            Assertions.assertTrue(body.includes("resource for round not found"), body);
            return;
        }
        Assertions.fail("the round does not exist");
    }
}
