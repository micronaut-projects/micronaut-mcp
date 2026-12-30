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
package io.micronaut.mcp.server.stateless;

import io.micronaut.core.annotation.Internal;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.modern.McpSchema;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Map;

/**
 * The JSON mapper of the SDK server for protocol version 2026-07-28. It converts the two types on the path of every tool
 * call, which already hold their JSON members, without a round trip through JSON, and leaves the rest to the mapper of
 * the application. It also adds and reads what the types of the SDK cannot express or be read from.
 *
 * @param delegate The mapper of the application
 * @param logging Whether the server sends the log messages a request asks for
 */
@Internal
record ModernJsonMapper(McpJsonMapper delegate, boolean logging) implements McpJsonMapper {

    @Override
    @SuppressWarnings("unchecked")
    public <T> T convertValue(Object fromValue, Class<T> type) {
        if (type == McpSchema.CallToolRequest.class && fromValue instanceof Map<?, ?> params) {
            return (T) callToolRequest(params);
        }
        if (type == McpSchema.CompleteRequest.class && fromValue instanceof Map<?, ?> params
            && params.get("ref") instanceof Map<?, ?> ref && McpSchema.ResourceReference.TYPE.equals(ref.get("type"))) {
            return (T) completeResourceRequest(params, ref);
        }
        return delegate.convertValue(fromValue, type);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T convertValue(Object fromValue, TypeRef<T> type) {
        if (fromValue instanceof ModernResults.MapResult result) {
            // The SDK only converts a result to a Map
            return (T) result.fields();
        }
        if (logging && fromValue instanceof McpSchema.DiscoverResult result) {
            return delegate.convertValue(withLogging(result), type);
        }
        return delegate.convertValue(fromValue, type);
    }

    // The builder of the SDK has no way to advertise the capability
    private static McpSchema.DiscoverResult withLogging(McpSchema.DiscoverResult result) {
        McpSchema.ServerCapabilities capabilities = result.capabilities();
        return new McpSchema.DiscoverResult(result.supportedVersions(),
            new McpSchema.ServerCapabilities(capabilities.experimental(), new McpSchema.ServerCapabilities.Logging(), capabilities.completions(),
                capabilities.prompts(), capabilities.resources(), capabilities.tools(), capabilities.extensions()),
            result.instructions(), result.ttlMs(), result.cacheScope(), result.resultType(), result.meta());
    }

    private static McpSchema.CallToolRequest callToolRequest(Map<?, ?> params) {
        if (!(params.get("name") instanceof String name)) {
            throw new IllegalArgumentException("The name of the tool must be a string");
        }
        return new McpSchema.CallToolRequest(name, object(params, "arguments"), null, null, object(params, "_meta"));
    }

    // The introspection of ResourceReference calls its JSON creator, which is not public, as a constructor, and fails
    private McpSchema.CompleteRequest completeResourceRequest(Map<?, ?> params, Map<?, ?> ref) {
        if (!(ref.get("uri") instanceof String uri)) {
            throw new IllegalArgumentException("The uri of the reference must be a string");
        }
        Map<String, Object> context = object(params, "context");
        return new McpSchema.CompleteRequest(new McpSchema.ResourceReference(uri),
            delegate.convertValue(params.get("argument"), McpSchema.CompleteRequest.CompleteArgument.class),
            object(params, "_meta"),
            context != null ? delegate.convertValue(context, McpSchema.CompleteRequest.CompleteContext.class) : null);
    }

    @SuppressWarnings("unchecked")
    private static @Nullable Map<String, Object> object(Map<?, ?> params, String key) {
        Object value = params.get(key);
        if (value != null && !(value instanceof Map)) {
            throw new IllegalArgumentException(key + " must be an object");
        }
        return (Map<String, Object>) value;
    }

    @Override
    public <T> T readValue(String content, Class<T> type) throws IOException {
        return delegate.readValue(content, type);
    }

    @Override
    public <T> T readValue(byte[] content, Class<T> type) throws IOException {
        return delegate.readValue(content, type);
    }

    @Override
    public <T> T readValue(String content, TypeRef<T> type) throws IOException {
        return delegate.readValue(content, type);
    }

    @Override
    public <T> T readValue(byte[] content, TypeRef<T> type) throws IOException {
        return delegate.readValue(content, type);
    }

    @Override
    public String writeValueAsString(Object value) throws IOException {
        return delegate.writeValueAsString(value);
    }

    @Override
    public byte[] writeValueAsBytes(Object value) throws IOException {
        return delegate.writeValueAsBytes(value);
    }
}
