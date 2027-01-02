package io.micronaut.mcp.server.stateless.sync.tools.toolarglist;

import io.micronaut.context.annotation.Property;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.client.BlockingHttpClient;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A list argument of records binds element by element: the binder converts to the argument's
 * generic type, not its raw class, so each JSON object becomes the record and not a map.
 */
@Property(name = "micronaut.mcp.server.transport", value = "HTTP")
@Property(name = "spec.name", value = "StatelessSyncToolArgListTest")
@MicronautTest
class StatelessSyncToolArgListTest {

    @Test
    void aListOfRecordsBindsEachElement(@Client("/") HttpClient httpClient) throws JSONException {
        BlockingHttpClient client = httpClient.toBlocking();
        String call = """
            {"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"join","arguments":{"items":[{"name":"a"},{"name":"b"}]}}}""";
        String result = assertDoesNotThrow(() -> client.retrieve(HttpRequest.POST("/mcp", call)));
        JSONAssert.assertEquals("""
            {"jsonrpc":"2.0","id":2,"result":{"content":[{"type":"text","text":"a,b"}],"isError":false}}""", result, false);
    }

    @Test
    void anUnconvertibleElementRejectsTheEntireList(@Client("/") HttpClient httpClient, Tools tools) throws JSONException {
        int calls = tools.calls();
        String call = """
            {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"join","arguments":{"items":[{"name":"a"},42]}}}""";
        String result = httpClient.toBlocking().retrieve(HttpRequest.POST("/mcp", call));
        assertEquals(calls, tools.calls());
        JSONAssert.assertEquals("""
            {"jsonrpc":"2.0","id":3,"result":{"isError":true}}""", result, false);
    }
}
