/*
 * Copyright 2017-2026 original authors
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

import io.micronaut.context.BeanProvider;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.exceptions.ConfigurationException;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.order.Ordered;
import io.micronaut.core.util.StringUtils;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.RequestFilter;
import io.micronaut.http.annotation.ServerFilter;
import io.micronaut.http.filter.ServerFilterPhase;
import io.micronaut.mcp.conf.server.TransportSecurityConfiguration;
import io.micronaut.web.router.RouteAttributes;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpStatelessServerTransport;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Validates the {@code Origin} and {@code MCP-Protocol-Version} headers of requests routed to the MCP endpoint. As a filter it
 * runs on the thread that received the request, before the body is read and before a blocking server hands the
 * request to the blocking executor. It runs just before the security filter: after the CORS filter, so that a browser
 * can read the rejection and the preflight is answered by CORS alone, and after the metrics and tracing filters, so
 * that they record rejected requests, but before authentication, so that a request from a foreign origin is answered
 * with 403 rather than 401. It is created with the context, so that an allowed origin that could never match fails the
 * startup.
 *
 * @see <a href="https://modelcontextprotocol.io/specification/2025-11-25/basic/transports#security-warning">Streamable HTTP security</a>
 * @see <a href="https://modelcontextprotocol.io/specification/2025-11-25/basic/transports#protocol-version-header">Protocol version header</a>
 */
// Every path, and the route decides: a second reading of the endpoint property as a filter pattern can disagree with
// the controller's, for example for /mcp/ or mcp, and leave the endpoint unprotected
@ServerFilter(ServerFilter.MATCH_ALL_PATTERN)
@Context
@Requires(property = TransportSecurityConfiguration.PROPERTY_ENABLED, notEquals = StringUtils.FALSE)
@Internal
final class McpTransportSecurityFilter implements Ordered {
    private static final Logger LOG = LoggerFactory.getLogger(McpTransportSecurityFilter.class);
    private static final String WILDCARD = "*";
    private static final String ALLOWED_ORIGINS = TransportSecurityConfiguration.PREFIX + ".allowed-origins";
    private static final String SCHEME_SEPARATOR = "://";
    private static final int MAX_PORT = 65_535;
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");
    private static final Set<String> LOOPBACK_SCHEMES = Set.of("http", "https");

    private final boolean anyOrigin;
    private final boolean allowLoopbackOrigins;
    private final Set<String> allowedOrigins;
    private final List<String> protocolVersions;
    private final boolean modernProtocol;

    McpTransportSecurityFilter(TransportSecurityConfiguration configuration,
                               McpStatelessServerTransport transport,
                               BeanProvider<ModernProtocolHandler> modernProtocolHandler) {
        this.allowLoopbackOrigins = configuration.isAllowLoopbackOrigins();
        this.allowedOrigins = configuration.getAllowedOrigins().stream()
            .map(McpTransportSecurityFilter::allowedOrigin)
            .collect(Collectors.toUnmodifiableSet());
        this.anyOrigin = allowedOrigins.contains(WILDCARD);
        // The versions the SDK transport supports: an SDK upgrade that drops a version starts rejecting clients that
        // send it, which TransportSecurityTest pins
        List<String> versions = transport.protocolVersions();
        this.modernProtocol = modernProtocolHandler.isPresent();
        this.protocolVersions = modernProtocol ? ModernProtocolHandler.supportedVersions(versions) : versions;
    }

    @Override
    public int getOrder() {
        return ServerFilterPhase.SECURITY.before();
    }

    /**
     * @param request The request
     * @return The response rejecting the request, or {@code null} when it is valid
     */
    // The rejection body is a JSON-RPC error map, so the response body type is a wildcard
    @SuppressWarnings("java:S1452")
    @RequestFilter
    @Nullable HttpResponse<?> filter(HttpRequest<?> request) {
        if (!isMcpRoute(request)) {
            return null;
        }
        HttpHeaders headers = request.getHeaders();
        HttpResponse<?> rejection = checkOrigin(request, headers);
        return rejection != null ? rejection : checkProtocolVersion(request, headers);
    }

