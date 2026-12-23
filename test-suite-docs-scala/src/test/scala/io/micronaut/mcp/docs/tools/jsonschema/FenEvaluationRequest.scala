package io.micronaut.mcp.docs.tools.jsonschema

//tag::imports[]
import com.fasterxml.jackson.annotation.JsonPropertyDescription
import io.micronaut.jsonschema.JsonSchema
import io.micronaut.serde.annotation.Serdeable
//end::imports[]

//tag::clazz[]
@JsonSchema
@Serdeable
case class FenEvaluationRequest(
  @JsonPropertyDescription("A Chess position in Forsyth–Edwards Notation")
  fen: String
)
//end::clazz[]
