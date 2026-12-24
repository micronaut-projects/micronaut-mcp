import { Requires } from "java:io.micronaut.context.annotation";
import { Prompt, PromptArg } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";

@Requires({ property: "spec.name", value: "MyPromptsCompletionsTest" })
@Singleton
export class MyPrompts {

    @Prompt({
        name: "code_review",
        title: "Request Code Review",
        description: "Asks the LLM to analyze code quality and suggest improvements"
    })
    codeReview(@PromptArg({ description: "The code to review" }) code: string,
               @PromptArg({ description: "The programming language" }) language: string): string {
        return `Please review this ${language} code: ${code}`;
    }
}
