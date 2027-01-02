package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

@SuppressWarnings("UnstableApiUsage")
public final class LegacyAudioClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        final var observations = new ArrayList<String>();
        final var failures = new ArrayList<String>();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Historical audio resource acceptance",
                server -> {
                    context.runOnClient(
                            client -> {
                                CombatCompanion.POLICY.reset();
                                CombatCompanion.CONFIG.reset();
                                CombatCompanion.CONFIG.toggle(EnumCosmetic.SOUNDS);
                            });
                    context.waitTicks(80);
                    context.runOnClient(
                            client -> {
                                final Set<String> hurt =
                                        Set.of(
                                                "8760ebb9d4b1fe9457ef272324ecd6b4329a593e",
                                                "144867e8792415e2873293f06ecce85cd32bb4e8",
                                                "c73dcedde5031fcf242b08b3405f63098cd70641");
                                final Set<String> bow =
                                        Set.of("87edc11141fb5a045f2ed830b545aaa73f96ee99");
                                final var expected =
                                        Map.of(
                                                "entity.player.hurt",
                                                hurt,
                                                "entity.snowball.throw",
                                                bow,
                                                "entity.egg.throw",
                                                bow,
                                                "entity.fishing_bobber.throw",
                                                bow,
                                                "entity.item.pickup",
                                                Set.of("8f45b5faf6dfae2065846d26612f7552b73640dd"));
                                try {
                                    for (var entry : expected.entrySet()) {
                                        final var sound =
                                                SimpleSoundInstance.forUI(
                                                        net.minecraft.core.Holder.direct(
                                                                SoundEvent.createVariableRangeEvent(
                                                                        Identifier
                                                                                .withDefaultNamespace(
                                                                                        entry
                                                                                                .getKey()))),
                                                        1.0F,
                                                        1.0F);
                                        sound.resolveAndSelectSound(client.getSoundManager());
                                        final Identifier resource = sound.getSound().getPath();
                                        final byte[] bytes;
                                        try (var input =
                                                client.getResourceManager()
                                                        .getResourceOrThrow(resource)
                                                        .open()) {
                                            bytes = input.readAllBytes();
                                        }
                                        final String hash =
                                                HexFormat.of()
                                                        .formatHex(
                                                                MessageDigest.getInstance("SHA-1")
                                                                        .digest(bytes));
                                        observations.add(
                                                "{\"event\":\""
                                                        + entry.getKey()
                                                        + "\",\"resource\":\""
                                                        + resource
                                                        + "\",\"sha1\":\""
                                                        + hash
                                                        + "\"}");
                                        if (!entry.getValue().contains(hash)) {
                                            failures.add(entry.getKey() + " selected " + hash);
                                        }
                                    }
                                    final var retrieve =
                                            SimpleSoundInstance.forUI(
                                                    net.minecraft.core.Holder.direct(
                                                            SoundEvent.createVariableRangeEvent(
                                                                    Identifier.withDefaultNamespace(
                                                                            "entity.fishing_bobber.retrieve"))),
                                                    1.0F,
                                                    1.0F);
                                    final boolean silent =
                                            !retrieve.resolveAndSelectSound(
                                                    client.getSoundManager());
                                    observations.add(
                                            "{\"event\":\"entity.fishing_bobber.retrieve\",\"silent\":"
                                                    + silent
                                                    + "}");
                                    if (!silent) {
                                        failures.add(
                                                "Historical empty rod retrieval emitted a sound");
                                    }
                                } catch (IOException | NoSuchAlgorithmException exception) {
                                    throw new AssertionError(
                                            "Could not inspect resolved audio resources",
                                            exception);
                                } finally {
                                    CombatCompanion.CONFIG.reset();
                                    CombatCompanion.POLICY.reset();
                                }
                            });
                });
        final Path output =
                Path.of(
                        System.getProperty(
                                "companion.audioEvidence", "build/legacy-audio-parity.jsonl"));
        try {
            Files.createDirectories(output.toAbsolutePath().getParent());
            Files.write(output, observations);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        if (!failures.isEmpty()) {
            throw new AssertionError(String.join("; ", failures));
        }
    }
}
