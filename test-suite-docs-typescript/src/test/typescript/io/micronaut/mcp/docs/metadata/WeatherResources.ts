import { Requires } from "java:io.micronaut.context.annotation";
//tag::imports[]
import { Audience, Resource } from "java:io.micronaut.mcp.annotations";
import { Singleton } from "java:jakarta.inject";
//end::imports[]

@Requires({ property: "spec.name", value: "MetadataTest" })
//tag::clazz[]
@Singleton
export class WeatherResources {

    @Resource({ uri: "weather://stations", size: 4, audience: [Audience.ASSISTANT], priority: 0.5 })
    stations(): string {
        return "KSEA";
    }
}
//end::clazz[]
