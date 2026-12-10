package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** 1.7 and 1.8 water movement for the local player of a match without modern swimming. */
public final class LegacyWater {
    /** Per-tick sink after the vertical drag, the same in 1.7.10 and 1.8.9. */
    public static final double SINK = 0.02;

    private LegacyWater() {}

    public static boolean applies(final LivingEntity entity) {
        return entity instanceof LocalPlayer && CombatCompanion.POLICY.legacySwimming();
    }

    /** {@code motionY -= 0.02}: the vertical drag was already applied by the caller. */
    public static Vec3 sink(final Vec3 movement) {
        return new Vec3(movement.x, movement.y - SINK, movement.z);
    }
}
