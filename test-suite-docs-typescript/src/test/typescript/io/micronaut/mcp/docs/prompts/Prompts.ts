import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Prompt, PromptArg } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "PromptsTest" })
//tag::clazz[]
@Singleton
export class Prompts {

    /**
     * @returns Chess statistics
     */
    @Prompt({ name: "chess-statistics", description: "Displays statistics for chess games" })
    prompt(@PromptArg({ description: "Player Name" }) name: string): string {
        return `You generate chess statistics for ${name} ....`;
    }
}
//end::clazz[]
