import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Context, EachBean, Factory } from "java:io.micronaut.context.annotation";
import { ConfigurationException } from "java:io.micronaut.context.exceptions";
import { McpStatelessServerFeatures } from "java:io.modelcontextprotocol.server";
import { McpError, McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
import { PgnFile } from "./PgnFile";
import { PgnLoader } from "./PgnLoader";
//end::imports[]

@Requires({ property: "spec.name", value: "ResourcesFactoryTest" })
//tag::clazz[]
@Context
@Factory
export class ResourcesFactory {

    static readonly PGN_MIME_TYPE = "application/x-chess-pgn";

    constructor(private readonly pgnLoader: PgnLoader) {
    }

    @EachBean(PgnFile)
    @Singleton
    createPgnSyncResourceSpecification(pgnFile: PgnFile): McpStatelessServerFeatures.SyncResourceSpecification {
        return new McpStatelessServerFeatures.SyncResourceSpecification(this.resource(pgnFile),
            (context, request) => ResourcesFactory.readResourceResult(request.uri(), this.pgnLoader.loadPath(`${pgnFile.path}`)));
    }

    static readResourceResult(uri: string, pgn: string | null): McpSchema.ReadResourceResult {
        if (pgn === null) {
            throw new McpError(new McpSchema.JSONRPCResponse.JSONRPCError(McpSchema.ErrorCodes.RESOURCE_NOT_FOUND, "resource for round not found", null));
        }
        return new McpSchema.ReadResourceResult([new McpSchema.TextResourceContents(uri, ResourcesFactory.PGN_MIME_TYPE, pgn)]);
    }

    private resource(pgnFile: PgnFile): McpSchema.Resource {
        const data = this.pgnLoader.read(`${pgnFile.path}`);
        if (data === null) {
            throw new ConfigurationException(`unable find resource for path ${pgnFile.path}`);
        }
        const uri = `pgn://round/${pgnFile.round}`;
        const name = `round${pgnFile.round}PgnFideWCC2024`;
        const title = `PGN of the Round ${pgnFile.round} game of the World Chess Championship`;
        const description = `${title} between Ding Liren and Gukesh Dommaraju`;
        return McpSchema.Resource.builder(uri, name)
            .title(title)
            .description(description)
            .mimeType(ResourcesFactory.PGN_MIME_TYPE)
            .size(data.length)
            .build();
    }
}
//end::clazz[]
