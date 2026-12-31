import { Property } from "java:io.micronaut.context.annotation";
import { HttpRequest } from "java:io.micronaut.http";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { TaskExecutors } from "java:io.micronaut.scheduling";
import { ExecuteOn } from "java:io.micronaut.scheduling.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Plugins } from "./Plugins";

@Property({ name: "micronaut.mcp.server.transport", value: "HTTP" })
@Property({ name: "micronaut.mcp.server.tools.list-changed", value: "true" })
@Property({ name: "spec.name", value: "PluginsTest" })
@MicronautTest
@ExecuteOn(TaskExecutors.BLOCKING)
export class PluginsTest {

    @Inject
    @Client("/")
    private httpClient!: HttpClient;

    @Inject
    private plugins!: Plugins;

    @Test
    async toolsAreInstalledAndUninstalledAtRuntime(): Promise<void> {
        this.plugins.install("greeter");

        Assertions.assertTrue((await this.call("tools/list", {})).includes('"name":"greeter"'));
        Assertions.assertTrue((await this.call("tools/call", { name: "greeter", arguments: {} })).includes('"text":"installed"'));

        this.plugins.uninstall("greeter");

        Assertions.assertFalse((await this.call("tools/list", {})).includes('"name":"greeter"'));
    }

    private async call(method: string, params: object): Promise<string> {
        const message = JSON.stringify({ jsonrpc: "2.0", id: 1, method, params });
        return `${await this.httpClient.retrieve(HttpRequest.POST("/mcp", message))}`;
    }
}
