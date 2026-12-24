//tag::imports[]
import { JsonSchema } from "java:io.micronaut.jsonschema";
import { Serdeable } from "java:io.micronaut.serde.annotation";
//end::imports[]

//tag::clazz[]
@JsonSchema
@Serdeable
export class FenEvaluationRequest {

    /**
     * @param fen A Chess position in Forsyth–Edwards Notation
     */
    constructor(readonly fen: string) {
    }
}
//end::clazz[]
