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

import io.micronaut.context.annotation.Requires;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.async.propagation.ReactivePropagation;
import io.micronaut.core.propagation.PropagatedContext;
import io.micronaut.core.util.StringUtils;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Post;
import io.micronaut.json.tree.JsonNode;
import io.micronaut.json.JsonMapper;
import io.micronaut.mcp.conf.server.McpServerConfiguration;
import io.micronaut.mcp.server.context.BlockingMcpRequestContext;
import io.micronaut.scheduling.TaskExecutors;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.modern.JsonRpc;
import io.modelcontextprotocol.server.McpStatelessServerHandler;
import io.modelcontextprotocol.server.McpTransportContextExtractor;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Named;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.util.concurrent.ExecutorService;

/**
 * The MCP endpoint of a synchronous server. Requests are handled on the blocking executor, which runs on virtual threads
 * where they are available, and the server invokes the primitives on that same thread, so the request context propagates
 * to them and they may block.
 *
 * <p>The route itself declares no executor: it hands the request to the blocking executor. The event stream of a
 * response is fed by the primitive while it runs on that executor, and a route on an executor has the server subscribe
 * to, and deliver, the publisher body of its response on the same executor, where each event would wait for a free
 * thread that the running primitives hold.</p>
 */
@Controller(McpController.PATH)
@Requires(property = McpServerConfiguration.PROPERTY_REACTIVE, value = StringUtils.FALSE, defaultValue = StringUtils.FALSE)
@Internal
final class McpBlockingController extends McpController {
    private final McpStreamingPolicy streamingPolicy;
    private final Scheduler blockingScheduler;

    @SuppressWarnings("java:S107")
    McpBlockingController(McpStatelessServerHandler mcpHandler,
                          McpTransportContextExtractor<HttpRequest<?>> contextExtractor,
                          JsonMapper jsonMapper,
                          McpJsonMapper mcpJsonMapper,
                          McpSchema.ServerCapabilities capabilities,
                          McpStreamingPolicy streamingPolicy,
                          @Nullable ModernProtocolHandler modernProtocolHandler,
                          @Named(TaskExecutors.BLOCKING) ExecutorService blockingExecutor) {
        super(mcpHandler, contextExtractor, jsonMapper, mcpJsonMapper, capabilities, modernProtocolHandler);
        this.streamingPolicy = streamingPolicy;
        // The propagated context of the request, with the request itself, follows the hop to another blocking thread
        this.blockingScheduler = Schedulers.fromExecutor(task -> blockingExecutor.execute(PropagatedContext.wrapCurrent(task)));
    }

    // The route returns a JSON-RPC response or an error body, so the response body type is a wildcard
    @SuppressWarnings({"java:S3740", "java:S1452"})
    @Post
    Mono<HttpResponse<?>> handlePost(HttpRequest<?> request, @Body @Nullable McpRequestBody requestBody) {
        JsonNode body = requestBody != null ? requestBody.value() : null;
        Mono<HttpResponse<?>> result = Mono.deferContextual(context -> {
            // on the blocking executor: matching a URI against the resource templates may take a while
            boolean streaming = streamingPolicy.mayStream(request, body);
            var requestContext = PropagatedContext.getOrEmpty().plus(new BlockingMcpRequestContext(Thread.currentThread(), context));
            return Mono.from(ReactivePropagation.propagate(requestContext, handle(request, body, streaming)));
        });
        // The route returns at once, so the first notification can be written while the worker continues
        return result.subscribeOn(blockingScheduler);
    }

    @Override
    boolean isBlocking() {
        return true;
    }

    @Override
    Flux<JsonRpc.JSONRPCMessage> onWorker(Flux<JsonRpc.JSONRPCMessage> messages) {
        return messages.subscribeOn(blockingScheduler);
    }
}
