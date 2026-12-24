import { EachProperty, Parameter, Requires } from "java:io.micronaut.context.annotation";
import type { int } from "micronaut";

@Requires({ property: "spec.name", value: "ResourcesFactoryTest" })
@EachProperty("pgn")
export class PgnFile {

    path: string | null = null;
    round: int | null = null;

    constructor(@Parameter readonly name: string) {
    }
}
