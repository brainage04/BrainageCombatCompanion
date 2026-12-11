package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class VelocityMotionCapture {
    public static Vec3 movement;
    private static boolean armed;

    private VelocityMotionCapture() {}

    public static void arm() {
        movement = null;
        armed = true;
    }

    public static void received(final Entity entity, final Vec3 value) {
        if (!armed || entity != Minecraft.getInstance().player) {
            return;
        }
        movement = value;
        armed = false;
    }
}
