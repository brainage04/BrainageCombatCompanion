package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.brainage04.brainage_combat_companion.testmixin.LivingPushAccessMixin;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Observes real input shaping, movement application and jumping; modern rows are base controls. */
@SuppressWarnings("UnstableApiUsage")
public final class PhysicsParityClientGameTest implements FabricClientGameTest {
    private static final float[] YAWS = {0.0F, 45.0F, 90.0F, -123.456F};
    private static final Vec3[] INPUTS = {
        new Vec3(0.0, 0.0, 0.98F), new Vec3(0.98F, 0.0, 0.98F),
        new Vec3(-0.29400003F, 0.0, 0.29400003F), new Vec3(0.0, 0.0, -0.19600001F)
    };

    @Override
    public void runTest(final ClientGameTestContext context) {
        final var fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy movement precision",
                server -> {
                    server.runOnServer(fixture::openMatch);
                    final var evidence =
                            context.computeOnClient(
                                    client ->
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-physics.jsonl"));
                    int differences = 0;
                    try (var trace =
                            new PrintWriter(java.nio.file.Files.newBufferedWriter(evidence))) {
                        for (int mode : new int[] {1, 2, 0, -1}) {
                            final String name =
                                    mode == 1
                                            ? "1.8"
                                            : mode == 2 ? "1.7" : mode == 0 ? "26.3" : "unknown";
                            final boolean legacy = mode == 1 || mode == 2;
                            if (mode >= 0) {
                                server.runOnServer(mc -> fixture.reopenForMode(mc, mode));
                                context.waitFor(
                                        client -> CombatCompanion.POLICY.mode().equals(name));
                            } else {
                                context.runOnClient(client -> CombatCompanion.POLICY.reset());
                            }
                            context.runOnClient(client -> client.player.closeContainer());
                            context.waitFor(
                                    client ->
                                            client.gui.screen() == null
                                                    && client.getCameraEntity() == client.player);
                            for (int input = 0; input < 4; input++) {
                                if (!observeInput(context, trace, name, legacy, input)) {
                                    differences++;
                                }
                            }
                            for (int sample = 0; sample < YAWS.length; sample++) {
                                final int index = sample;
                                final var row =
                                        context.computeOnClient(
                                                client -> {
                                                    final var player = client.player;
                                                    player.setDeltaMovement(Vec3.ZERO);
                                                    player.setYRot(YAWS[index]);
                                                    player.moveRelative(0.1F, INPUTS[index]);
                                                    return observation(
                                                            name,
                                                            "relative-" + index,
                                                            legacy,
                                                            historicalInput(
                                                                    INPUTS[index],
                                                                    0.1F,
                                                                    YAWS[index]),
                                                            player.getDeltaMovement());
                                                });
                                if (!record(trace, row)) {
                                    differences++;
                                }
                            }
                            final BlockPos floor =
                                    context.computeOnClient(
                                            client -> client.player.blockPosition().above(16));
                            for (boolean ice : new boolean[] {false, true}) {
                                server.runOnServer(
                                        mc -> {
                                            for (int x = -2; x <= 2; x++) {
                                                for (int z = -2; z <= 2; z++) {
                                                    mc.overworld()
                                                            .setBlockAndUpdate(
                                                                    floor.offset(x, 0, z),
                                                                    (ice
                                                                                    ? Blocks.ICE
                                                                                    : Blocks.STONE)
                                                                            .defaultBlockState());
                                                }
                                            }
                                        });
                                context.waitFor(
                                        client ->
                                                client.level
                                                        .getBlockState(floor)
                                                        .is(ice ? Blocks.ICE : Blocks.STONE));
                                final var row =
                                        context.computeOnClient(
                                                client -> {
                                                    final var player = client.player;
                                                    player.stopUsingItem();
                                                    player.setSprinting(false);
                                                    player.setSpeed(0.1F);
                                                    player.setYRot(45.0F);
                                                    player.setPos(
                                                            floor.getX() + 0.5,
                                                            floor.getY() + 1.0,
                                                            floor.getZ() + 0.5);
                                                    player.setOnGround(true);
                                                    player.setDeltaMovement(Vec3.ZERO);
                                                    player.travel(new Vec3(0.98F, 0.0, 0.98F));
                                                    final float friction =
                                                            (ice ? 0.98F : 0.6F) * 0.91F;
                                                    final float acceleration =
                                                            0.1F
                                                                    * (0.16277136F
                                                                            / (friction * friction
                                                                                    * friction));
                                                    final Vec3 beforeDrag =
                                                            historicalInput(
                                                                    new Vec3(0.98F, 0.0, 0.98F),
                                                                    acceleration,
                                                                    45.0F);
                                                    final Vec3 expected =
                                                            new Vec3(
                                                                    beforeDrag.x * friction,
                                                                    -0.08 * (double) 0.98F,
                                                                    beforeDrag.z * friction);
                                                    return observation(
                                                            name,
                                                            ice ? "ice-ground" : "stone-ground",
                                                            legacy,
                                                            expected,
                                                            player.getDeltaMovement());
                                                });
                                if (!record(trace, row)) {
                                    differences++;
                                }
                            }
                            context.getInput().releaseKey(options -> options.keyUp);
                            context.getInput().releaseKey(options -> options.keyLeft);
                            context.getInput().releaseKey(options -> options.keyShift);
                            context.waitTicks(8);
                            context.getInput().holdKey(options -> options.keyUp);
                            context.waitFor(client -> client.player.input.keyPresses.forward());
                            for (boolean primedSprint : new boolean[] {false, true}) {
                                final var row =
                                        context.computeOnClient(
                                                client -> {
                                                    final var player = client.player;
                                                    player.stopUsingItem();
                                                    player.setSprinting(primedSprint);
                                                    player.setOnGround(true);
                                                    player.setDeltaMovement(Vec3.ZERO);
                                                    player.aiStep();
                                                    if (player.isSprinting() != primedSprint) {
                                                        throw new AssertionError(
                                                                "Air-speed fixture did not retain its primed sprint state");
                                                    }
                                                    player.setSprinting(!primedSprint);
                                                    player.setYRot(0.0F);
                                                    player.setOnGround(false);
                                                    player.setDeltaMovement(Vec3.ZERO);
                                                    player.travel(new Vec3(0.0, 0.0, 0.98F));
                                                    final float speed =
                                                            primedSprint
                                                                    ? (float)
                                                                            ((double) 0.02F
                                                                                    + (double) 0.02F
                                                                                            * 0.3)
                                                                    : 0.02F;
                                                    final Vec3 beforeDrag =
                                                            historicalInput(
                                                                    new Vec3(0.0, 0.0, 0.98F),
                                                                    speed,
                                                                    0.0F);
                                                    return observation(
                                                            name,
                                                            primedSprint
                                                                    ? "air-sprint-stopped"
                                                                    : "air-sprint-started",
                                                            legacy,
                                                            new Vec3(
                                                                    beforeDrag.x * 0.91F,
                                                                    -0.08 * (double) 0.98F,
                                                                    beforeDrag.z * 0.91F),
                                                            player.getDeltaMovement());
                                                });
                                if (!record(trace, row)) {
                                    differences++;
                                }
                            }
                            for (int sample = 0; sample < YAWS.length; sample++) {
                                final int index = sample;
                                final var row =
                                        context.computeOnClient(
                                                client -> {
                                                    final var player = client.player;
                                                    player.removeEffect(MobEffects.JUMP_BOOST);
                                                    if (index == 3) {
                                                        player.addEffect(
                                                                new MobEffectInstance(
                                                                        MobEffects.JUMP_BOOST,
                                                                        100,
                                                                        0));
                                                    }
                                                    player.setYRot(YAWS[index]);
                                                    player.setSprinting(index != 0);
                                                    player.setDeltaMovement(
                                                            new Vec3(
                                                                    0.1,
                                                                    index == 2 ? 0.8 : 0.0,
                                                                    0.2));
                                                    player.jumpFromGround();
                                                    double x = 0.1, z = 0.2;
                                                    if (index != 0) {
                                                        final float angle =
                                                                YAWS[index] * 0.017453292F;
                                                        x -=
                                                                (double)
                                                                        (LegacyMath.sin(angle)
                                                                                * 0.2F);
                                                        z +=
                                                                (double)
                                                                        (LegacyMath.cos(angle)
                                                                                * 0.2F);
                                                    }
                                                    final double y =
                                                            (double) 0.42F
                                                                    + (index == 3
                                                                            ? (double) 0.1F
                                                                            : 0.0);
                                                    final Vec3 observed = player.getDeltaMovement();
                                                    player.removeEffect(MobEffects.JUMP_BOOST);
                                                    player.setSprinting(false);
                                                    return observation(
                                                            name,
                                                            "jump-" + index,
                                                            legacy,
                                                            new Vec3(x, y, z),
                                                            observed);
                                                });
                                if (!record(trace, row)) {
                                    differences++;
                                }
                            }
                            for (int direction = 0; direction < 2; direction++) {
                                final boolean incoming = direction == 1;
                                final var row =
                                        context.computeOnClient(
                                                client -> {
                                                    final var player = client.player;
                                                    final var other =
                                                            client.level.players().stream()
                                                                    .filter(
                                                                            candidate ->
                                                                                    candidate
                                                                                            != player)
                                                                    .findFirst()
                                                                    .orElseThrow();
                                                    final Vec3 previous = other.position();
                                                    final Vec3 previousMotion =
                                                            other.getDeltaMovement();
                                                    try {
                                                        player.setDeltaMovement(Vec3.ZERO);
                                                        other.setPos(
                                                                player.getX(),
                                                                player.getY(),
                                                                player.getZ() + 0.3);
                                                        other.setDeltaMovement(Vec3.ZERO);
                                                        ((LivingPushAccessMixin)
                                                                        (incoming ? other : player))
                                                                .companion$pushEntities();
                                                        return observation(
                                                                name,
                                                                incoming
                                                                        ? "incoming-push"
                                                                        : "own-push",
                                                                legacy,
                                                                Vec3.ZERO,
                                                                player.getDeltaMovement());
                                                    } finally {
                                                        other.setPos(previous);
                                                        other.setDeltaMovement(previousMotion);
                                                    }
                                                });
                                if (!record(trace, row)) {
                                    differences++;
                                }
                            }
                        }
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        context.getInput().releaseKey(options -> options.keyUp);
                        context.getInput().releaseKey(options -> options.keyLeft);
                        context.getInput().releaseKey(options -> options.keyShift);
                        server.runOnServer(fixture::closeMatch);
                    }
                    if (differences != 0) {
                        throw new AssertionError(
                                "Historical local movement differs: "
                                        + differences
                                        + " observations");
                    }
                });
    }

