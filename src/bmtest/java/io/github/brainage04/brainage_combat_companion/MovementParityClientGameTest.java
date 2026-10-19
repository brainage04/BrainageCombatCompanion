package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.brainage04.fabricmoddingconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.phys.Vec3;

/** Observes the actual movement tick, including modern and cleared-agreement controls. */
@SuppressWarnings("UnstableApiUsage")
public final class MovementParityClientGameTest implements FabricClientGameTest {
    private static final Vec3[] INPUTS = {
        new Vec3(0.004, 0.004, 0.004),
        new Vec3(-0.004, -0.004, -0.004),
        new Vec3(0.005, 0.005, 0.005),
        new Vec3(-0.005, -0.005, -0.005),
        new Vec3(0.0025, 0.004, 0.0025),
        new Vec3(0.004, -0.004, 0.0)
    };

    @Override
    public void runTest(ClientGameTestContext context) {
        var fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy motion cutoff",
                server -> {
                    server.runOnServer(fixture::openMatch);
                    var evidence =
                            context.computeOnClient(
                                    client ->
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-motion-cutoff.jsonl"));
                    try (var trace =
                            new PrintWriter(java.nio.file.Files.newBufferedWriter(evidence))) {
                        String selected = System.getProperty("cp55.movement.case", "all");
                        for (int mode : new int[] {1, 2, 0, -1}) {
                            String name =
                                    mode == 1
                                            ? "1.8"
                                            : mode == 2 ? "1.7" : mode == 0 ? "26.2" : "unknown";
                            if (mode >= 0) {
                                server.runOnServer(
                                        mc ->
                                                mc.getCommands()
                                                        .performPrefixedCommand(
                                                                mc.createCommandSourceStack(),
                                                                "gamerule brainage_minigames:combat_mode "
                                                                        + mode));
                                context.waitFor(
                                        client -> CombatCompanion.POLICY.mode().equals(name));
                            } else {
                                context.runOnClient(client -> CombatCompanion.POLICY.reset());
                            }
                            if (!selected.equals("cutoff")) {
                                observeSneakOnset(context, trace, name, mode == 1 || mode == 2);
                            }
                            if (selected.equals("sneak")) continue;
                            for (Vec3 input : INPUTS) {
                                context.runOnClient(
                                        client -> {
                                            MotionCutoffCapture.movement = null;
                                            client.player.setDeltaMovement(input);
                                            MotionCutoffCapture.armed = true;
                                        });
                                context.waitTick();
                                Vec3 observed =
                                        context.computeOnClient(
                                                client -> MotionCutoffCapture.movement);
                                Vec3 expected = expected(input, mode == 1 || mode == 2);
                                var row = new JsonObject();
                                row.addProperty("mode", name);
                                row.add("input", vector(input));
                                row.add("expected", vector(expected));
                                row.add("observed", observed == null ? null : vector(observed));
                                trace.println(row);
                                trace.flush();
                                if (!expected.equals(observed)) {
                                    throw new AssertionError(
                                            "Historical movement cutoff differs: " + row);
                                }
                            }
                        }
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        MotionCutoffCapture.armed = false;
                        MotionCutoffCapture.sneakArmed = false;
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }

    /** Observes the first real entity movement tick, not an earlier loading-screen client tick. */
    private static void observeSneakOnset(
            ClientGameTestContext context, PrintWriter trace, String mode, boolean legacy) {
        context.runOnClient(
                client -> {
                    client.player.closeContainer();
                    client.gui.setScreen(null);
                });
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitFor(
                client ->
                        !client.player.input.keyPresses.shift()
                                && !client.player.input.keyPresses.forward()
                                && !client.player.isCrouching());
        context.runOnClient(
                client -> {
                    MotionCutoffCapture.sneakForward = null;
                    MotionCutoffCapture.sneakArmed = true;
                });
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitFor(client -> MotionCutoffCapture.sneakForward != null);
        float observed = context.computeOnClient(client -> MotionCutoffCapture.sneakForward);
        float expected = legacy ? 0.98F * 0.3F : 0.98F;
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keyShift);
        var row = new JsonObject();
        row.addProperty("event", "sneak_onset");
        row.addProperty("mode", mode);
        row.addProperty("expected", expected);
        row.addProperty("observed", observed);
        trace.println(row);
        trace.flush();
        if (Float.floatToIntBits(expected) != Float.floatToIntBits(observed)) {
            throw new AssertionError("Historical sneak onset differs: " + row);
        }
        context.waitTicks(2);
    }

    private static Vec3 expected(Vec3 input, boolean legacy) {
        if (legacy) {
            return new Vec3(
                    Math.abs(input.x) < 0.005 ? 0 : input.x,
                    Math.abs(input.y) < 0.005 ? 0 : input.y,
                    Math.abs(input.z) < 0.005 ? 0 : input.z);
        }
        boolean horizontal = input.horizontalDistanceSqr() < 9.0E-6;
        return new Vec3(
                horizontal ? 0 : input.x,
                Math.abs(input.y) < 0.003 ? 0 : input.y,
                horizontal ? 0 : input.z);
    }

    private static JsonArray vector(Vec3 vector) {
        var values = new JsonArray();
        values.add(vector.x);
        values.add(vector.y);
        values.add(vector.z);
        return values;
    }
}
