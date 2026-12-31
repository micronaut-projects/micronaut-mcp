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
import io.micronaut.json.tree.JsonNode;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Conversions of parsed JSON.
 */
@Internal
final class JsonTrees {

    private JsonTrees() {
    }

    /**
     * @param node Parsed JSON
     * @return The same JSON as maps, lists and scalar values, with every number as it was parsed
     */
    static @Nullable Object toObject(JsonNode node) {
        if (node.isObject()) {
            return toMap(node);
        }
        if (node.isArray()) {
            List<@Nullable Object> list = new ArrayList<>(node.size());
            node.values().forEach(value -> list.add(toObject(value)));
            return list;
        }
        return node.isNull() ? null : node.getValue();
    }

    /**
     * @param node A JSON object
     * @return Its members, as {@link #toObject} converts them
     */
    static Map<String, @Nullable Object> toMap(JsonNode node) {
        Map<String, @Nullable Object> map = LinkedHashMap.newLinkedHashMap(node.size());
        node.entries().forEach(entry -> map.put(entry.getKey(), toObject(entry.getValue())));
        return map;
    }

    /**
     * @param value JSON as maps, lists and scalar values
     * @return A digest that does not depend on the order of the members of an object
     */
    static String digest(@Nullable Object value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            update(digest, value);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void update(MessageDigest digest, @Nullable Object value) {
        switch (value) {
            case Map<?, ?> map -> {
                TreeMap<String, @Nullable Object> sorted = new TreeMap<>();
                map.forEach((key, member) -> sorted.put(String.valueOf(key), member));
                token(digest, 'o', String.valueOf(sorted.size()));
                sorted.forEach((key, member) -> {
                    token(digest, 'k', key);
                    update(digest, member);
                });
            }
            case List<?> list -> {
                token(digest, 'a', String.valueOf(list.size()));
                list.forEach(element -> update(digest, element));
            }
            case String text -> token(digest, 's', text);
            case null, default -> token(digest, 'v', String.valueOf(value));
        }
    }

    // Each token has its type and its length, so that different JSON never gives the same bytes
    private static void token(MessageDigest digest, char type, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        digest.update((type + ":" + bytes.length + ":").getBytes(StandardCharsets.US_ASCII));
        digest.update(bytes);
    }
}
