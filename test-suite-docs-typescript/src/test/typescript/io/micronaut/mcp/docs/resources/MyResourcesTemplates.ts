import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { ResourceTemplate } from "java:io.micronaut.mcp.annotations";
import { McpError, McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
import type { int } from "micronaut";
import { PgnLoader } from "./PgnLoader";
//end::imports[]

@Requires({ property: "spec.name", value: "MyResourcesTemplatesTest" })
//tag::clazz[]
@Singleton
export class MyResourcesTemplates {

    private static readonly PGN_MIME_TYPE = "application/x-chess-pgn";

    constructor(private readonly pgnLoader: PgnLoader) {
    }

    @ResourceTemplate({
        uriTemplate: "pgn://round/{round}",
        mimeType: MyResourcesTemplates.PGN_MIME_TYPE,
        name: "2024ChessChampionshipRoundPgn",
        title: "PGN of a round World Chess Championship 2024",
        description: "Given a round, it returns a PGN of the World Chess Championship 2024 between Ding Liren and Gukesh Dommaraju"
    })
    pgn(round: int): string {
        const pgn = this.pgnLoader.loadPgn(round);
        if (pgn === null) {
            throw new McpError(new McpSchema.JSONRPCResponse.JSONRPCError(McpSchema.ErrorCodes.RESOURCE_NOT_FOUND, "resource for round not found", null));
        }
        return pgn;
    }
}
//end::clazz[]
