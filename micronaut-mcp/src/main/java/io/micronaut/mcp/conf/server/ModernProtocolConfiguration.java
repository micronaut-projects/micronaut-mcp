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
package io.micronaut.mcp.conf.server;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.time.Duration;

/**
 * Configuration of the stateless MCP protocol, version 2026-07-28, which the HTTP transport serves on the same endpoint
 * as the earlier versions.
 *
 * <p>Inject it to read the configuration, which is set with the {@value #PREFIX} properties.</p>
 *
 * @see <a href="https://modelcontextprotocol.io/specification/2026-07-28/basic/versioning">Versioning</a>
 * @since 2.3.0
 */
public interface ModernProtocolConfiguration {
    /**
     * Modern protocol configuration prefix.
     */
    String PREFIX = McpServerConfiguration.PREFIX + ".modern-protocol";

    /**
     * The property that turns the protocol on or off.
     */
    String PROPERTY_ENABLED = PREFIX + ".enabled";

    /**
     * Whether the protocol is served by default.
     */
    boolean DEFAULT_ENABLED = true;

    /**
     * How long the client has by default to answer a request for input.
     */
    Duration DEFAULT_REQUEST_STATE_TTL = Duration.ofMinutes(10);

    /**
     * The default interval of the keep-alive comments.
     */
    Duration DEFAULT_KEEP_ALIVE_INTERVAL = Duration.ofSeconds(30);

    /**
     * The secret that signs the state a client sends back with its answer to an elicitation or a sampling request. Every
     * instance of a server must share it, since any instance may receive the answer. Without one, an instance accepts
     * only the state it signed since it started.
     *
     * @return The secret, of at least 32 bytes, or {@code null} for a random one
     */
    @Nullable
    default String getRequestStateSecret() {
        return null;
    }

    /**
     * @return How long the client has to answer an elicitation or a sampling request
     */
    @NonNull
    default Duration getRequestStateTtl() {
        return DEFAULT_REQUEST_STATE_TTL;
    }

    /**
     * How long a client may cache the lists of tools, prompts and resources and the result of {@code server/discover},
     * for the same user. By default they are not cached.
     *
     * @return The time to live
     */
    @NonNull
    default Duration getCacheTtl() {
        return Duration.ZERO;
    }

    /**
     * @return How often a comment is sent on an open {@code subscriptions/listen} stream, so that no proxy closes it and a
     * client that went away is noticed
     */
    @NonNull
    default Duration getKeepAliveInterval() {
        return DEFAULT_KEEP_ALIVE_INTERVAL;
    }
}
