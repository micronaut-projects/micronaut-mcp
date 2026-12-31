import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { ResourceCompletion } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "MyResourceCompletionsTest" })
//tag::clazz[]
@Singleton
export class MyResourceCompletions {

    @ResourceCompletion({ uri: "file:///home/user/documents/{fileName}" })
    resourcesCompletions(fileName: string): string[] {
        return ["report.pdf", "data.csv", "notes.txt"]
            .filter(name => name.startsWith(fileName));
    }
}
//end::clazz[]
