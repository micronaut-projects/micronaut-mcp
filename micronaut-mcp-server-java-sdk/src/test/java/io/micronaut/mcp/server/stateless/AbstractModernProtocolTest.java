package io.micronaut.mcp.server.stateless;

import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.type.Argument;
import io.micronaut.core.util.StringUtils;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.MutableHttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.json.JsonMapper;
import io.micronaut.mcp.annotations.Prompt;
import io.micronaut.mcp.annotations.PromptCompletion;
import io.micronaut.mcp.annotations.Resource;
import io.micronaut.mcp.annotations.ResourceTemplate;
import io.micronaut.mcp.annotations.Tool;
import io.micronaut.mcp.server.context.McpRequestContext;
import io.micronaut.runtime.server.EmbeddedServer;
import io.modelcontextprotocol.modern.McpSchema.CompleteResult;
import io.modelcontextprotocol.modern.server.McpAsyncResponse;
import io.modelcontextprotocol.modern.server.McpFeature;
import io.modelcontextprotocol.modern.server.feature.McpChangeFeed;
import io.modelcontextprotocol.modern.server.feature.ServerChange;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Mono;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Protocol version 2026-07-28 on the endpoint of the earlier versions. Subclasses run the scenarios on the blocking and
 * on the reactive controller.
 */
abstract class AbstractModernProtocolTest {
    static final String PROPERTY = "modern-protocol-test";
    static final String VERSION = "2026-07-28";
    private static final String META = "io.modelcontextprotocol/";
    private static final Argument<Map<String, Object>> MAP = Argument.mapOf(String.class, Object.class);

    @Inject
    @Client("/")
    HttpClient httpClient;

    @Inject
    EmbeddedServer server;

    @Inject
    JsonMapper jsonMapper;

    @Inject
    McpChangeFeed changeFeed;

    @Test
    void discoverAdvertisesEveryVersion() {
        Reply reply = call("server/discover", Map.of());
        assertEquals(HttpStatus.OK, reply.status());
        assertEquals(List.of(VERSION, "2025-11-25", "2025-06-18", "2025-03-26"), reply.result().get("supportedVersions"));
        assertEquals("complete", reply.result().get("resultType"));
        assertEquals(5000, number(reply.result().get("ttlMs")));
        assertEquals("private", reply.result().get("cacheScope"));
        assertEquals("Be nice", reply.result().get("instructions"));
        Map<String, Object> capabilities = map(reply.result().get("capabilities"));
        assertEquals(true, map(capabilities.get("tools")).get("listChanged"));
        assertNotNull(capabilities.get("prompts"));
        assertNotNull(capabilities.get("resources"));
        assertNotNull(capabilities.get("completions"));
        // The primitives with a request context send log messages
        assertEquals(Map.of(), capabilities.get("logging"));
        assertEquals("modern-test", map(map(reply.result().get("_meta")).get(META + "serverInfo")).get("name"));
    }

    @Test
    void toolsAreListedAndCalled() {
        Reply list = call("tools/list", Map.of());
        assertEquals("complete", list.result().get("resultType"));
        assertEquals(5000, number(list.result().get("ttlMs")));
        assertTrue(list(list.result().get("tools")).stream().anyMatch(tool -> "add".equals(map(tool).get("name"))
            && "object".equals(map(map(tool).get("inputSchema")).get("type"))), list.body());

        Reply call = call("tools/call", Map.of("name", "add", "arguments", Map.of("a", 1.5, "b", 2)));
        assertEquals(HttpStatus.OK, call.status());
        assertEquals("complete", call.result().get("resultType"));
        assertNull(call.result().get("ttlMs"));
        assertEquals("3.5", text(call));
    }

    @Test
    void invalidArgumentsAreAToolError() {
        Reply call = call("tools/call", Map.of("name", "add", "arguments", Map.of("a", "x", "b", 2)));
        assertEquals(HttpStatus.OK, call.status());
        assertEquals(true, call.result().get("isError"));
    }

