import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { Tool } from "java:io.micronaut.mcp.annotations";
import { McpRequestContext } from "java:io.micronaut.mcp.server.context";
import { McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
import type { int } from "micronaut";
//end::imports[]

@Requires({ property: "spec.name", value: "CatalogToolsTest" })
//tag::clazz[]
@Singleton
export class CatalogTools {

    @Tool({ description: "Imports the pages of the catalog" })
    async importCatalog(pages: int, context: McpRequestContext): Promise<string> {
        for (let page = 1; page <= pages; page++) {
            await this.importPage(page);
            context.progress(page, pages, `Imported page ${page}`); // <1>
        }
        context.log(McpSchema.LoggingLevel.INFO, "catalog", `Imported ${pages} pages`); // <2>
        return "done";
    }
//end::clazz[]

    private async importPage(page: number): Promise<void> {
        // stands for a call that takes a while
        await new Promise(resolve => setTimeout(resolve, page));
    }
//tag::clazz[]
}
//end::clazz[]
