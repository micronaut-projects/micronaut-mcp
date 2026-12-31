import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { Tool } from "java:io.micronaut.mcp.annotations";
import { MicronautMcpTransportContext } from "java:io.micronaut.mcp.server.context";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "WhoAmIToolsTest" })
//tag::clazz[]
@Singleton
export class WhoAmITools {

    @Tool({ description: "Says who the authenticated user is" })
    whoami(context: MicronautMcpTransportContext): string {
        return context.principal()?.getName() ?? "anonymous";
    }
}
//end::clazz[]
