package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * 1.7 and 1.8 have no swim pose. A real client and a real BM server: a sprint-swimming player of a
 * legacy match keeps the standing pose, 0.6 x 1.8 box, 1.62 eye height and a camera at the eyes on
 * both sides, swims at the 1.7/1.8 drag and sinks at the 1.7/1.8 rate; with the match's {@code
 * legacy_modern_swimming} on, and in a 26.3 match, the modern swim pose and speed stay.
 */
@SuppressWarnings("UnstableApiUsage")
public final class SwimParityClientGameTest implements FabricClientGameTest {
    /** Fixed point of {@code v = 0.8 * (v + 0.98 * 0.02)}: the 1.7/1.8 sprint or walk in water. */
    private static final double LEGACY_SPEED = 0.8 * 0.0196 / (1 - 0.8);

    /** Fixed point of {@code v = 0.8 * v - 0.02}. */
    private static final double LEGACY_SINK = -0.02 / (1 - 0.8);

    private static BlockPos poolBase = BlockPos.ZERO;

    private record Sample(
            boolean swimming,
            String pose,
            float eye,
            float height,
            double cameraAboveFeet,
            double horizontal,
            double vertical) {}

    @Override
    public void runTest(final ClientGameTestContext context) {
        final var fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy swimming",
                server -> {
                    final var evidence =
                            context.computeOnClient(
                                    client ->
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-swim.jsonl"));
                    try (var trace =
                            new PrintWriter(java.nio.file.Files.newBufferedWriter(evidence))) {
                        // mode, modern swimming rule, expected name
                        scenario(context, server, fixture, trace, 1, false);
                        scenario(context, server, fixture, trace, 2, false);
                        scenario(context, server, fixture, trace, 1, true);
                        scenario(context, server, fixture, trace, 0, false);
                        // Turned back off for the next match: the ban returns.
                        scenario(context, server, fixture, trace, 1, false);
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        context.getInput().releaseKey(options -> options.keyUp);
                        context.getInput().releaseKey(options -> options.keySprint);
                        server.runOnServer(
                                mc -> {
                                    command(
                                            mc,
                                            "gamerule skyport_minigames:legacy_modern_swimming 0");
                                    fixture.closeMatch(mc);
                                });
                    }
                });
    }

