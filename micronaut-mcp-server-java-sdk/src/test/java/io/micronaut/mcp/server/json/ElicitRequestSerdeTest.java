package io.micronaut.mcp.server.json;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElicitRequestSerdeTest {
    private final McpJsonMapper mapper = McpJsonDefaults.getMapper();

    @Test
    void theRequestsOfBothModesKeepTheirMembers() throws IOException {
        McpSchema.ElicitFormRequest form = McpSchema.ElicitFormRequest.builder("Name?", Map.of("type", "object")).build();
        McpSchema.ElicitUrlRequest url = new McpSchema.ElicitUrlRequest("Sign in", "https://example.com", "e1", null);
        for (McpSchema.ElicitRequest request : List.of(form, url)) {
            String json = mapper.writeValueAsString(new McpSchema.JSONRPCRequest("2.0", "elicitation/create", 1, request));
            assertTrue(json.contains("\"message\":\"" + request.message() + "\"") && json.contains("\"mode\":\"" + request.mode() + "\""), json);
            assertEquals(request, mapper.readValue(mapper.writeValueAsString(request), McpSchema.ElicitRequest.class));
        }
    }
}
