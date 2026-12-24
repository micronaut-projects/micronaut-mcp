import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "CatalogToolsTest" })
@MicronautTest
export class CatalogToolsTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async progressAndLogMessagesAreStreamed(): Promise<void> {
        const request = HttpRequest.POST("/mcp", JSON.stringify({
            jsonrpc: "2.0", id: 1, method: "tools/call",
            params: { name: "importCatalog", arguments: { pages: 2 }, _meta: { progressToken: "import" } }
        })).header("Accept", "application/json, text/event-stream");

        const result = `${await this.httpClient.retrieve(request)}`;

        Assertions.assertTrue(result.includes("notifications/progress") && result.includes("Imported page 2"), result);
        Assertions.assertTrue(result.includes("notifications/message") && result.includes('"text":"done"'), result);
    }
}
