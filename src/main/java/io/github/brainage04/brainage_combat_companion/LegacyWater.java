package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class LegacyWater {
    public static final double SINK = 0.02;

    private LegacyWater() {}

    public static boolean applies(final LivingEntity entity) {
        return entity instanceof LocalPlayer && CombatCompanion.POLICY.legacySwimming();
    }

    public static Vec3 sink(final Vec3 movement) {
        return new Vec3(movement.x, movement.y - SINK, movement.z);
    }
}
