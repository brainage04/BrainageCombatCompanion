package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** Historical movement rules shared by the two legacy clients. */
public final class LegacyMovement {
    private LegacyMovement() {}

    public static double cutoff(double component) {
        return Math.abs(component) < 0.005 ? 0.0 : component;
    }

    public static Vec2 input(LocalPlayer player) {
        var keys = player.input.keyPresses;
        float strafe = (keys.left() ? 1.0F : 0.0F) - (keys.right() ? 1.0F : 0.0F);
        float forward = (keys.forward() ? 1.0F : 0.0F) - (keys.backward() ? 1.0F : 0.0F);
        if (strafe == 0.0F && forward == 0.0F) return Vec2.ZERO;
        if (keys.shift()) {
            strafe = (float) ((double) strafe * 0.3);
            forward = (float) ((double) forward * 0.3);
        }
        if (player.isUsingItem() && !player.isPassenger()) {
            strafe *= 0.2F;
            forward *= 0.2F;
        }
        return new Vec2(strafe * 0.98F, forward * 0.98F);
    }

    public static void moveRelative(LocalPlayer player, float speed, Vec3 input) {
        float strafe = (float) input.x, forward = (float) input.z;
        float squared = strafe * strafe + forward * forward;
        if (squared < 1.0E-4F) return;
        float length = (float) Math.sqrt(squared);
        if (length < 1.0F) length = 1.0F;
        float scale = speed / length;
        strafe *= scale;
        forward *= scale;
        float angle = player.getYRot() * (float) Math.PI / 180.0F;
        float sin = LegacyMath.sin(angle), cos = LegacyMath.cos(angle);
        Vec3 movement = player.getDeltaMovement();
        player.setDeltaMovement(
                movement.x + (double) (strafe * cos - forward * sin),
                movement.y,
                movement.z + (double) (forward * cos + strafe * sin));
    }

    public static float groundSpeed(LocalPlayer player, float friction) {
        float drag = friction * 0.91F;
        return player.getSpeed() * (0.16277136F / (drag * drag * drag));
    }

    public static void jump(LocalPlayer player) {
        double power = (double) 0.42F;
        var boost = player.getEffect(MobEffects.JUMP_BOOST);
        if (boost != null) power += (double) ((float) (boost.getAmplifier() + 1) * 0.1F);
        Vec3 movement = player.getDeltaMovement();
        double x = movement.x, z = movement.z;
        if (player.isSprinting()) {
            float angle = player.getYRot() * 0.017453292F;
            x -= (double) (LegacyMath.sin(angle) * 0.2F);
            z += (double) (LegacyMath.cos(angle) * 0.2F);
        }
        player.setDeltaMovement(x, power, z);
        player.needsSync = true;
    }
}
