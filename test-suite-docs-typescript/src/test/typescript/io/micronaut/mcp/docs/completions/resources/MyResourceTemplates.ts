import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { ResourceTemplate } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "MyResourceCompletionsTest" })
//tag::clazz[]
@Singleton
export class MyResourceTemplates {

    @ResourceTemplate({
        uriTemplate: "file:///home/user/documents/{fileName}",
        name: "userDocument",
        title: "User Document"
    })
    ref(fileName: string): string {
        switch (fileName) {
            case "report.pdf":
                return "Report PDF";
            case "data.csv":
                return "Data CSV";
            case "notes.txt":
                return "Notes TXT";
            default:
                return "";
        }
    }
}
//end::clazz[]
