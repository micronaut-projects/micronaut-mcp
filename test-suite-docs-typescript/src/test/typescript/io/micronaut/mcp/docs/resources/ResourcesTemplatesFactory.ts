import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Factory } from "java:io.micronaut.context.annotation";
import { McpStatelessServerFeatures } from "java:io.modelcontextprotocol.server";
import { McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
import type { int } from "micronaut";
import { PgnLoader } from "./PgnLoader";
import { ResourcesFactory } from "./ResourcesFactory";
//end::imports[]

@Requires({ property: "spec.name", value: "ResourcesFactoryTest" })
//tag::clazz[]
@Factory
export class ResourcesTemplatesFactory {

    constructor(private readonly pgnLoader: PgnLoader) {
    }

    @Singleton
    pgnResourceTemplateSpecification(): McpStatelessServerFeatures.SyncResourceTemplateSpecification {
        return new McpStatelessServerFeatures.SyncResourceTemplateSpecification(this.createPgnResourceTemplate(),
            (context, request) => ResourcesFactory.readResourceResult(request.uri(), this.pgnLoader.loadPgn(this.round(request.uri()))));
    }

    private round(uri: string): int {
        return Number(uri.substring(uri.lastIndexOf("/") + 1));
    }

    private createPgnResourceTemplate(): McpSchema.ResourceTemplate {
        const uriTemplate = "pgn://round/{round}";
        const name = "2024ChessChampionshipRoundPgn";
        const title = "PGN of a round World Chess Championship 2024";
        const description = "Given a round, it returns a PGN of the World Chess Championship 2024 between Ding Liren and Gukesh Dommaraju";
        return McpSchema.ResourceTemplate.builder(uriTemplate, name)
            .title(title)
            .description(description)
            .mimeType(ResourcesFactory.PGN_MIME_TYPE)
            .build();
    }
}
//end::clazz[]
