import { Requires } from "java:io.micronaut.context.annotation";
//tag::fakepackage[]
//end::fakepackage[]
//tag::imports[]
import { Resource } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "ResourcesTest" })
//tag::clazz[]
@Singleton
export class Resources {

    @Resource({
        uri: "example://hello",
        name: "hello",
        title: "Hello",
        description: "Hello text",
        mimeType: "text/plain"
    })
    hello(): string {
        return "Hello World";
    }
}
//end::clazz[]