    // The rejection body is a JSON-RPC error map, so the response body type is a wildcard
    @SuppressWarnings("java:S1452")
    private @Nullable HttpResponse<?> checkOrigin(HttpRequest<?> request, HttpHeaders headers) {
        List<String> origins = headers.getAll(HttpHeaders.ORIGIN);
        if (origins.size() > 1) {
            // A browser sends one Origin; with several, another value could pass for the one that is checked
            LOG.debug("Rejected request to {}: {} Origin headers", request.getPath(), origins.size());
            return error(HttpStatus.FORBIDDEN, "Multiple Origin headers");
        }
        String origin = origins.isEmpty() ? null : origins.get(0);
        if (origin != null && !isAllowed(origin)) {
            if (LOG.isDebugEnabled()) {
                LOG.debug("Rejected request to {}: Origin '{}' is not listed in {}{}", request.getPath(), sanitize(origin),
                    ALLOWED_ORIGINS, allowLoopbackOrigins ? " and is not a loopback origin" : "");
            }
            return error(HttpStatus.FORBIDDEN, "Origin not allowed: " + sanitize(origin));
        }
        return null;
    }

    // The rejection body is a JSON-RPC error map, so the response body type is a wildcard
    @SuppressWarnings("java:S1452")
    private @Nullable HttpResponse<?> checkProtocolVersion(HttpRequest<?> request, HttpHeaders headers) {
        List<String> versions = headers.getAll(io.modelcontextprotocol.spec.HttpHeaders.PROTOCOL_VERSION);
        if (versions.size() > 1) {
            LOG.debug("Rejected request to {}: {} MCP-Protocol-Version headers", request.getPath(), versions.size());
            return error(HttpStatus.BAD_REQUEST, "Multiple MCP-Protocol-Version headers");
        }
        String protocolVersion = versions.isEmpty() ? null : versions.get(0);
        if (protocolVersion != null && !protocolVersions.contains(protocolVersion)) {
            if (LOG.isDebugEnabled()) {
                LOG.debug("Rejected request to {}: MCP-Protocol-Version '{}' is not supported (supported: {})",
                    request.getPath(), sanitize(protocolVersion), protocolVersions);
            }
            if (modernProtocol) {
                // The controller rejects it: the client learns the supported versions from an error with the id of its request
                request.setAttribute(ModernProtocolHandler.UNSUPPORTED_VERSION_ATTRIBUTE, protocolVersion);
                return null;
            }
            return error(HttpStatus.BAD_REQUEST, "Unsupported protocol version: " + sanitize(protocolVersion) + ", supported versions: " + protocolVersions);
        }
        return null;
    }

    /**
     * Whether the request is routed to the MCP endpoint. A request that no route of the endpoint accepts, such as a
     * {@code GET}, reaches no MCP code, so it is left to the router.
     */
    private static boolean isMcpRoute(HttpRequest<?> request) {
        return RouteAttributes.getRouteMatch(request)
            .map(match -> McpController.class.isAssignableFrom(match.getRouteInfo().getDeclaringType()))
            .orElse(false);
    }

    private boolean isAllowed(String origin) {
        if (anyOrigin || allowedOrigins.contains(normalize(origin))) {
            return true;
        }
        if (!allowLoopbackOrigins) {
            return false;
        }
        // An attacker controlled name resolving to a loopback address still sends its own name as the origin. Only web
        // pages are exempted: the content of web view shells, such as capacitor://localhost, must be listed
        int separator = origin.indexOf(SCHEME_SEPARATOR);
        return separator > 0
            && LOOPBACK_SCHEMES.contains(origin.substring(0, separator).trim().toLowerCase(Locale.ROOT))
            && LOOPBACK_HOSTS.contains(host(origin));
    }

    /**
     * The host of an origin ({@code scheme://host[:port]}), read without parsing it as a URI, in lower case, or an empty
     * string when the origin has no host.
     */
    private static String host(String origin) {
        int start = origin.indexOf(SCHEME_SEPARATOR);
        if (start < 0) {
            return "";
        }
        start += SCHEME_SEPARATOR.length();
        int end;
        if (origin.startsWith("[", start)) {
            // An IPv6 literal, kept with its brackets
            end = origin.indexOf(']', start);
            if (end < 0) {
                return "";
            }
            end++;
        } else {
            end = start;
            while (end < origin.length() && origin.charAt(end) != ':' && origin.charAt(end) != '/') {
                end++;
            }
        }
        if (!isPortSuffix(origin, end) || origin.lastIndexOf('@', end) >= start) {
            // A path, or user information, which an origin never has
            return "";
        }
        return origin.substring(start, end).toLowerCase(Locale.ROOT);
    }

