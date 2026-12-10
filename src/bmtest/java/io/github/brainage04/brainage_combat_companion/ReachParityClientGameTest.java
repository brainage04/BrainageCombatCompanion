package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

/** Observes actual LocalPlayer ray selection, not a substituted geometry helper. */
@SuppressWarnings("UnstableApiUsage")
public final class ReachParityClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        final var fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy player picking",
                server -> {
                    server.runOnServer(fixture::openMatch);
                    final var evidence =
                            context.computeOnClient(
                                    client ->
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-reach.jsonl"));
                    try (var trace =
                            new PrintWriter(java.nio.file.Files.newBufferedWriter(evidence))) {
                        for (int mode : new int[] {1, 2, 0}) {
                            server.runOnServer(mc -> fixture.reopenForMode(mc, mode));
                            final String name = mode == 1 ? "1.8" : mode == 2 ? "1.7" : "26.3";
                            context.waitFor(client -> CombatCompanion.POLICY.mode().equals(name));
                            context.waitFor(
                                    client ->
                                            client.level
                                                            .getChunkSource()
                                                            .getChunk(
                                                                    client.player
                                                                            .chunkPosition()
                                                                            .x(),
                                                                    client.player
                                                                            .chunkPosition()
                                                                            .z(),
                                                                    ChunkStatus.FULL,
                                                                    false)
                                                    != null);
                            context.runOnClient(client -> sample(client, trace, name));
                        }
                        context.runOnClient(
                                client -> {
                                    CombatCompanion.POLICY.reset();
                                    sample(client, trace, "unknown");
                                });
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }

    private static void sample(final Minecraft client, final PrintWriter trace, final String mode) {
        final var player = client.player;
        final var origin = player.position();
        player.setPos(
                Math.floor(origin.x) + 0.5, Math.ceil(origin.y) + 5.0, Math.floor(origin.z) + 0.5);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.yRotO = 0.0F;
        player.xRotO = 0.0F;
        player.yHeadRot = 0.0F;
        player.yHeadRotO = 0.0F;
        final var eye = player.getEyePosition();
        final var target =
                new RemotePlayer(
                        client.level,
                        new GameProfile(
                                UUID.fromString("388cc812-fab0-41a4-8914-02980881a955"),
                                "ParityReach55"));
        target.setId(1_000_055);
        client.level.addEntity(target);
        for (int step = 0; step <= 6; step++) {
            client.level.setBlock(
                    BlockPos.containing(eye.x, eye.y, eye.z + step),
                    Blocks.AIR.defaultBlockState(),
                    3);
        }
        final boolean legacy = mode.equals("1.8") || mode.equals("1.7");
        try {
            for (double distance : new double[] {2.9, 3.0, 3.1}) {
                final double front = eye.z + distance + (double) 0.1F;
                target.setPos(eye.x, player.getY(), front + 0.3);
                target.setBoundingBox(
                        new AABB(
                                eye.x - 0.3,
                                player.getY(),
                                front,
                                eye.x + 0.3,
                                player.getY() + 1.8,
                                front + 0.6));
                final boolean within =
                        mode.equals("1.8") && distance <= 3.0
                                || mode.equals("1.7") && distance < 3.0;
                observe(
                        client,
                        trace,
                        mode,
                        "front-" + distance,
                        target,
                        within ? HitResult.Type.ENTITY : HitResult.Type.MISS);
            }
            final double front = eye.z + 2.5;
            target.setPos(eye.x + 0.35, player.getY(), front + 0.3);
            target.setBoundingBox(
                    new AABB(
                            eye.x + 0.05,
                            player.getY(),
                            front,
                            eye.x + 0.65,
                            player.getY() + 1.8,
                            front + 0.6));
            observe(
                    client,
                    trace,
                    mode,
                    "grazing-margin",
                    target,
                    legacy ? HitResult.Type.ENTITY : HitResult.Type.MISS);
            target.setPos(eye.x, player.getY(), eye.z + 3.5);
            target.setBoundingBox(
                    new AABB(
                            eye.x - 0.3,
                            player.getY(),
                            eye.z + 3.2,
                            eye.x + 0.3,
                            player.getY() + 1.8,
                            eye.z + 3.8));
            final BlockPos behind = BlockPos.containing(eye.x, eye.y, eye.z + 4.0);
            client.level.setBlock(behind, Blocks.STONE.defaultBlockState(), 3);
            if (!client.level.getBlockState(behind).is(Blocks.STONE)) {
                throw new AssertionError("Ray fixture did not create its farther block");
            }
            observe(
                    client,
                    trace,
                    mode,
                    "entity-beyond-reach-before-block",
                    target,
                    mode.equals("1.7") ? HitResult.Type.BLOCK : HitResult.Type.MISS);
            client.level.setBlock(behind, Blocks.AIR.defaultBlockState(), 3);
            final BlockPos before = BlockPos.containing(eye.x, eye.y, eye.z + 2.0);
            client.level.setBlock(before, Blocks.STONE.defaultBlockState(), 3);
            if (!client.level.getBlockState(before).is(Blocks.STONE)) {
                throw new AssertionError("Ray fixture did not create its intervening block");
            }
            observe(client, trace, mode, "occluded-target", target, HitResult.Type.BLOCK);
            client.level.setBlock(before, Blocks.AIR.defaultBlockState(), 3);
        } finally {
            target.remove(Entity.RemovalReason.DISCARDED);
            player.setPos(origin);
        }
    }

    private static void observe(
            final Minecraft client,
            final PrintWriter trace,
            final String mode,
            final String name,
            final Entity target,
            final HitResult.Type expected) {
        final var result = client.player.raycastHitResult(1.0F, client.player);
        final var row = new JsonObject();
        row.addProperty("mode", mode);
        row.addProperty("case", name);
        row.addProperty("expected", expected.name());
        row.addProperty("observed", result.getType().name());
        row.addProperty("eye", client.player.getEyePosition().toString());
        row.addProperty("targetBox", target.getBoundingBox().toString());
        row.addProperty("hit", result.getLocation().toString());
        trace.println(row);
        trace.flush();
        if (Boolean.parseBoolean(System.getProperty("cp55.reach.assert", "true"))
                && result.getType() != expected) {
            throw new AssertionError("Historical player picking differs: " + row);
        }
    }
}
