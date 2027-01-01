package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public final class LegacyMovement {
    private static final double MOTION_CUTOFF = 0.005;
    private static final double SNEAK_INPUT_SCALE = 0.3;
    private static final float ITEM_USE_INPUT_SCALE = 0.2F;
    private static final float INPUT_FRICTION = 0.98F;
    private static final float MIN_MOVE_INPUT_SQR = 1.0E-4F;
    private static final float GROUND_FRICTION_NUMERATOR = 0.16277136F;
    private static final float JUMP_BOOST_PER_LEVEL = 0.1F;
    private static final float SPRINT_JUMP_BOOST = 0.2F;

    private LegacyMovement() {}

    public static boolean vanillaSwim(final Entity entity) {
        return entity.isInWater()
                || entity.isSwimming()
                || entity.isVisuallyCrawling()
                || entity instanceof LivingEntity living && living.isFallFlying();
    }

    public static double cutoff(final double component) {
        return Math.abs(component) < MOTION_CUTOFF ? 0.0 : component;
    }

    public static Vec2 input(final LocalPlayer player) {
        final var keys = player.input.keyPresses;
        float strafe = (keys.left() ? 1.0F : 0.0F) - (keys.right() ? 1.0F : 0.0F);
        float forward = (keys.forward() ? 1.0F : 0.0F) - (keys.backward() ? 1.0F : 0.0F);
        if (strafe == 0.0F && forward == 0.0F) {
            return Vec2.ZERO;
        }
        if (keys.shift()) {
            strafe = (float) ((double) strafe * SNEAK_INPUT_SCALE);
            forward = (float) ((double) forward * SNEAK_INPUT_SCALE);
        }
        if (player.isUsingItem() && !player.isPassenger()) {
            strafe *= ITEM_USE_INPUT_SCALE;
            forward *= ITEM_USE_INPUT_SCALE;
        }
        return new Vec2(strafe * INPUT_FRICTION, forward * INPUT_FRICTION);
    }

    public static void moveRelative(final LocalPlayer player, final float speed, final Vec3 input) {
        float strafe = (float) input.x, forward = (float) input.z;
        final float squared = strafe * strafe + forward * forward;
        if (squared < MIN_MOVE_INPUT_SQR) {
            return;
        }
        float length = (float) Math.sqrt(squared);
        if (length < 1.0F) {
            length = 1.0F;
        }
        final float scale = speed / length;
        strafe *= scale;
        forward *= scale;
        final float angle = player.getYRot() * (float) Math.PI / 180.0F;
        final float sin = LegacyMath.sin(angle), cos = LegacyMath.cos(angle);
        final Vec3 movement = player.getDeltaMovement();
        player.setDeltaMovement(
                movement.x + (double) (strafe * cos - forward * sin),
                movement.y,
                movement.z + (double) (forward * cos + strafe * sin));
    }

    public static float groundSpeed(final LocalPlayer player, final float friction) {
        final float drag = friction * 0.91F;
        return player.getSpeed() * (GROUND_FRICTION_NUMERATOR / (drag * drag * drag));
    }

    public static void jump(final LocalPlayer player) {
        double power = (double) LivingEntity.BASE_JUMP_POWER;
        final var boost = player.getEffect(MobEffects.JUMP_BOOST);
        if (boost != null) {
            power += (double) ((float) (boost.getAmplifier() + 1) * JUMP_BOOST_PER_LEVEL);
        }
        final Vec3 movement = player.getDeltaMovement();
        double x = movement.x, z = movement.z;
        if (player.isSprinting()) {
            final float angle = player.getYRot() * 0.017453292F;
            x -= (double) (LegacyMath.sin(angle) * SPRINT_JUMP_BOOST);
            z += (double) (LegacyMath.cos(angle) * SPRINT_JUMP_BOOST);
        }
        player.setDeltaMovement(x, power, z);
        player.needsSync = true;
    }
}
