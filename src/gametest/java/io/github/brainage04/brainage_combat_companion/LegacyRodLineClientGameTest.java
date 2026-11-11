package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import io.github.brainage04.brainage_combat_companion.testmixin.SwingFields;
import io.github.brainage04.brainage_combat_companion.testmixin.SwingStateAccessor;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Calls the actual renderer with fixed owner inputs, separately from projectile mechanics. */
@SuppressWarnings("UnstableApiUsage")
public final class LegacyRodLineClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Historical fishing line origins",
                server -> {
                    context.waitTicks(5);
                    context.runOnClient(this::observe);
                });
    }

    private void observe(Minecraft client) {
        var path = client.gameDirectory.toPath().resolve("legacy-rodline.jsonl");
        var originalView = client.options.getCameraType();
        var local = client.player;
        var originalPosition = local.position();
        double originalX = local.xo, originalY = local.yo, originalZ = local.zo;
        float yaw = local.getYRot(), oldYaw = local.yRotO;
        float pitch = local.getXRot(), oldPitch = local.xRotO;
        float body = local.yBodyRot, oldBody = local.yBodyRotO;
        var localSwing = (SwingFields) ((SwingStateAccessor) local).companion$swingState();
        float swing = localSwing.companion$current();
        var held = local.getMainHandItem();
        var originalPose = local.getPose();
        boolean originalShift = local.isShiftKeyDown();
        int differences = 0;
        try (var trace = new PrintWriter(Files.newBufferedWriter(path))) {
            var remote =
                    new RemotePlayer(
                            client.level,
                            new GameProfile(
                                    UUID.fromString("ad756db8-bb3f-42b9-b5c5-bab1280715fc"),
                                    "Rod55"));
            for (boolean old : new boolean[] {false, true}) {
                CombatCompanion.POLICY.reset();
                CombatCompanion.CONFIG.reset();
                CombatCompanion.CONFIG.toggle(Cosmetic.BOW_ROD_EAT);
                if (old) CombatCompanion.CONFIG.toggleStyle();
                for (Player owner : new Player[] {local, remote}) {
                    owner.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
                    owner.setPos(3.5, 100.0, -2.5);
                    owner.xo = 3.25;
                    owner.yo = 99.75;
                    owner.zo = -2.25;
                    owner.yRotO = -20;
                    owner.setYRot(70);
                    owner.xRotO = -15;
                    owner.setXRot(30);
                    owner.yBodyRotO = -10;
                    owner.yBodyRot = 50;
                    var hook = new FishingHook(owner, client.level, 0, 0);
                    var renderer =
                            (FishingHookRenderer)
                                    client.getEntityRenderDispatcher().getRenderer(hook);
                    for (boolean crouched : new boolean[] {false, true}) {
                        owner.setShiftKeyDown(crouched);
                        owner.setPose(crouched ? Pose.CROUCHING : Pose.STANDING);
                        for (boolean first : new boolean[] {true, false}) {
                            client.options.setCameraType(
                                    first ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
                            for (float partial : new float[] {0, 0.5F, 1}) {
                                for (float progress : new float[] {0, 0.5F}) {
                                    var fields =
                                            (SwingFields)
                                                    ((SwingStateAccessor) owner)
                                                            .companion$swingState();
                                    fields.companion$oldAnimation(progress);
                                    fields.companion$animation(progress);
                                    var state = renderer.createRenderState();
                                    renderer.extractRenderState(hook, state, partial);
                                    Vec3 actual =
                                            state.lineOriginOffset
                                                    .add(hook.getPosition(partial))
                                                    .add(0, 0.25, 0);
                                    Vec3 expected =
                                            reference(
                                                    owner,
                                                    partial,
                                                    progress,
                                                    old,
                                                    first && owner == local,
                                                    owner == local);
                                    var row = new JsonObject();
                                    row.addProperty("mode", old ? "1.7" : "1.8");
                                    row.addProperty("owner", owner == local ? "local" : "remote");
                                    row.addProperty("firstPerson", first);
                                    row.addProperty("crouching", crouched);
                                    row.addProperty("partial", partial);
                                    row.addProperty("swing", progress);
                                    row.add("expected", vector(expected));
                                    row.add("observed", vector(actual));
                                    boolean matches = actual.distanceToSqr(expected) < 1.0E-12;
                                    row.addProperty("matches", matches);
                                    if (!matches) differences++;
                                    trace.println(row);
                                }
                            }
                        }
                    }
                    hook.discard();
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            client.options.setCameraType(originalView);
            local.setPos(originalPosition);
            local.xo = originalX;
            local.yo = originalY;
            local.zo = originalZ;
            local.setYRot(yaw);
            local.yRotO = oldYaw;
            local.setXRot(pitch);
            local.xRotO = oldPitch;
            local.yBodyRot = body;
            local.yBodyRotO = oldBody;
            localSwing.companion$oldAnimation(swing);
            localSwing.companion$animation(swing);
            local.setItemInHand(InteractionHand.MAIN_HAND, held);
            local.setShiftKeyDown(originalShift);
            local.setPose(originalPose);
            CombatCompanion.CONFIG.reset();
            CombatCompanion.POLICY.reset();
        }
        if (differences != 0)
            throw new AssertionError("Historical rod line differs: " + differences);
    }

    private static Vec3 reference(
            Player owner,
            float partial,
            float progress,
            boolean old,
            boolean first,
            boolean local) {
        double x = owner.xo + (owner.getX() - owner.xo) * partial;
        double y = owner.yo + (owner.getY() - owner.yo) * partial;
        double z = owner.zo + (owner.getZ() - owner.zo) * partial;
        double eye =
                old && !local ? (double) 1.82F : (double) (owner.isShiftKeyDown() ? 1.54F : 1.62F);
        if (!first) {
            float angle =
                    (owner.yBodyRotO + (owner.yBodyRot - owner.yBodyRotO) * partial)
                            * (float) Math.PI
                            / 180.0F;
            return new Vec3(
                    x - cosine(angle) * 0.35 - sine(angle) * (old ? 0.85 : 0.8),
                    y + eye - 0.45 - (!old && owner.isShiftKeyDown() ? 0.1875 : 0.0),
                    z - sine(angle) * 0.35 + cosine(angle) * (old ? 0.85 : 0.8));
        }
        double[] offset = {old ? -0.5 : -0.36, 0.03, old ? 0.8 : 0.35};
        pitch(
                offset,
                -(owner.xRotO + (owner.getXRot() - owner.xRotO) * partial)
                        * (float) Math.PI
                        / 180.0F);
        yaw(
                offset,
                -(owner.yRotO + (owner.getYRot() - owner.yRotO) * partial)
                        * (float) Math.PI
                        / 180.0F);
        float phase = sine((float) Math.sqrt(progress) * (float) Math.PI);
        yaw(offset, phase * 0.5F);
        pitch(offset, -phase * 0.7F);
        return new Vec3(x + offset[0], y + eye + offset[1], z + offset[2]);
    }

    private static void pitch(double[] v, float angle) {
        double y = v[1] * cosine(angle) + v[2] * sine(angle);
        v[2] = v[2] * cosine(angle) - v[1] * sine(angle);
        v[1] = y;
    }

    private static void yaw(double[] v, float angle) {
        double x = v[0] * cosine(angle) + v[2] * sine(angle);
        v[2] = v[2] * cosine(angle) - v[0] * sine(angle);
        v[0] = x;
    }

    private static float sine(float angle) {
        return (float) Math.sin(((int) (angle * 10430.378F) & 65535) * Math.PI * 2 / 65536);
    }

    private static float cosine(float angle) {
        return (float)
                Math.sin(((int) (angle * 10430.378F + 16384.0F) & 65535) * Math.PI * 2 / 65536);
    }

    private static JsonArray vector(Vec3 value) {
        var result = new JsonArray();
        result.add(value.x);
        result.add(value.y);
        result.add(value.z);
        return result;
    }
}