    @Test
    void promptsResourcesAndCompletionsAreServed() {
        assertTrue(call("prompts/get", Map.of("name", "greet", "arguments", Map.of("who", "Ada"))).body().contains("Hello Ada"));
        Reply read = call("resources/read", Map.of("uri", "test://readme"));
        assertTrue(read.body().contains("read me"), read.body());
        assertEquals(0, number(read.result().get("ttlMs")));
        Reply completion = call("completion/complete", Map.of(
            "ref", Map.of("type", "ref/prompt", "name", "greet"), "argument", Map.of("name", "who", "value", "A")));
        assertEquals(List.of("Ada", "Alan"), map(completion.result().get("completion")).get("values"), completion.body());
    }

    @Test
    void errorsHaveTheCodesAndStatusesOfTheVersion() {
        Reply unknownMethod = call("tasks/list", Map.of());
        assertEquals(HttpStatus.NOT_FOUND, unknownMethod.status());
        assertEquals(-32601, unknownMethod.code());

        Reply unknownTool = call("tools/call", Map.of("name", "nope"));
        assertEquals(HttpStatus.BAD_REQUEST, unknownTool.status());
        assertEquals(-32602, unknownTool.code());

        // -32002 in the earlier versions
        for (String uri : List.of("test://nope", "test://gone")) {
            Reply unknownResource = call("resources/read", Map.of("uri", uri));
            assertEquals(HttpStatus.BAD_REQUEST, unknownResource.status(), unknownResource.body());
            assertEquals(-32602, unknownResource.code());
            assertEquals(uri, map(unknownResource.error().get("data")).get("uri"));
        }
    }

    @Test
    void missingMetadataIsInvalid() {
        Reply reply = exchange(HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list", "params", Map.of()))
            .header("MCP-Protocol-Version", VERSION).header("Mcp-Method", "tools/list"));
        assertEquals(HttpStatus.BAD_REQUEST, reply.status());
        assertEquals(-32602, reply.code());
    }

    @Test
    void headersMustMatchTheBody() {
        Map<String, Object> params = params(Map.of("name", "add", "arguments", Map.of("a", 1, "b", 2)));
        assertEquals(-32020, exchange(request("tools/call", params, VERSION, "tools/list", "add")).code());
        assertEquals(-32020, exchange(request("tools/call", params, "2025-11-25", "tools/call", "add")).code());
        assertEquals(-32020, exchange(request("tools/call", params, "1999-01-01", "tools/call", "add")).code());
        assertEquals(-32020, exchange(request("tools/call", params, null, "tools/call", "add")).code());
        assertEquals(-32020, exchange(request("tools/call", params, VERSION, "tools/call", "other")).code());
        assertEquals(-32020, exchange(request("tools/call", params, VERSION, "tools/call", null)).code());
        assertEquals(-32020, exchange(request("tools/call", params, VERSION, "tools/call", "add").header("Mcp-Name", "add")).code());
        Reply encoded = exchange(request("tools/call", params, VERSION, "tools/call", "=?base64?YWRk?="));
        assertEquals("3.0", text(encoded));
    }

    @Test
    void anUnsupportedVersionInTheHeaderIsNotServedByTheVersionInTheMetadata() {
        for (String metadata : List.of("2025-11-25", VERSION)) {
            Map<String, Object> params = Map.of("_meta", Map.of(META + "protocolVersion", metadata, META + "clientCapabilities", Map.of()));
            Reply reply = exchange(request("tools/list", params, "1999-01-01", "tools/list", null));
            assertEquals(HttpStatus.BAD_REQUEST, reply.status(), reply.body());
            assertEquals(-32020, reply.code());
        }
    }

    @Test
    void theMetadataOfACompletionIsKept() {
        Map<String, Object> meta = map(call("completion/complete", Map.of("ref", Map.of("type", "ref/resource", "uri", "test://items/{id}"),
            "argument", Map.of("name", "id", "value", "4"))).result().get("_meta"));
        assertEquals("kept", meta.get("com.example/key"));
        assertEquals("modern-test", map(meta.get(META + "serverInfo")).get("name"));
    }

