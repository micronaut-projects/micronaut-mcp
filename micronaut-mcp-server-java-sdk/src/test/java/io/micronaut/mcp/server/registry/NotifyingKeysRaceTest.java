package io.micronaut.mcp.server.registry;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Requires;
import io.micronaut.inject.BeanDefinition;
import io.micronaut.inject.ExecutableMethod;
import io.micronaut.mcp.annotations.Tool;
import io.micronaut.mcp.server.context.McpRequestContext;
import jakarta.inject.Singleton;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a registry tells the HTTP transport about which primitives may send notifications is read from its methods on
 * the first lookup, which a development reload may overlap: the context adds the methods of the change, the reload
 * updates what the registry answers and empties its methods.
 */
class NotifyingKeysRaceTest {

    private static final String SPEC = "NotifyingKeysRaceTest";
    private static final int RUNS = 200;

    private ApplicationContext context;
    private ExecutorService threads;

    @BeforeEach
    void start() {
        context = ApplicationContext.run(Map.of("spec.name", SPEC));
        threads = Executors.newFixedThreadPool(2);
    }

    @AfterEach
    void stop() {
        threads.shutdownNow();
        context.close();
    }

    @Test
    void aFirstLookupThatOverlapsAReloadNeitherFailsNorHidesTheReload() throws Exception {
        BeanDefinition<RaceTools> definition = context.getBeanDefinition(RaceTools.class);
        ExecutableMethod<RaceTools, ?> before = definition.getRequiredMethod("before", McpRequestContext.class);
        ExecutableMethod<RaceTools, ?> after = definition.getRequiredMethod("after", McpRequestContext.class);

        for (int run = 0; run < RUNS; run++) {
            ToolRegistry registry = context.createBean(ToolRegistry.class);
            registry.addMethod(definition, before);
            CyclicBarrier ready = new CyclicBarrier(2);

            CompletableFuture<Boolean> lookup = CompletableFuture.supplyAsync(() -> {
                await(ready);
                return registry.mayNotify("before");
            }, threads);
            CompletableFuture<Set<String>> reload = CompletableFuture.supplyAsync(() -> {
                await(ready);
                // the context feeds the registry the method of the change, then the reload applies the change
                registry.addMethod(definition, after);
                Set<String> withheld = registry.applyNotifyingChange(List.of(before), List.of(after), true);
                registry.forgetMethods();
                return withheld;
            }, threads);

            lookup.get(10, TimeUnit.SECONDS);
            assertEquals(Set.of(), reload.get(10, TimeUnit.SECONDS));
            assertTrue(registry.mayNotify("after"), "run " + run);
            assertFalse(registry.mayNotify("before"), "run " + run);
        }
    }

    @Test
    void anAddedMethodIsWithheldWhenItMayNotNotify() {
        BeanDefinition<RaceTools> definition = context.getBeanDefinition(RaceTools.class);
        ExecutableMethod<RaceTools, ?> after = definition.getRequiredMethod("after", McpRequestContext.class);
        ToolRegistry registry = context.createBean(ToolRegistry.class);

        assertEquals(Set.of("after"), registry.applyNotifyingChange(List.of(), List.of(after), false));
        assertFalse(registry.mayNotify("after"));
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Singleton
    @Requires(property = "spec.name", value = SPEC)
    static class RaceTools {
        @Tool(name = "before", description = "Before the change")
        String before(McpRequestContext context) {
            return "before";
        }

        @Tool(name = "after", description = "After the change")
        String after(McpRequestContext context) {
            return "after";
        }
    }
}
