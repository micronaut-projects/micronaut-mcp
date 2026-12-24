package io.micronaut.mcp.docs.tools.jsonschema.output

//tag::imports[]
import io.micronaut.jsonschema.JsonSchema
import io.micronaut.serde.annotation.Serdeable
import jakarta.validation.constraints.NotBlank
import org.jspecify.annotations.NonNull
//end::imports[]

//tag::clazz[]
@Serdeable
@JsonSchema
case class FenEvaluationResponse(
  @NonNull @NotBlank fen: String,
  @NonNull @NotBlank evaluation: String
)
//end::clazz[]