    @Test
    void parameterHeadersAreChecked() {
        Map<String, Object> params = params(Map.of("name", "regional", "arguments", Map.of("region", "eu")));
        Reply missing = exchange(request("tools/call", params, VERSION, "tools/call", "regional"));
        assertEquals(HttpStatus.BAD_REQUEST, missing.status(), missing.body());
        assertEquals(-32020, missing.code());
        assertEquals("eu", text(exchange(request("tools/call", params, VERSION, "tools/call", "regional").header("Mcp-Param-Region", "eu"))));
    }

    @Test
    void anUnsupportedVersionIsAnsweredWithTheSupportedOnes() {
        Map<String, Object> params = Map.of("_meta", Map.of(META + "protocolVersion", "2030-01-01", META + "clientCapabilities", Map.of()));
        Reply metadata = exchange(request("tools/list", params, "2030-01-01", "tools/list", null));
        Reply header = exchange(HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list"))
            .header("MCP-Protocol-Version", "2030-01-01"));
        for (Reply reply : List.of(metadata, header)) {
            assertEquals(HttpStatus.BAD_REQUEST, reply.status(), reply.body());
            assertEquals(-32022, reply.code());
            assertEquals(1, number(reply.json().get("id")));
            assertEquals("2030-01-01", map(reply.error().get("data")).get("requested"));
            assertTrue(list(map(reply.error().get("data")).get("supported")).contains(VERSION));
        }
    }

