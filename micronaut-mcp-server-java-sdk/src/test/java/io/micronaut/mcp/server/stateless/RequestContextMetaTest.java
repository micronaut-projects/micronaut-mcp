package io.micronaut.mcp.server.stateless;

import io.micronaut.context.annotation.Property;
import io.micronaut.context.annotation.Requires;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.mcp.annotations.Tool;
import io.micronaut.mcp.server.context.McpRequestContext;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.modelcontextprotocol.spec.HttpHeaders;
import jakarta.inject.Singleton;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;

/**
 * A tool reads the metadata and the session ID a client sends over HTTP. A session named in the metadata is not the
 * session of the transport.
 */
@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "RequestContextMetaTest")
@MicronautTest
class RequestContextMetaTest {

    @Test
    void aToolReadsTheMetadataAndTheSessionHeader(@Client("/") HttpClient httpClient) throws JSONException {
        assertText("trace=t1 session=H1", httpClient, call("""
            , "_meta": {"example.com/trace": "t1", "sessionId": "M1"}""").header(HttpHeaders.MCP_SESSION_ID, "H1"));
    }

    @Test
    void theMetadataDoesNotNameTheSession(@Client("/") HttpClient httpClient) throws JSONException {
        assertText("trace=t1 session=null", httpClient, call("""
            , "_meta": {"example.com/trace": "t1", "sessionId": "M1"}"""));
    }

    @Test
    void aRequestMayHaveNeither(@Client("/") HttpClient httpClient) throws JSONException {
        assertText("trace=null session=null", httpClient, call(""));
    }

    private static MutableHttpRequest<String> call(String meta) {
        return HttpRequest.POST("/mcp", """
            {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"describe","arguments":{}%s}}""".formatted(meta));
    }

    private static void assertText(String text, HttpClient httpClient, HttpRequest<String> request) throws JSONException {
        JSONAssert.assertEquals("""
            {"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"%s"}],"isError":false}}""".formatted(text),
            httpClient.toBlocking().retrieve(request), false);
    }

    @Requires(property = "spec.name", value = "RequestContextMetaTest")
    @Singleton
    static class DescribeTool {
        @Tool
        String describe(McpRequestContext context) {
            return "trace=" + context.meta().get("example.com/trace") + " session=" + context.sessionId();
        }
    }
}
