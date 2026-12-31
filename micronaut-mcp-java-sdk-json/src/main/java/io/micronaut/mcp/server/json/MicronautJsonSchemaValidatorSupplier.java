/*
 * Copyright 2017-2025 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.mcp.server.json;

import io.micronaut.core.annotation.Internal;
import io.micronaut.json.JsonMapper;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator;
import io.modelcontextprotocol.json.schema.JsonSchemaValidatorSupplier;

/**
 * A Micronaut implementation of {@link JsonSchemaValidatorSupplier}, which the MCP Java SDK loads as a service when a
 * client or a server is built without a validator. It needs no bean context.
 *
 * @since 2.3.0
 */
@Internal
public final class MicronautJsonSchemaValidatorSupplier implements JsonSchemaValidatorSupplier {
    @Override
    public JsonSchemaValidator get() {
        JsonMapper jsonMapper = JsonMapper.createDefault();
        return new MicronautJsonSchemaValidator(jsonMapper, new EngineJsonSchemaValidator(jsonMapper));
    }
}
