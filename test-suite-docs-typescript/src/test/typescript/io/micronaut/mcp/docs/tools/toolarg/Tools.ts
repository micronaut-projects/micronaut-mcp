import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Tool, ToolArg } from "java:io.micronaut.mcp.annotations";
import { McpTransportContext } from "java:io.modelcontextprotocol.common";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "ToolArgToolsTest" })
//tag::clazz[]
@Singleton
export class Tools {

    @Tool({ name: "fenEvaluation", description: "Evaluate a chess position using a FEN string." })
    forsythEdwardsNotationEvaluation(@ToolArg({ name: "fen" }) forsythEdwardsNotation: string,
                                     ctx: McpTransportContext): string {
        if (forsythEdwardsNotation === "r1bqk2r/ppp2ppp/2n5/1BbpP3/3Nn3/8/PPP2PPP/RNBQK2R w KQkq - 1 8") {
            return "+0.12";
        }
        return "+0.0";
    }
}
//end::clazz[]
