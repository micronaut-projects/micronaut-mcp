import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Factory } from "java:io.micronaut.context.annotation";
import { McpStatelessServerFeatures } from "java:io.modelcontextprotocol.server";
import { McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "ToolsFactoryTest" })
//tag::clazz[]
@Factory
export class ToolsFactory {

    @Singleton
    fenEvaluationTool(): McpStatelessServerFeatures.SyncToolSpecification {
        return McpStatelessServerFeatures.SyncToolSpecification.builder()
            .tool(this.tool())
            .callHandler((context, request) => {
                const content = this.evaluation(`${request.arguments().get("fen")}`);
                return McpSchema.CallToolResult.builder().addTextContent(content).isError(false).build();
            })
            .build();
    }

    private tool(): McpSchema.Tool {
        return McpSchema.Tool.builder()
            .name("fenEvaluation")
            .description("Evaluate a chess position using a FEN string.")
            .inputSchema(this.inputSchema())
            .build();
    }

    private inputSchema(): McpSchema.JsonSchema {
        const fenSchema = McpSchema.JsonSchema.builder().type("string").build();
        return McpSchema.JsonSchema.builder()
            .type("object")
            .properties({ fen: fenSchema })
            .required(["fen"])
            .build();
    }

    private evaluation(fen: string): string {
        if (fen === "r1bqk2r/ppp2ppp/2n5/1BbpP3/3Nn3/8/PPP2PPP/RNBQK2R w KQkq - 1 8") {
            return "+0.12";
        }
        return "+0.0";
    }
}
//end::clazz[]
