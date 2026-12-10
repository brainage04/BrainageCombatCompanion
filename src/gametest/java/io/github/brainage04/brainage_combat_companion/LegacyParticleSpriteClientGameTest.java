package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleTypes;

/** Measures the actual providers' stitched sprite masks and selected UV bounds. */
@SuppressWarnings("UnstableApiUsage")
public final class LegacyParticleSpriteClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Historical critical particle sprites",
                server ->
                        context.runOnClient(
                                client -> {
                                    int differences = 0;
                                    final var output =
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-particle-sprites.jsonl");
                                    try (var trace =
                                            new PrintWriter(Files.newBufferedWriter(output))) {
                                        for (String mode : new String[] {"1.8", "1.7", "26.3"}) {
                                            CombatCompanion.POLICY.reset();
                                            CombatCompanion.CONFIG.reset();
                                            final boolean legacy = !mode.equals("26.3");
                                            if (legacy) {
                                                CombatCompanion.CONFIG.toggle(
                                                        EnumCosmetic.PARTICLES);
                                            }
                                            if (mode.equals("1.7")) {
                                                CombatCompanion.CONFIG.toggleStyle();
                                            }
                                            for (boolean enchanted : new boolean[] {false, true}) {
                                                final Particle particle =
                                                        Objects.requireNonNull(
                                                                client.particleEngine
                                                                        .createParticle(
                                                                                enchanted
                                                                                        ? ParticleTypes
                                                                                                .ENCHANTED_HIT
                                                                                        : ParticleTypes
                                                                                                .CRIT,
                                                                                client.player
                                                                                        .getX(),
                                                                                client.player.getY()
                                                                                        + 2,
                                                                                client.player
                                                                                        .getZ(),
                                                                                0,
                                                                                0,
                                                                                0));
                                                final TextureAtlasSprite sprite = sprite(particle);
                                                long mask = 0;
                                                for (int y = 0; y < 8; y++) {
                                                    for (int x = 0; x < 8; x++) {
                                                        if (!sprite.contents()
                                                                .isTransparent(0, x, y)) {
                                                            mask |= 1L << (y * 8 + x);
                                                        }
                                                    }
                                                }
                                                long expectedMask =
                                                        enchanted
                                                                ? 0x49362241223649L
                                                                : 0x41763e1c3e3641L;
                                                if (!legacy && !enchanted) {
                                                    expectedMask &= ~(1L << (5 * 8 + 6));
                                                }
                                                final float uSpan =
                                                        (uv(particle, "getU1")
                                                                        - uv(particle, "getU0"))
                                                                / (sprite.getU1() - sprite.getU0());
                                                final float vSpan =
                                                        (uv(particle, "getV1")
                                                                        - uv(particle, "getV0"))
                                                                / (sprite.getV1() - sprite.getV0());
                                                final float expectedSpan =
                                                        legacy
                                                                ? (0.0625F + 0.0624375F - 0.0625F)
                                                                        * 16.0F
                                                                : 1.0F;
                                                final boolean matches =
                                                        sprite.contents().width() == 8
                                                                && sprite.contents().height() == 8
                                                                && mask == expectedMask
                                                                && Math.abs(uSpan - expectedSpan)
                                                                        < 0.00002F
                                                                && Math.abs(vSpan - expectedSpan)
                                                                        < 0.00002F;
                                                final JsonObject row = new JsonObject();
                                                row.addProperty("mode", mode);
                                                row.addProperty(
                                                        "kind",
                                                        enchanted ? "enchanted-hit" : "crit");
                                                row.addProperty(
                                                        "sprite",
                                                        sprite.contents().name().toString());
                                                row.addProperty("mask", Long.toHexString(mask));
                                                row.addProperty(
                                                        "expectedMask",
                                                        Long.toHexString(expectedMask));
                                                row.addProperty("uSpan", uSpan);
                                                row.addProperty("vSpan", vSpan);
                                                row.addProperty("expectedSpan", expectedSpan);
                                                row.addProperty("matches", matches);
                                                trace.println(row);
                                                if (!matches) {
                                                    differences++;
                                                }
                                            }
                                        }
                                    } catch (IOException exception) {
                                        throw new UncheckedIOException(exception);
                                    } finally {
                                        CombatCompanion.POLICY.reset();
                                        CombatCompanion.CONFIG.reset();
                                    }
                                    if (differences != 0) {
                                        throw new AssertionError(
                                                "Historical particle sprites differ: "
                                                        + differences);
                                    }
                                }));
    }

    private static TextureAtlasSprite sprite(final Particle particle) {
        try {
            final Field field = SingleQuadParticle.class.getDeclaredField("sprite");
            field.setAccessible(true);
            return (TextureAtlasSprite) field.get(particle);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot inspect the actual particle sprite", exception);
        }
    }

    private static float uv(final Particle particle, final String name) {
        try {
            final Method method = SingleQuadParticle.class.getDeclaredMethod(name);
            method.setAccessible(true);
            return ((Number) method.invoke(particle)).floatValue();
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot inspect the actual particle UV", exception);
        }
    }
}
