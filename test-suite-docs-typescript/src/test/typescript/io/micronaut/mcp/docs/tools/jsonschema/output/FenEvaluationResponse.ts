//tag::imports[]
import { JsonSchema } from "java:io.micronaut.jsonschema";
import { Serdeable } from "java:io.micronaut.serde.annotation";
import { NotBlank } from "java:jakarta.validation.constraints";
import { NonNull } from "java:org.jspecify.annotations";
//end::imports[]

//tag::clazz[]
@Serdeable
@JsonSchema
export class FenEvaluationResponse {

    constructor(@NonNull @NotBlank readonly fen: string,
                @NonNull @NotBlank readonly evaluation: string) {
    }
}
//end::clazz[]
