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
import io.micronaut.serde.annotation.SerdeImport;
import io.modelcontextprotocol.modern.McpSchema;

/**
 * Serde imports for the classes of the MCP Java SDK that implement the stateless protocol, 2026-07-28 and later, and that
 * the SDK converts with the {@link io.modelcontextprotocol.json.McpJsonMapper} of the server.
 *
 * @since 2.3.0
 */
@SerdeImport(McpSchema.ClientCapabilities.class)
@SerdeImport(McpSchema.ClientCapabilities.Roots.class)
@SerdeImport(McpSchema.ClientCapabilities.Sampling.class)
@SerdeImport(McpSchema.ClientCapabilities.Elicitation.class)
@SerdeImport(McpSchema.ClientCapabilities.Elicitation.Form.class)
@SerdeImport(McpSchema.ClientCapabilities.Elicitation.Url.class)
@SerdeImport(McpSchema.ServerCapabilities.class)
@SerdeImport(McpSchema.ServerCapabilities.Logging.class)
@SerdeImport(McpSchema.ServerCapabilities.Completions.class)
@SerdeImport(McpSchema.ServerCapabilities.Prompts.class)
@SerdeImport(McpSchema.ServerCapabilities.Resources.class)
@SerdeImport(McpSchema.ServerCapabilities.Tools.class)
@SerdeImport(McpSchema.Implementation.class)
@SerdeImport(McpSchema.Icon.class)
@SerdeImport(McpSchema.CacheScope.class)
@SerdeImport(McpSchema.DiscoverResult.class)
@SerdeImport(McpSchema.CompleteReference.class)
@SerdeImport(McpSchema.PromptReference.class)
@SerdeImport(McpSchema.ResourceReference.class)
@SerdeImport(McpSchema.CompleteRequest.class)
@SerdeImport(McpSchema.CompleteRequest.CompleteArgument.class)
@SerdeImport(McpSchema.CompleteRequest.CompleteContext.class)
@SerdeImport(McpSchema.CompleteResult.class)
@SerdeImport(McpSchema.CompleteResult.Completion.class)
@SerdeImport(McpSchema.SubscriptionFilter.class)
@SerdeImport(McpSchema.SubscriptionsListenRequest.class)
@SerdeImport(McpSchema.SubscriptionsAcknowledgedParams.class)
@SerdeImport(McpSchema.SubscriptionsListenResult.class)
@SerdeImport(McpSchema.UnsupportedProtocolVersionData.class)
@SerdeImport(McpSchema.MissingRequiredClientCapabilityData.class)
@Internal
final class ModernMcpSchemaSerdeImports {
    private ModernMcpSchemaSerdeImports() {
    }
}
