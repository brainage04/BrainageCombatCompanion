package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/**
 * ShaderManager compiles pipelines on the worker pool, so several threads ask ShaderManagerMixin
 * for the entity fragment source at once on every resource reload. Each must get the patched form
 * of the source it was handed: a cache shared between them once returned {@code null} on the first
 * load and failed the reload ("Couldn't find source for FRAGMENT shader (minecraft:core/entity)").
 */
class LegacyHurtShaderConcurrencyTest {
    private static final int THREADS = 8;
    private static final int ROUNDS = 400;

    @Test
    void concurrentLookupsEachGetThePatchOfTheirOwnSource() throws Exception {
        final String installed = installedEntityShader();
        final ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            final CyclicBarrier start = new CyclicBarrier(THREADS);
            for (int round = 0; round < ROUNDS; round++) {
                // A new String per round, as each reload reads the resource again.
                final String source = "// reload " + round + "\n" + installed;
                final String expected = LegacyHurtShader.apply(source);
                final List<Future<String>> results = new ArrayList<>();
                for (int thread = 0; thread < THREADS; thread++) {
                    results.add(
                            pool.submit(
                                    () -> {
                                        start.await();
                                        return LegacyHurtShader.apply(source);
                                    }));
                }
                for (Future<String> result : results) {
                    final String patched = result.get();
                    assertNotNull(
                            patched, "round " + round + ": a source vanilla found came back null");
                    assertEquals(
                            expected,
                            patched,
                            "round " + round + ": patched another reload's source");
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void aSourceWithoutTheAnchorIsReturnedAsVanillaLoadedIt() {
        final String source = "void main() {\n    fragColor = vec4(1.0);\n}\n";
        assertSame(source, LegacyHurtShader.apply(source));
        assertSame(source, LegacyHurtShader.apply(source));
    }

    private static String installedEntityShader() throws IOException {
        try (InputStream input =
                LegacyHurtShaderConcurrencyTest.class.getResourceAsStream(
                        "/assets/minecraft/shaders/core/entity.fsh")) {
            assertNotNull(input, "The installed entity fragment shader must be on the classpath");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
