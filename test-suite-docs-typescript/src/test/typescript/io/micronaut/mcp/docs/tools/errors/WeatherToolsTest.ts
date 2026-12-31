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

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "spec.name", value: "WeatherToolsTest" })
@MicronautTest
export class WeatherToolsTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Test
    async anExpectedFailureIsAnErrorResult(): Promise<void> {
        JSONAssert.assertEquals(`
            {"result":{"content":[{"type":"text","text":"Unknown city Paris, use Madrid or London"}],"isError":true}}`,
            await this.call("temperature", "Paris"), false);
    }

    @Test
    async anExceptionIsAToolExecutionError(): Promise<void> {
        JSONAssert.assertEquals(`
            {"result":{"content":[{"type":"text","text":"Tool forecast failed"}],"isError":true}}`,
            await this.call("forecast", "Madrid"), false);
    }

    @Test
    async anMcpErrorIsAProtocolError(): Promise<void> {
        try {
            await this.call("alerts", "Madrid");
        } catch (e) {
            if (!(e instanceof HttpClientResponseException)) {
                throw e;
            }
            JSONAssert.assertEquals(`
                {"error":{"code":-32603,"message":"Weather alerts are disabled on this server"}}`,
                e.getResponse().getBody(JavaString).orElse(""), false);
            return;
        }
        Assertions.fail("the tool should have failed");
    }

    private async call(tool: string, city: string): Promise<string> {
        const message = JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: tool, arguments: { city } } });
        return `${await this.httpClient.retrieve(HttpRequest.POST("/mcp", message))}`;
    }
}
