import { Requires } from "java:io.micronaut.context.annotation";
import { Tool } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";

@Requires({ property: "spec.name", value: "HelloWorldToolTest" })
//tag::clazz[]
@Singleton
export class HelloWorldTool {

    @Tool({
        title: "Hello World",
        annotations: Tool.ToolAnnotations({
            readOnlyHint: true,
            title: "Hello World",
            destructiveHint: false,
            idempotentHint: true,
            openWorldHint: false,
            returnDirect: true
        })
    })
    helloWorld(): string {
        return "Hello, World!";
    }
}
//end::clazz[]
