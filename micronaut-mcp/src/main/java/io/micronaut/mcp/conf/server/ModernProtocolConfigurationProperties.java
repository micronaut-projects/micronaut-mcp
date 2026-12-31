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

import io.micronaut.context.annotation.ConfigurationProperties;
import io.micronaut.core.annotation.Internal;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.time.Duration;

/**
 * {@link ConfigurationProperties} implementation of {@link ModernProtocolConfiguration}.
 */
@ConfigurationProperties(ModernProtocolConfiguration.PREFIX)
@Internal
final class ModernProtocolConfigurationProperties implements ModernProtocolConfiguration {

    private boolean enabled = DEFAULT_ENABLED;
    @Nullable
    private String requestStateSecret;
    private Duration requestStateTtl = DEFAULT_REQUEST_STATE_TTL;
    private Duration cacheTtl = Duration.ZERO;
    private Duration keepAliveInterval = DEFAULT_KEEP_ALIVE_INTERVAL;

    /**
     * @return Whether the HTTP endpoint serves protocol version 2026-07-28 besides the earlier versions
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Whether the HTTP endpoint serves protocol version 2026-07-28 besides the earlier versions. Default value `true`.
     *
     * @param enabled Whether the version is served
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public @Nullable String getRequestStateSecret() {
        return requestStateSecret;
    }

    /**
     * The secret, of at least 32 bytes, that signs the state a client sends back with its answer to an elicitation or a sampling request. Every instance of a server must share it. By default each instance generates a random one when it starts.
     *
     * @param requestStateSecret The secret
     */
    public void setRequestStateSecret(@Nullable String requestStateSecret) {
        this.requestStateSecret = requestStateSecret;
    }

    @Override
    public @NonNull Duration getRequestStateTtl() {
        return requestStateTtl;
    }

    /**
     * How long the client has to answer an elicitation or a sampling request. Default value 10 minutes.
     *
     * @param requestStateTtl The time to live
     */
    public void setRequestStateTtl(@NonNull Duration requestStateTtl) {
        this.requestStateTtl = requestStateTtl;
    }

    @Override
    public @NonNull Duration getCacheTtl() {
        return cacheTtl;
    }

    /**
     * How long a client may cache the lists of tools, prompts and resources and the result of server/discover, for the same user. Default value `0`, no caching.
     *
     * @param cacheTtl The time to live
     */
    public void setCacheTtl(@NonNull Duration cacheTtl) {
        this.cacheTtl = cacheTtl;
    }

    @Override
    public @NonNull Duration getKeepAliveInterval() {
        return keepAliveInterval;
    }

    /**
     * How often a comment is sent on an open subscriptions/listen stream. Default value 30 seconds.
     *
     * @param keepAliveInterval The interval
     */
    public void setKeepAliveInterval(@NonNull Duration keepAliveInterval) {
        this.keepAliveInterval = keepAliveInterval;
    }
}
