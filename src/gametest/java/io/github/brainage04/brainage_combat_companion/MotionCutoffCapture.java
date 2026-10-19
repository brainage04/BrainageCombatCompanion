package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Test-only observation after the real aiStep cutoff and before travel. */
public final class MotionCutoffCapture {
    public static boolean armed;
    public static Vec3 movement;
    public static boolean sneakArmed;
    public static Float sneakForward;

    private MotionCutoffCapture() {}

    public static void capture(LivingEntity entity) {
        if (!armed || entity != Minecraft.getInstance().player) return;
        movement = entity.getDeltaMovement();
        armed = false;
    }

    public static void captureInput(LivingEntity entity) {
        if (!sneakArmed || entity != Minecraft.getInstance().player) return;
        LocalPlayer player = (LocalPlayer) entity;
        if (!player.input.keyPresses.forward() || !player.input.keyPresses.shift()) return;
        sneakForward = player.zza;
        sneakArmed = false;
    }
}
