import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { PromptCompletion } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "MyPromptsCompletionsTest" })
//tag::clazz[]
@Singleton
export class MyPromptsCompletions {

    @PromptCompletion({ name: "code_review" })
    languages(language: string | null): string[] {
        if (language?.startsWith("py")) {
            return ["python", "pytorch", "pyside"];
        }
        return [];
    }
}
//end::clazz[]
