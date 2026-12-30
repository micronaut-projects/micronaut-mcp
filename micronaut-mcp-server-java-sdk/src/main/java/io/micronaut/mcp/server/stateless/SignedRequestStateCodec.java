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

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.exceptions.ConfigurationException;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.reflect.ClassUtils;
import io.micronaut.core.util.StringUtils;
import io.micronaut.json.JsonMapper;
import io.micronaut.json.tree.JsonNode;
import io.micronaut.mcp.conf.server.ModernProtocolConfiguration;
import io.micronaut.security.authentication.Authentication;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import org.jspecify.annotations.Nullable;

import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Signs the state of a request that waits for input, with HMAC-SHA256, so that the client can neither change it nor use
 * it for another user, method or primitive, or after it expired. The state is not encrypted: the client can read it.
 *
 * <p>A bean of the application replaces it. The codec of the SDK is not used because its payload is a private record,
 * which needs reflection to be written as JSON. It is created with the context, so that a secret that is too short fails
 * the startup.</p>
 */
@Context
@Requires(property = ModernProtocolConfiguration.PROPERTY_ENABLED, notEquals = StringUtils.FALSE)
@Requires(missingBeans = RequestStateCodec.class)
@Internal
final class SignedRequestStateCodec implements RequestStateCodec {
    private static final boolean SECURITY_PRESENT = ClassUtils.isPresent("io.micronaut.security.authentication.Authentication", SignedRequestStateCodec.class.getClassLoader());
    // With the name, what tells users apart. Other attributes, such as the expiry, change with each token of a user
    private static final List<String> IDENTITY_ATTRIBUTES = List.of("iss", "sub", "azp", "client_id", "oauth2Provider");
    private static final String ALGORITHM = "HmacSHA256";
    private static final int MIN_KEY_LENGTH = 32;
    private static final String STATE = "s";
    private static final String EXPIRY = "e";
    private static final String BINDING = "b";

    private final JsonMapper jsonMapper;
    private final SecretKey key;
    private final long ttlMillis;

    SignedRequestStateCodec(JsonMapper jsonMapper, ModernProtocolConfiguration configuration) {
        this.jsonMapper = jsonMapper;
        this.key = key(configuration.getRequestStateSecret());
        this.ttlMillis = configuration.getRequestStateTtl().toMillis();
    }

    private static SecretKey key(@Nullable String secret) {
        if (secret == null) {
            try {
                KeyGenerator generator = KeyGenerator.getInstance(ALGORITHM);
                generator.init(MIN_KEY_LENGTH * Byte.SIZE);
                return generator.generateKey();
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_KEY_LENGTH) {
            throw new ConfigurationException(ModernProtocolConfiguration.PREFIX + ".request-state-secret must have at least " + MIN_KEY_LENGTH + " bytes");
        }
        return new SecretKeySpec(bytes, ALGORITHM);
    }

    @Override
    public String seal(McpRequestContext ctx, String state) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put(STATE, state);
        payload.put(EXPIRY, System.currentTimeMillis() + ttlMillis);
        payload.put(BINDING, binding(ctx));
        try {
            String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(jsonMapper.writeValueAsBytes(payload));
            return encoded + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(encoded));
        } catch (IOException e) {
            throw new IllegalStateException("The state of the request cannot be written as JSON", e);
        }
    }

    @Override
    public @Nullable String open(McpRequestContext ctx, String sealed) {
        int dot = sealed.lastIndexOf('.');
        if (dot < 0) {
            return null;
        }
        try {
            String encoded = sealed.substring(0, dot);
            if (!MessageDigest.isEqual(hmac(encoded), Base64.getUrlDecoder().decode(sealed.substring(dot + 1)))) {
                return null;
            }
            JsonNode payload = jsonMapper.readValue(Base64.getUrlDecoder().decode(encoded), JsonNode.class);
            Map<String, @Nullable Object> fields = JsonTrees.toMap(Objects.requireNonNull(payload));
            if (!(fields.get(EXPIRY) instanceof Number expiry) || expiry.longValue() < System.currentTimeMillis()
                || !binding(ctx).equals(fields.get(BINDING))) {
                return null;
            }
            return (String) fields.get(STATE);
        } catch (IOException | IllegalArgumentException _) {
            return null;
        }
    }

    /**
     * What a state is valid for. A digest, so that the state does not show the client how the server names its user.
     */
    private static String binding(McpRequestContext ctx) {
        Map<String, @Nullable Object> binding = new LinkedHashMap<>();
        Principal user = RequestTransportContext.user(ctx.transportContext());
        binding.put("user", user != null ? identity(user) : null);
        binding.put("method", ctx.method());
        binding.put("name", ctx.primitiveName());
        return JsonTrees.digest(binding);
    }

    // The name alone is only unique within an issuer
    private static Map<String, @Nullable Object> identity(Principal principal) {
        Map<String, @Nullable Object> identity = new LinkedHashMap<>();
        identity.put("name", principal.getName());
        if (SECURITY_PRESENT) {
            SecurityIdentity.add(principal, identity);
        }
        return identity;
    }

    private byte[] hmac(String text) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(text.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Only loaded when Micronaut Security is present.
     */
    private static final class SecurityIdentity {
        static void add(Principal principal, Map<String, @Nullable Object> identity) {
            if (principal instanceof Authentication authentication) {
                Map<String, Object> attributes = authentication.getAttributes();
                for (String attribute : IDENTITY_ATTRIBUTES) {
                    Object value = attributes.get(attribute);
                    if (value != null) {
                        identity.put("attribute." + attribute, value.toString());
                    }
                }
            }
        }
    }
}