    private static boolean observeInput(
            final ClientGameTestContext context,
            final PrintWriter trace,
            final String mode,
            final boolean legacy,
            final int sample) {
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keyLeft);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitFor(client -> !client.player.isMovingSlowly());
        context.getInput().holdKey(options -> options.keyUp);
        if (sample >= 1) {
            context.getInput().holdKey(options -> options.keyLeft);
        }
        if (sample >= 2) {
            context.getInput().holdKey(options -> options.keyShift);
        }
        final var row =
                context.computeOnClient(
                        client -> {
                            final LocalPlayer player = client.player;
                            if (sample == 3) {
                                player.setItemInHand(
                                        InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
                                player.startUsingItem(InteractionHand.MAIN_HAND);
                            }
                            player.input.tick();
                            player.applyInput();
                            float x = sample >= 1 ? 1.0F : 0.0F, z = 1.0F;
                            if (sample >= 2) {
                                x = (float) ((double) x * 0.3);
                                z = (float) ((double) z * 0.3);
                            }
                            if (sample == 3) {
                                x *= 0.2F;
                                z *= 0.2F;
                            }
                            x *= 0.98F;
                            z *= 0.98F;
                            final Vec3 observed = new Vec3(player.xxa, 0.0, player.zza);
                            player.stopUsingItem();
                            return observation(
                                    mode, "input-" + sample, legacy, new Vec3(x, 0.0, z), observed);
                        });
        return record(trace, row);
    }

