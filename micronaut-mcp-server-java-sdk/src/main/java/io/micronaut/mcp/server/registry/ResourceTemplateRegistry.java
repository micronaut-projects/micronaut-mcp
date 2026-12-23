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
package io.micronaut.mcp.server.registry;

import io.micronaut.context.BeanContext;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.exceptions.ConfigurationException;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.bind.ArgumentBinderRegistry;
import io.micronaut.inject.ExecutableMethod;
import org.jspecify.annotations.Nullable;
import io.micronaut.mcp.conf.server.McpServerConfiguration;
import io.micronaut.mcp.server.exceptions.McpErrorExceptionMapper;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpAsyncServerExchange;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpStatelessServerFeatures;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Singleton;
import io.micronaut.mcp.annotations.ResourceTemplate;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

/**
 * The registry of {@link ResourceTemplate}-annotated methods.
 * Produces MCP Resource Template specifications with handlers that invoke the annotated methods.
 */
@Requires(beans = McpServerConfiguration.class)
@Singleton
@Internal
public final class ResourceTemplateRegistry extends AbstractMcpMethodRegistry<
    McpServerFeatures.SyncResourceTemplateSpecification,
    McpServerFeatures.AsyncResourceTemplateSpecification,
    McpStatelessServerFeatures.SyncResourceTemplateSpecification,
    McpStatelessServerFeatures.AsyncResourceTemplateSpecification> {

    private static final Class<?>[] BOUND_PARAMETER_TYPES = {McpTransportContext.class, McpSchema.ReadResourceRequest.class};
    private final ArgumentBinderRegistry<UriTemplateReadResourceRequest> argumentBinderRegistry;
    private final AtomicReference<@Nullable NotifyingTemplates> notifyingTemplates = new AtomicReference<>();

    ResourceTemplateRegistry(List<McpErrorExceptionMapper<? extends Throwable>> exceptionMappers,
                             BeanContext beanContext,
                             ArgumentBinderRegistry<UriTemplateReadResourceRequest> argumentBinderRegistry) {
        super(exceptionMappers, beanContext);
        this.argumentBinderRegistry = argumentBinderRegistry;
    }

    @Override
    protected Class<?>[] boundParameterTypes() {
        return BOUND_PARAMETER_TYPES;
    }

    @Override
    public List<McpServerFeatures.SyncResourceTemplateSpecification> getSyncSpecs() {
        return streamMethods()
            .map(m -> {
                McpSchema.ResourceTemplate resourceTemplate = toResourceTemplate(m.method());
                return new McpServerFeatures.SyncResourceTemplateSpecification(resourceTemplate,
                    syncHandler(m));
            })
            .toList();
    }

    @Override
    public List<McpServerFeatures.AsyncResourceTemplateSpecification> getAsyncSpecs() {
        return streamMethods()
            .map(m -> {
                McpSchema.ResourceTemplate resourceTemplate = toResourceTemplate(m.method());
                return new McpServerFeatures.AsyncResourceTemplateSpecification(resourceTemplate,
                    asyncHandler(m));
            })
            .toList();
    }

    @Override
    public List<McpStatelessServerFeatures.SyncResourceTemplateSpecification> getStatelessSyncSpecs() {
        return streamMethods()
            .map(m -> {
                McpSchema.ResourceTemplate resourceTemplate = toResourceTemplate(m.method());
                return new McpStatelessServerFeatures.SyncResourceTemplateSpecification(resourceTemplate,
                    statelessSyncHandler(m));
            })
            .toList();
    }

    @Override
    public List<McpStatelessServerFeatures.AsyncResourceTemplateSpecification> getStatelessAsyncSpecs() {
        return streamMethods()
            .map(m -> {
                McpSchema.ResourceTemplate resourceTemplate = toResourceTemplate(m.method());
                return new McpStatelessServerFeatures.AsyncResourceTemplateSpecification(resourceTemplate,
                    statelessAsyncHandler(m));
            })
            .toList();
    }

    private static <B> McpSchema.ResourceTemplate toResourceTemplate(ExecutableMethod<B, Object> method) {
        String uri = uriTemplateValue(method);
        String name = method.stringValue(ResourceTemplate.class, NAME_PROPERTY).orElse(ResourceTemplate.ELEMENT_NAME);
        if (ResourceTemplate.ELEMENT_NAME.equals(name)) {
            name = method.getName();
        }
        String title = method.stringValue(ResourceTemplate.class, TITLE_PROPERTY).orElse(null);
        String description = method.stringValue(ResourceTemplate.class, DESCRIPTION_PROPERTY).orElse(null);
        String mimeType = mimeType(method);
        McpSchema.Annotations annotations = resourceAnnotations(method, ResourceTemplate.class);
        return new McpSchema.ResourceTemplate(uri, name, title, description, mimeType, annotations, meta(method), icons(method));
    }

    private <B> BiFunction<McpSyncServerExchange, McpSchema.ReadResourceRequest, McpSchema.ReadResourceResult> syncHandler(
        Method<B> m
    ) {
        UriTemplateReadResourceRequest.Template uriTemplate = uriTemplate(m.method());
        String mimeType = mimeType(m.method());
        return (exchange, request) -> invokeAndMap(m, uriTemplate, mimeType, exchange, request);
    }

    private <B> BiFunction<McpAsyncServerExchange, McpSchema.ReadResourceRequest, Mono<McpSchema.ReadResourceResult>> asyncHandler(
        Method<B> m
    ) {
        UriTemplateReadResourceRequest.Template uriTemplate = uriTemplate(m.method());
        String mimeType = mimeType(m.method());
        return (exchange, request) -> invokeAndMapAsync(m, uriTemplate, mimeType, exchange, request);
    }

    private <B> BiFunction<McpTransportContext, McpSchema.ReadResourceRequest, McpSchema.ReadResourceResult> statelessSyncHandler(
        Method<B> m
    ) {
        UriTemplateReadResourceRequest.Template uriTemplate = uriTemplate(m.method());
        String mimeType = mimeType(m.method());
        return (ctx, request) -> invokeAndMap(m, uriTemplate, mimeType, ctx, request);
    }

    private <B> BiFunction<McpTransportContext, McpSchema.ReadResourceRequest, Mono<McpSchema.ReadResourceResult>> statelessAsyncHandler(
        Method<B> m
    ) {
        UriTemplateReadResourceRequest.Template uriTemplate = uriTemplate(m.method());
        String mimeType = mimeType(m.method());
        return (ctx, request) -> invokeAndMapAsync(m, uriTemplate, mimeType, ctx, request);
    }

    /**
     * A request designates a resource template by the URI of a resource it matches.
     *
     * @param uri The URI of a resource
     * @return Whether a template matching the URI declares an {@link io.micronaut.mcp.server.context.McpRequestContext}
     * parameter, so reading the resource may send notifications
     */
    @Override
    public boolean mayNotify(String uri) {
        Set<String> keys = notifyingKeys();
        NotifyingTemplates compiled = notifyingTemplates.get();
        if (compiled == null || compiled.keys() != keys) {
            compiled = new NotifyingTemplates(keys, keys.stream().map(UriTemplateReadResourceRequest.Template::compile).toList());
            notifyingTemplates.set(compiled);
        }
        for (UriTemplateReadResourceRequest.Template template : compiled.templates()) {
            // Guarded as reading the resource is, so that a URI a template cannot match is not matched slowly
            if (UriTemplateReadResourceRequest.matches(template, uri)) {
                return true;
            }
        }
        return false;
    }

    private static UriTemplateReadResourceRequest.Template uriTemplate(ExecutableMethod<?, ?> method) {
        return UriTemplateReadResourceRequest.Template.compile(uriTemplateValue(method));
    }

    /**
     * A request designates a resource template by the URI of a resource it matches, so the template is its key.
     *
     * @param method A registered method
     * @return The URI template of the method
     */
    @Override
    protected String notifyingKey(ExecutableMethod<?, ?> method) {
        return uriTemplateValue(method);
    }

    private static String uriTemplateValue(ExecutableMethod<?, ?> method) {
        return method.stringValue(ResourceTemplate.class, URI_TEMPLATE_PROPERTY)
            .orElseThrow(() -> new ConfigurationException("Missing required member uriTemplate in @ResourceTemplate on method "
                + method.getDeclaringType().getSimpleName() + "." + method.getDescription(true)));
    }

    private static String mimeType(ExecutableMethod<?, ?> method) {
        return method.stringValue(ResourceTemplate.class, MIME_TYPE_PROPERTY).orElse(ResourceTemplate.DEFAULT_MIME_TYPE);
    }

    private <B> McpSchema.ReadResourceResult invokeAndMap(Method<B> m,
                                                          UriTemplateReadResourceRequest.Template uriTemplate,
                                                          String mimeType,
                                                          Object mcpTransportContext,
                                                          McpSchema.ReadResourceRequest request) {
        // Matched where the method runs, on its executor if it declares one, so that a slow match of an untrusted URI
        // does not run on the transport thread
        return observed(McpSchema.METHOD_RESOURCES_READ, uriTemplate.uriTemplate(),
            () -> m.call(() -> m.invoke(argumentBinderRegistry, UriTemplateReadResourceRequest.of(uriTemplate, request), mcpTransportContext, request),
                mcpTransportContext, result -> map(mimeType, request, result), e -> handleReadFailure(m, e)));
    }

    private <B> Mono<McpSchema.ReadResourceResult> invokeAndMapAsync(Method<B> m,
                                                                     UriTemplateReadResourceRequest.Template uriTemplate,
                                                                     String mimeType,
                                                                     Object mcpTransportContext,
                                                                     McpSchema.ReadResourceRequest request) {
        // Matched where the method runs, see invokeAndMap
        return observedAsync(McpSchema.METHOD_RESOURCES_READ, uriTemplate.uriTemplate(),
            () -> m.callAsync(() -> m.invoke(argumentBinderRegistry, UriTemplateReadResourceRequest.of(uriTemplate, request), mcpTransportContext, request),
                result -> map(mimeType, request, result), e -> handleReadFailure(m, e)));
    }

    private <R> R handleReadFailure(Method<?> method, Throwable error) {
        if (error instanceof UriTemplateReadResourceRequest.InvalidUriTemplateException invalid) {
            throw invalid;
        }
        return failWithMcpError(method, error);
    }

    private static McpSchema.ReadResourceResult map(String mimeType, McpSchema.ReadResourceRequest request, @Nullable Object result) {
        if (result instanceof McpSchema.ReadResourceResult r) {
            return r;
        }
        if (result instanceof CharSequence text) {
            McpSchema.TextResourceContents contents = new McpSchema.TextResourceContents(request.uri(), mimeType, text.toString());
            return new McpSchema.ReadResourceResult(List.of(contents));
        }
        // Unsupported return type: return empty contents
        return new McpSchema.ReadResourceResult(List.of());
    }

    /**
     * The compiled templates of the keys {@link #mayNotify} was last asked with.
     *
     * @param keys The URI templates of the methods that may notify
     * @param templates The compiled templates
     */
    private record NotifyingTemplates(Set<String> keys, List<UriTemplateReadResourceRequest.Template> templates) {
    }
}
