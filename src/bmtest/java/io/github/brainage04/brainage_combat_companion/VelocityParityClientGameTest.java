package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatVelocityPayload;
import io.github.brainage04.fabricmoddingconventions.ClientGameTestServers;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;

/** Exercises real server send interception, wire codecs and the client's applied motion. */
@SuppressWarnings("UnstableApiUsage")
public final class VelocityParityClientGameTest implements FabricClientGameTest {
    private static final Vec3[] INPUTS = {
        new Vec3(0.0, 0.4, 0.5),
        new Vec3(-0.0001249, 0.000125, -0.000125),
        new Vec3(0.123456789, -0.987654321, 0.999999999),
        new Vec3(0.4, 0.5, -0.4)
    };

    @Override
    public void runTest(ClientGameTestContext context) {
        var fixture = new BmClientGameTest();
        var properties = CosmeticOnlyClientGameTest.localServerProperties();
        ClientGameTestServers.withDedicatedServer(
                context,
                properties,
                "Legacy velocity transport",
                server -> {
                    server.runOnServer(fixture::openMatch);
                    Vec3 origin =
                            server.computeOnServer(
                                    mc -> mc.getPlayerList().getPlayers().getFirst().position());
                    var evidence =
                            context.computeOnClient(
                                    client ->
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-velocity.jsonl"));
                    try (var trace =
                            new PrintWriter(java.nio.file.Files.newBufferedWriter(evidence))) {
                        for (int mode : new int[] {1, 2, 0}) {
                            server.runOnServer(
                                    mc ->
                                            mc.getCommands()
                                                    .performPrefixedCommand(
                                                            mc.createCommandSourceStack(),
                                                            "gamerule brainage_minigames:combat_mode "
                                                                    + mode));
                            String name = mode == 1 ? "1.8" : mode == 2 ? "1.7" : "26.2";
                            context.waitFor(client -> CombatCompanion.POLICY.mode().equals(name));
                            for (Vec3 input : INPUTS) {
                                reset(context, server, origin);
                                context.runOnClient(client -> VelocityMotionCapture.arm());
                                server.runOnServer(
                                        mc -> {
                                            var player = mc.getPlayerList().getPlayers().getFirst();
                                            player.connection.send(
                                                    new ClientboundSetEntityMotionPacket(
                                                            player.getId(), input));
                                        });
                                context.waitFor(client -> VelocityMotionCapture.movement != null);
                                Vec3 observed =
                                        context.computeOnClient(
                                                client -> VelocityMotionCapture.movement);
                                Vec3 expected = mode == 0 ? nativeCodec(input) : historical(input);
                                var row = new JsonObject();
                                row.addProperty("mode", name);
                                row.add("input", vector(input));
                                row.add("expected", vector(expected));
                                row.add("observed", vector(observed));
                                trace.println(row);
                                trace.flush();
                                check(
                                        expected.equals(observed),
                                        "Historical signed-short velocity was not applied exactly: "
                                                + row);
                                server.runOnServer(mc -> fixture.checkVanillaMotion(input));
                            }
                            reset(context, server, origin);
                            context.runOnClient(client -> VelocityMotionCapture.arm());
                            server.runOnServer(
                                    mc -> {
                                        var player = mc.getPlayerList().getPlayers().getFirst();
                                        player.connection.send(
                                                new ClientboundCustomPayloadPacket(
                                                        new CombatVelocityPayload(
                                                                mode == 0
                                                                        ? CombatProtocol.VERSION
                                                                        : CombatProtocol.VERSION
                                                                                + 1,
                                                                player.getId(),
                                                                (short) 1600,
                                                                (short) 3200,
                                                                (short) 4000)));
                                    });
                            context.waitTicks(3);
                            context.runOnClient(
                                    client ->
                                            check(
                                                    VelocityMotionCapture.movement == null,
                                                    "Motion payload bypassed mode/version permission"));
                        }
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }

    private static void reset(
            ClientGameTestContext context, TestDedicatedServerContext server, Vec3 origin) {
        server.runOnServer(
                mc -> {
                    var player = mc.getPlayerList().getPlayers().getFirst();
                    player.teleportTo(origin.x, origin.y, origin.z);
                    player.setDeltaMovement(Vec3.ZERO);
                    player.connection.send(
                            new ClientboundSetEntityMotionPacket(player.getId(), Vec3.ZERO));
                });
        context.waitTicks(4);
    }

    private static Vec3 nativeCodec(Vec3 movement) {
        var buffer = Unpooled.buffer();
        try {
            ClientboundSetEntityMotionPacket.STREAM_CODEC.encode(
                    buffer, new ClientboundSetEntityMotionPacket(1, movement));
            return ClientboundSetEntityMotionPacket.STREAM_CODEC.decode(buffer).movement();
        } finally {
            buffer.release();
        }
    }

    private static Vec3 historical(Vec3 movement) {
        return new Vec3(shortValue(movement.x), shortValue(movement.y), shortValue(movement.z));
    }

    private static double shortValue(double value) {
        return (int) (Math.clamp(value, -3.9, 3.9) * 8000.0) / 8000.0;
    }

    private static JsonArray vector(Vec3 movement) {
        var values = new JsonArray();
        values.add(movement.x);
        values.add(movement.y);
        values.add(movement.z);
        return values;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