    private static Vec3 historicalInput(final Vec3 input, final float speed, final float yaw) {
        float strafe = (float) input.x, forward = (float) input.z;
        final float squared = strafe * strafe + forward * forward;
        if (squared < 1.0E-4F) {
            return Vec3.ZERO;
        }
        float length = (float) Math.sqrt(squared);
        if (length < 1.0F) {
            length = 1.0F;
        }
        final float scale = speed / length;
        strafe *= scale;
        forward *= scale;
        final float angle = yaw * (float) Math.PI / 180.0F;
        final float sin = LegacyMath.sin(angle), cos = LegacyMath.cos(angle);
        return new Vec3(
                (double) (strafe * cos - forward * sin),
                0.0,
                (double) (forward * cos + strafe * sin));
    }

    private static JsonObject observation(
            final String mode,
            final String name,
            final boolean legacy,
            final Vec3 expected,
            final Vec3 observed) {
        final var row = new JsonObject();
        row.addProperty("mode", mode);
        row.addProperty("case", name);
        row.addProperty("legacyOracle", legacy);
        row.add("expectedLegacy", vector(expected));
        row.add("observed", vector(observed));
        if (legacy) {
            row.addProperty("matchesLegacy", expected.equals(observed));
        }
        return row;
    }

    private static boolean record(final PrintWriter trace, final JsonObject row) {
        trace.println(row);
        trace.flush();
        return !row.get("legacyOracle").getAsBoolean() || row.get("matchesLegacy").getAsBoolean();
    }

    private static JsonArray vector(final Vec3 movement) {
        final var result = new JsonArray();
        result.add(movement.x);
        result.add(movement.y);
        result.add(movement.z);
        return result;
    }
}
