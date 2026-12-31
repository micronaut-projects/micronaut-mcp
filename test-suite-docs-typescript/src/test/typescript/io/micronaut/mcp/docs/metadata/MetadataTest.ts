import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Test } from "java:org.junit.jupiter.api";
import { JSONAssert, JSONCompareMode } from "java:org.skyscreamer.jsonassert";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "MetadataTest" })
@MicronautTest
export class MetadataTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async iconsAndMetaOfATool(): Promise<void> {
        const request = JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/list", params: {} });
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", request));
        JSONAssert.assertEquals(`
            {"result": {"tools": [{"name": "forecast",
              "icons": [{"src": "https://example.com/sun-light.svg", "mimeType": "image/svg+xml", "sizes": ["any"], "theme": "light"}, {"src": "https://example.com/sun-dark.svg", "mimeType": "image/svg+xml", "sizes": ["any"], "theme": "dark"}],
              "_meta": {"com.example/category": "weather"}}]}}`, result!, JSONCompareMode.STRICT_ORDER);
    }

    @Test
    async annotationsOfAResource(): Promise<void> {
        const request = JSON.stringify({ jsonrpc: "2.0", id: 1, method: "resources/list", params: {} });
        const result = await this.httpClient.retrieve(HttpRequest.POST("/mcp", request));
        JSONAssert.assertEquals(`
            {"result": {"resources": [{"uri": "weather://stations", "size": 4,
              "annotations": {"audience": ["assistant"], "priority": 0.5}}]}}`, result!, JSONCompareMode.STRICT_ORDER);
    }
}
