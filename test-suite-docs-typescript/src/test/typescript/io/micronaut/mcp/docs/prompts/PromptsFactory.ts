import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Factory } from "java:io.micronaut.context.annotation";
import { McpStatelessServerFeatures } from "java:io.modelcontextprotocol.server";
import { McpSchema } from "java:io.modelcontextprotocol.spec";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "PromptsFactoryTest" })
//tag::clazz[]
@Factory
export class PromptsFactory {

    @Singleton
    prompt(): McpStatelessServerFeatures.SyncPromptSpecification {
        const prompt = new McpSchema.Prompt("chess-statistics", "Displays statistics for chess games",
            [new McpSchema.PromptArgument("name", "Player Name", true)]);

        return new McpStatelessServerFeatures.SyncPromptSpecification(prompt, (context, request) => {
            const playerName = request.arguments().get("name") ?? "";
            const assistantContent = new McpSchema.TextContent(`You generate chess statistics for ${playerName} ....`);
            const assistantMessage = new McpSchema.PromptMessage(McpSchema.Role.ASSISTANT, assistantContent);
            return new McpSchema.GetPromptResult("Chess statistics", [assistantMessage]);
        });
    }
}
//end::clazz[]