    @Test
    void earlierVersionsAreServedAsBefore() {
        Reply initialize = exchange(HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "initialize", "params", Map.of(
            "protocolVersion", "2025-11-25", "capabilities", Map.of(), "clientInfo", Map.of("name", "c", "version", "1")))));
        assertEquals("2025-11-25", initialize.result().get("protocolVersion"));
        Reply list = exchange(HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list"))
            .header("MCP-Protocol-Version", "2025-11-25"));
        assertNotNull(list.result().get("tools"));
        assertFalse(list.result().containsKey("resultType"));
        assertEquals(HttpStatus.ACCEPTED, exchange(HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "method", "notifications/initialized"))).status());
        // Without the metadata of the version, there is nobody to ask
        Reply book = exchange(HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/call", "params",
            Map.of("name", "book", "arguments", Map.of("city", "Rome")))));
        assertEquals(true, book.result().get("isError"), book.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"none", "info", "error"})
    void logMessagesAreSentFromTheLevelTheRequestAsksFor(String level) {
        Map<String, Object> params = params(Map.of("name", "chatty"));
        map(params.get("_meta")).put("progressToken", "p");
        if (!level.equals("none")) {
            map(params.get("_meta")).put(META + "logLevel", level);
        }
        String body = exchange(request("tools/call", params, VERSION, "tools/call", "chatty").accept("application/json", "text/event-stream")).body();
        List<String> events = body.lines().filter(line -> line.startsWith("data:")).toList();
        assertEquals(level.equals("info") ? 3 : 2, events.size(), body);
        assertTrue(events.getFirst().contains("notifications/progress"), body);
        assertEquals(level.equals("info"), body.contains("notifications/message"), body);
        assertTrue(events.getLast().contains("\"resultType\":\"complete\""), body);
    }

    @Test
    void elicitationTakesSeveralRoundTrips() {
        Map<String, Object> arguments = Map.of("name", "book", "arguments", Map.of("city", "Rome"));
        Reply first = call("tools/call", arguments);
        assertEquals("input_required", first.result().get("resultType"), first.body());
        Map<String, Object> question = map(map(first.result().get("inputRequests")).get("input-0"));
        assertEquals("elicitation/create", question.get("method"));
        assertEquals("form", map(question.get("params")).get("mode"));
        assertEquals("How many nights in Rome?", map(question.get("params")).get("message"));

        Reply second = call("tools/call", answer(arguments, first, "input-0", Map.of("action", "accept", "content", Map.of("nights", 3))));
        assertEquals("input_required", second.result().get("resultType"), second.body());
        Map<String, Object> sampling = map(map(second.result().get("inputRequests")).get("input-1"));
        assertEquals("sampling/createMessage", sampling.get("method"));

        Reply last = call("tools/call", answer(arguments, second, "input-1",
            Map.of("role", "assistant", "model", "m", "content", Map.of("type", "text", "text", "Ciao"))));
        assertEquals("complete", last.result().get("resultType"), last.body());
        assertEquals("Rome 3 Ciao", text(last));
    }

    @Test
    void promptsAndResourcesMayAskToo() {
        for (Map.Entry<String, Map<String, Object>> request : Map.of(
            "prompts/get", Map.<String, Object>of("name", "ask"),
            "resources/read", Map.<String, Object>of("uri", "test://ask")).entrySet()) {
            Reply first = call(request.getKey(), request.getValue());
            assertEquals("input_required", first.result().get("resultType"), first.body());
            Reply last = call(request.getKey(), answer(request.getValue(), first, "input-0", Map.of("action", "decline")));
            assertTrue(last.body().contains("DECLINE"), last.body());
        }
    }

    @Test
    void theStateIsOnlyValidForItsRequest() {
        Map<String, Object> arguments = Map.of("name", "book", "arguments", Map.of("city", "Rome"));
        Map<String, Object> accept = Map.of("action", "accept", "content", Map.of("nights", 3));
        Reply first = call("tools/call", arguments);
        // Other arguments, another tool, a changed state
        Reply otherCity = call("tools/call", answer(Map.of("name", "book", "arguments", Map.of("city", "Oslo")), first, "input-0", accept));
        assertEquals(-32602, otherCity.code(), otherCity.body());
        Reply otherTool = call("tools/call", answer(Map.of("name", "stubborn", "arguments", Map.of("city", "Rome")), first, "input-0", accept));
        assertEquals(-32602, otherTool.code(), otherTool.body());
        Map<String, Object> forged = new LinkedHashMap<>(answer(arguments, first, "input-0", accept));
        forged.put("requestState", "x" + forged.get("requestState"));
        assertEquals(-32602, call("tools/call", forged).code());
        // Without the state the answer is not taken, and the question is asked again
        forged.remove("requestState");
        assertEquals("input_required", call("tools/call", forged).result().get("resultType"));
        // An answer that is not one
        Reply malformed = call("tools/call", answer(arguments, first, "input-0", Map.of("action", "whatever")));
        assertEquals(-32602, malformed.code(), malformed.body());
    }

    @Test
    void aMethodThatCatchesTheEndOfItsRunStillAsks() {
        assertEquals("input_required", call("tools/call", Map.of("name", "stubborn")).result().get("resultType"));
    }

    @Test
    void aClientWithoutTheCapabilityIsNotAsked() {
        Map<String, Object> params = params(Map.of("name", "fallback"));
        map(params.get("_meta")).put(META + "clientCapabilities", Map.of());
        assertEquals("unsupported", text(exchange(request("tools/call", params, VERSION, "tools/call", "fallback"))));
    }

    @Test
    @Timeout(30)
    void changesAreSentToTheClientsThatListen() throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(server.getURL() + "/mcp").openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Accept", "application/json, text/event-stream");
        connection.setRequestProperty("MCP-Protocol-Version", VERSION);
        connection.setRequestProperty("Mcp-Method", "subscriptions/listen");
        connection.getOutputStream().write(jsonMapper.writeValueAsBytes(Map.of("jsonrpc", "2.0", "id", "s1", "method", "subscriptions/listen",
            "params", params(Map.of("notifications", Map.of("toolsListChanged", true, "promptsListChanged", false, "resourceSubscriptions", List.of("test://readme")))))));
        assertEquals(200, connection.getResponseCode());
        assertTrue(connection.getContentType().startsWith(MediaType.TEXT_EVENT_STREAM));
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            String acknowledged = nextEvent(reader, false);
            assertTrue(acknowledged.contains("notifications/subscriptions/acknowledged") && acknowledged.contains("\"toolsListChanged\":true"), acknowledged);
            changeFeed.broadcast(new ServerChange.PromptsListChanged());
            changeFeed.broadcast(new ServerChange.ToolsListChanged());
            String changed = nextEvent(reader, false);
            assertTrue(changed.contains("notifications/tools/list_changed") && changed.contains("\"s1\""), changed);
            changeFeed.broadcast(new ServerChange.ResourceUpdated("test://ask"));
            changeFeed.broadcast(new ServerChange.ResourceUpdated("test://readme"));
            String updated = nextEvent(reader, false);
            assertTrue(updated.contains("notifications/resources/updated") && updated.contains("test://readme"), updated);
            assertEquals(":", nextEvent(reader, true));
        } finally {
            connection.disconnect();
        }
    }

    @Test
    void featuresOfTheApplicationAreServed() {
        assertTrue(call("server/discover", Map.of()).body().contains("com.example/echo"));
        Map<String, Object> params = params(Map.of("text", "hi"));
        String body = exchange(request("example/echo", params, VERSION, "example/echo", null).accept("application/json", "text/event-stream")).body();
        List<String> events = body.lines().filter(line -> line.startsWith("data:")).toList();
        assertEquals(2, events.size(), body);
        assertTrue(events.getFirst().contains("notifications/progress"), body);
        assertTrue(events.getLast().contains("\"values\":[\"hi\"]"), body);
    }

    private static String nextEvent(BufferedReader reader, boolean comment) throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.startsWith(comment ? ":" : "data:")) {
                return line;
            }
        }
        throw new IOException("The stream ended");
    }

    private Reply call(String method, Map<String, Object> params) {
        Object name = params.getOrDefault("name", params.get("uri"));
        return exchange(request(method, params(params), VERSION, method, (String) name));
    }

    private static Map<String, Object> params(Map<String, Object> params) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put(META + "protocolVersion", VERSION);
        meta.put(META + "clientInfo", Map.of("name", "test", "version", "1"));
        meta.put(META + "clientCapabilities", Map.of("elicitation", Map.of("form", Map.of()), "sampling", Map.of()));
        Map<String, Object> all = new LinkedHashMap<>(params);
        all.put("_meta", meta);
        return all;
    }

    private static Map<String, Object> answer(Map<String, Object> params, Reply reply, String key, Map<String, Object> answer) {
        Map<String, Object> all = new LinkedHashMap<>(params);
        all.put("inputResponses", Map.of(key, answer));
        all.put("requestState", reply.result().get("requestState"));
        return all;
    }

    private static MutableHttpRequest<?> request(String method, Map<String, Object> params, String version, String methodHeader, String name) {
        MutableHttpRequest<?> request = HttpRequest.POST("/mcp", Map.of("jsonrpc", "2.0", "id", 1, "method", method, "params", params))
            .header("Mcp-Method", methodHeader);
        if (version != null) {
            request.header("MCP-Protocol-Version", version);
        }
        if (name != null) {
            request.header("Mcp-Name", name);
        }
        return request;
    }

    private Reply exchange(MutableHttpRequest<?> request) {
        HttpResponse<?> response;
        String body;
        try {
            HttpResponse<String> ok = httpClient.toBlocking().exchange(request, String.class);
            response = ok;
            body = ok.getBody().orElse("");
        } catch (HttpClientResponseException e) {
            response = e.getResponse();
            body = e.getResponse().getBody(String.class).orElse("");
        }
        try {
            return new Reply(response.getStatus(), body, body.startsWith("{") ? jsonMapper.readValue(body, MAP) : Map.of());
        } catch (IOException e) {
            throw new IllegalStateException(body, e);
        }
    }

    private static String text(Reply reply) {
        assertTrue(reply.json().containsKey("result"), reply.body());
        return (String) map(list(reply.result().get("content")).getFirst()).get("text");
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    private static List<?> list(Object value) {
        return value instanceof Object[] array ? List.of(array) : (List<?>) value;
    }

    private record Reply(HttpStatus status, String body, Map<String, Object> json) {
        Map<String, Object> result() {
            assertTrue(json.containsKey("result"), body);
            return map(json.get("result"));
        }

        Map<String, Object> error() {
            assertTrue(json.containsKey("error"), body);
            return map(json.get("error"));
        }

        int code() {
            return number(error().get("code"));
        }
    }

    @Requires(property = PROPERTY, value = StringUtils.TRUE)
    @Singleton
    static class Primitives {
        private static final McpSchema.ElicitRequest CONFIRM = McpSchema.ElicitFormRequest.builder("Sure?",
            Map.of("type", "object", "properties", Map.of("ok", Map.of("type", "boolean")))).build();

        @Tool
        String add(double a, double b) {
            return String.valueOf(a + b);
        }

        @Tool
        String chatty(McpRequestContext context) {
            context.progress(1);
            context.log(McpSchema.LoggingLevel.INFO, "hi");
            return "done";
        }

        @Tool
        String book(String city, McpRequestContext context) {
            McpSchema.ElicitResult nights = context.elicit(McpSchema.ElicitFormRequest.builder("How many nights in " + city + "?",
                Map.of("type", "object", "properties", Map.of("nights", Map.of("type", "integer")))).build());
            McpSchema.CreateMessageResult greeting = context.sample(McpSchema.CreateMessageRequest.builder(
                List.of(new McpSchema.SamplingMessage(McpSchema.Role.USER, new McpSchema.TextContent("Greet"))), 10).build());
            return city + " " + nights.content().get("nights") + " " + ((McpSchema.TextContent) greeting.content()).text();
        }

        @Tool
        String stubborn(McpRequestContext context) {
            try {
                return "answered " + context.elicit(CONFIRM).action();
            } catch (RuntimeException e) {
                return "failed";
            }
        }

        @Tool
        String fallback(McpRequestContext context) {
            try {
                return "answered " + context.elicit(CONFIRM).action();
            } catch (UnsupportedOperationException e) {
                return "unsupported";
            }
        }

        @Prompt(name = "greet")
        String greet(String who) {
            return "Hello " + who;
        }

        @Prompt(name = "ask")
        String ask(McpRequestContext context) {
            return context.elicit(CONFIRM).action().name();
        }

        @PromptCompletion(name = "greet")
        List<String> complete(String who) {
            return Stream.of("Ada", "Alan", "Grace").filter(name -> name.startsWith(who)).toList();
        }

        @Resource(uri = "test://readme", name = "readme")
        String readme() {
            return "read me";
        }

        @Resource(uri = "test://ask", name = "ask")
        String askResource(McpRequestContext context) {
            return context.elicit(CONFIRM).action().name();
        }

        @ResourceTemplate(uriTemplate = "test://items/{id}", name = "items")
        String item(String id) {
            return id;
        }

        @Resource(uri = "test://gone", name = "gone")
        String gone() {
            throw McpError.builder(McpSchema.ErrorCodes.RESOURCE_NOT_FOUND).message("gone").build();
        }
    }

    @Requires(property = PROPERTY, value = StringUtils.TRUE)
    @Factory
    static class Beans {
        @Singleton
        McpChangeFeed changeFeed() {
            return new McpChangeFeed();
        }

        @Singleton
        McpFeature echo() {
            return new McpFeature() {
                @Override
                public Set<String> methods() {
                    return Set.of("example/echo");
                }

                @Override
                public void capabilities(io.modelcontextprotocol.modern.McpSchema.ServerCapabilities.Builder builder) {
                    builder.extension("com.example/echo", Map.of());
                }

                @Override
                public Mono<McpAsyncResponse<CompleteResult>> handle(io.modelcontextprotocol.modern.server.McpRequestContext ctx, Object params) {
                    String text = (String) map(params).get("text");
                    return Mono.just(McpAsyncResponse.streaming(notifier -> notifier.notify("notifications/progress", Map.of("progress", 1))
                        .thenReturn(CompleteResult.of(new CompleteResult.Completion(List.of(text), 1, false)))));
                }
            };
        }
    }

    static McpSchema.CompleteResult completionWithMetadata() {
        return new McpSchema.CompleteResult(new McpSchema.CompleteResult.CompleteCompletion(List.of("42"), 1, false), Map.of("com.example/key", "kept"));
    }

    static McpSchema.Tool regionalTool() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of("region", Map.of("type", "string", "x-mcp-header", "Region")));
        schema.put("required", new ArrayList<>(List.of("region")));
        return McpSchema.Tool.builder("regional", schema).build();
    }
}
