import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Tool } from "java:io.micronaut.mcp.annotations";
import { MicronautMcpTransportContext } from "java:io.micronaut.mcp.server.context";
import { Singleton } from "java:jakarta.inject";
import { FenEvaluationRequest } from "./FenEvaluationRequest";
//end::imports[]

@Requires({ property: "spec.name", value: "JsonSchemaToolsTest" })
//tag::clazz[]
@Singleton
export class Tools {

    @Tool({ description: "Evaluate a chess position using a FEN string." })
    fenEvaluation(req: FenEvaluationRequest,
                  ctx: MicronautMcpTransportContext): string {
        if (req.fen === "r1bqk2r/ppp2ppp/2n5/1BbpP3/3Nn3/8/PPP2PPP/RNBQK2R w KQkq - 1 8") {
            return "+0.12";
        }
        return "+0.0";
    }
}
//end::clazz[]