    private static void scenario(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final BmClientGameTest fixture,
            final PrintWriter trace,
            final int mode,
            final boolean modernSwimmingRule) {
        final String name = mode == 1 ? "1.8" : mode == 2 ? "1.7" : "26.3";
        final boolean legacy = mode != 0;
        final boolean swims = !legacy || modernSwimmingRule;
        final String label = name + (modernSwimmingRule ? " + legacy_modern_swimming" : "");
        server.runOnServer(
                mc -> {
                    command(
                            mc,
                            "gamerule skyport_minigames:legacy_modern_swimming "
                                    + (modernSwimmingRule ? 1 : 0));
                    fixture.reopenForMode(mc, mode);
                });
        context.waitFor(client -> CombatCompanion.POLICY.mode().equals(name));
        // The swim choice follows the state packet; without it the default is the ban.
        if (legacy) {
            context.waitFor(
                    client -> CombatCompanion.POLICY.modernSwimming() == modernSwimmingRule);
        }
        context.waitTicks(5);
        context.runOnClient(
                client -> {
                    client.player.closeContainer();
                    client.gui.setScreen(null);
                });

        // Sprint-swim forward under water.
        server.runOnServer(mc -> pool(mc, 0));
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keySprint);
        context.waitTicks(40);
        final Sample client = sampleClient(context);
        final Sample serverSide = server.computeOnServer(SwimParityClientGameTest::sampleServer);
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);

        // Sink from mid-pool, nothing held.
        context.waitTicks(3);
        server.runOnServer(mc -> pool(mc, 3));
        context.waitTicks(10);
        final Sample sink = sampleClient(context);

        final var row = new JsonObject();
        row.addProperty("scenario", label);
        row.addProperty("client_swimming", client.swimming());
        row.addProperty("client_pose", client.pose());
        row.addProperty("client_eye", client.eye());
        row.addProperty("client_height", client.height());
        row.addProperty("camera_above_feet", client.cameraAboveFeet());
        row.addProperty("server_swimming", serverSide.swimming());
        row.addProperty("server_pose", serverSide.pose());
        row.addProperty("server_eye", serverSide.eye());
        row.addProperty("server_height", serverSide.height());
        row.addProperty("horizontal_speed", client.horizontal());
        row.addProperty("sink_speed", sink.vertical());
        trace.println(row);
        trace.flush();

        final String expectedPose = swims ? "SWIMMING" : "STANDING";
        final float expectedEye = swims ? 0.4F : 1.62F;
        final float expectedHeight = swims ? 0.6F : 1.8F;
        for (Sample side : new Sample[] {client, serverSide}) {
            final String who = side == client ? "client" : "server";
            check(side.swimming() == swims, label + ": " + who + " swimming flag: " + row);
            check(side.pose().equals(expectedPose), label + ": " + who + " pose: " + row);
            check(Math.abs(side.eye() - expectedEye) < 1.0E-4, label + ": " + who + " eye: " + row);
            check(
                    Math.abs(side.height() - expectedHeight) < 1.0E-4,
                    label + ": " + who + " box height: " + row);
        }
        if (swims) {
            check(
                    client.cameraAboveFeet() < 0.8,
                    label + ": the modern swim camera did not drop: " + row);
            if (!legacy) {
                check(
                        client.horizontal() > LEGACY_SPEED + 0.03,
                        label + ": the modern sprint-swim drag changed: " + row);
                check(
                        sink.vertical() > LEGACY_SINK + 0.05,
                        label + ": modern sink changed: " + row);
            }
        } else {
            check(
                    client.cameraAboveFeet() > 1.5,
                    label + ": the camera dropped to the swimming height: " + row);
            check(
                    Math.abs(client.horizontal() - LEGACY_SPEED) < 0.005,
                    label + ": sprint-swim speed is not the 1.7/1.8 water speed: " + row);
            check(
                    sink.vertical() < -0.07 && sink.vertical() > -0.1,
                    label + ": sinking is not the 1.7/1.8 rate: " + row);
        }
    }

    /** A 13 x 13 pool five deep around the player, put {@code lift} blocks above its floor. */
    private static void pool(final MinecraftServer server, final int lift) {
        final ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        final var level = player.level();
        if (lift == 0) {
            poolBase = BlockPos.containing(player.position());
        }
        final BlockPos base = poolBase;
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                for (int y = 0; y < 5; y++) {
                    level.setBlockAndUpdate(base.offset(x, y, z), Blocks.WATER.defaultBlockState());
                }
            }
        }
        player.getFoodData().setFoodLevel(20);
        player.connection.teleport(
                base.getX() + 0.5, base.getY() + lift, base.getZ() + 0.5, player.getYRot(), 0.0F);
    }

    private static Sample sampleClient(final ClientGameTestContext context) {
        return context.computeOnClient(
                client -> {
                    final var player = client.player;
                    final var movement = player.getDeltaMovement();
                    return new Sample(
                            player.isSwimming(),
                            player.getPose().name(),
                            player.getEyeHeight(),
                            player.getBbHeight(),
                            client.gameRenderer.mainCamera().position().y - player.getY(),
                            Math.hypot(movement.x, movement.z),
                            movement.y);
                });
    }

    private static Sample sampleServer(final MinecraftServer server) {
        final ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        return new Sample(
                player.isSwimming(),
                player.getPose().name(),
                player.getEyeHeight(),
                player.getBbHeight(),
                0,
                0,
                0);
    }

    private static void command(final MinecraftServer server, final String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