    /**
     * Whether the origin ends at the given index, or continues with nothing but a port ({@code :digits}) and an
     * optional trailing slash. An explicit port must be between 1 and 65535.
     */
    private static boolean isPortSuffix(String origin, int index) {
        int end = origin.endsWith("/") ? origin.length() - 1 : origin.length();
        if (index >= end) {
            return index == end;
        }
        if (origin.charAt(index) != ':' || index + 1 == end) {
            return false;
        }
        int port = 0;
        for (int i = index + 1; i < end; i++) {
            char c = origin.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
            port = port * 10 + c - '0';
            if (port > MAX_PORT) {
                return false;
            }
        }
        return port > 0;
    }

    /**
     * A configured origin, normalized.
     *
     * @throws ConfigurationException if it is neither {@code *} nor an origin, so that it could never match
     */
    private static String allowedOrigin(String entry) {
        String origin = entry.trim().toLowerCase(Locale.ROOT);
        if (origin.equals(WILDCARD) || isOrigin(origin)) {
            return normalize(origin);
        }
        String prefix = "Invalid " + ALLOWED_ORIGINS + " entry '" + entry + "': ";
        if (origin.equals("null")) {
            throw new ConfigurationException(prefix + "clients that send Origin: null, such as file:// pages and sandboxed "
                + "iframes, can only be allowed with *");
        }
        if (origin.indexOf('*') >= 0) {
            throw new ConfigurationException(prefix + "wildcards are not supported in an origin; list each origin, for "
                + "example https://app.example.com, or use * to allow every origin");
        }
        String example = example(origin);
        throw new ConfigurationException(prefix + "expected * or an origin, scheme://host[:port], without a path"
            + (example != null ? ", for example '" + example + "'" : ""));
    }

    private static boolean isOrigin(String origin) {
        if (!isHost(host(origin))) {
            return false;
        }
        try {
            // The host scan enforces the origin shape. URI additionally validates the scheme and IPv6 literals.
            URI uri = URI.create(origin);
            return uri.isAbsolute() && uri.getRawAuthority() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Whether the host, as {@link #host(String)} returns it, is a host name, an IPv4 address or a bracketed IPv6 address,
     * in the ASCII form browsers send.
     */
    private static boolean isHost(String host) {
        boolean ipv6 = host.startsWith("[");
        if (host.length() < (ipv6 ? 3 : 1)) {
            return false;
        }
        for (int i = ipv6 ? 1 : 0; i < host.length() - (ipv6 ? 1 : 0); i++) {
            if (!isHostChar(host.charAt(i), ipv6)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isHostChar(char c, boolean ipv6) {
        if ((c >= '0' && c <= '9') || c == '.') {
            return true;
        }
        return ipv6
            ? (c >= 'a' && c <= 'f') || c == ':'
            : (c >= 'a' && c <= 'z') || c == '-' || c == '_';
    }

    /**
     * The origin that an invalid entry most likely meant: with {@code https://} added when it has no scheme, and
     * without its path.
     */
    private static @Nullable String example(String entry) {
        String candidate = entry.contains(SCHEME_SEPARATOR) ? entry : "https://" + entry;
        int path = candidate.indexOf('/', candidate.indexOf(SCHEME_SEPARATOR) + SCHEME_SEPARATOR.length());
        if (path >= 0) {
            candidate = candidate.substring(0, path);
        }
        return isOrigin(candidate) ? candidate : null;
    }

    /**
     * A request header value without control characters (C0, DEL and C1) and line separators, so that it cannot forge
     * log lines, here or where a client logs the error message.
     */
    private static String sanitize(String value) {
        StringBuilder sanitized = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            sanitized.append(Character.isISOControl(c) || c == '\u2028' || c == '\u2029' ? '?' : c);
        }
        return sanitized.toString();
    }

    /**
     * An origin in lower case, without a trailing slash and without the default port of {@code http} and {@code https},
     * which browsers leave out.
     */
    private static String normalize(String origin) {
        String normalized = origin.trim().toLowerCase(Locale.ROOT);
        if (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (normalized.startsWith("http://") && normalized.endsWith(":80")) {
            return normalized.substring(0, normalized.length() - ":80".length());
        }
        if (normalized.startsWith("https://") && normalized.endsWith(":443")) {
            return normalized.substring(0, normalized.length() - ":443".length());
        }
        return normalized;
    }

    private static HttpResponse<?> error(HttpStatus status, String message) {
        // Not a response to a request the server read, so the id is null, which the SDK response type does not allow
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", McpSchema.JSONRPC_VERSION);
        body.put("id", null);
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", McpSchema.ErrorCodes.INVALID_REQUEST);
        error.put("message", message);
        body.put("error", Collections.unmodifiableMap(error));
        return HttpResponse.status(status).body(Collections.unmodifiableMap(body));
    }
}
