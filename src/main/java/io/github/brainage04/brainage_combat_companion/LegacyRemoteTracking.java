package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.phys.Vec3;

/** Integer remote coordinates and three-tick interpolation from the historical client handlers. */
public final class LegacyRemoteTracking {
    private static final double VELOCITY_SCALE = 8000.0;
    private static final int FULL_ROTATION_DEGREES = 360;
    private static final float BYTE_ANGLE_DIVISOR = 256.0F;
    private static final double FIXED_POINT_POSITION_SCALE = 32.0;
    private static final double TELEPORT_HALF_STEP = 0.015625;
    private static final double TELEPORT_FULL_STEP = 0.03125;
    private static final int INTERPOLATION_STEPS = 3;
    private static final double HALF_ROTATION_DEGREES = 180.0;
    private static final double FULL_ROTATION_DEGREES_DOUBLE = 360.0;
    private static final float FULL_ROTATION_DEGREES_FLOAT = 360.0F;

    private int serverX;
    private int serverY;
    private int serverZ;
    private int steps;
    private double targetX;
    private double targetY;
    private double targetZ;
    private double targetYaw;
    private double targetPitch;

    public interface TrackingExtension {
        void brainage_combat_companion$track(CombatTrackingPayload payload);

        void brainage_combat_companion$nativeTracking();
    }

    public static void receive(final CombatTrackingPayload payload) {
        final var client = Minecraft.getInstance();
        if (!payload.valid() || !CombatCompanion.POLICY.legacy() || client.level == null) {
            return;
        }
        if (!CombatCompanion.POLICY.mode().equals(payload.mode() == 2 ? "1.7" : "1.8")) {
            return;
        }
        final var entity = client.level.getEntity(payload.entityId());
        if (entity instanceof RemotePlayer remote && LegacySneakShape.enabled(remote)) {
            ((TrackingExtension) remote).brainage_combat_companion$track(payload);
        }
    }

    public void apply(final RemotePlayer player, final CombatTrackingPayload payload) {
        final int kind = payload.kind();
        if (kind == CombatTrackingPayload.VELOCITY) {
            player.setDeltaMovement(
                    new Vec3(
                            payload.x() / VELOCITY_SCALE,
                            payload.y() / VELOCITY_SCALE,
                            payload.z() / VELOCITY_SCALE));
            return;
        }
        float yaw = payload.yaw() * FULL_ROTATION_DEGREES / BYTE_ANGLE_DIVISOR;
        if (kind == CombatTrackingPayload.HEAD) {
            player.setYHeadRot(yaw);
            return;
        }
        float pitch = payload.pitch() * FULL_ROTATION_DEGREES / BYTE_ANGLE_DIVISOR;
        if (kind == CombatTrackingPayload.INITIAL || kind == CombatTrackingPayload.TELEPORT) {
            this.serverX = payload.x();
            this.serverY = payload.y();
            this.serverZ = payload.z();
        } else if (kind == CombatTrackingPayload.POSITION
                || kind == CombatTrackingPayload.POSITION_ROTATION) {
            this.serverX += payload.x();
            this.serverY += payload.y();
            this.serverZ += payload.z();
        }
        double x = this.serverX / FIXED_POINT_POSITION_SCALE;
        double y = this.serverY / FIXED_POINT_POSITION_SCALE;
        double z = this.serverZ / FIXED_POINT_POSITION_SCALE;
        if (kind == CombatTrackingPayload.INITIAL) {
            this.steps = 0;
            player.getInterpolation().cancel();
            player.snapTo(x, y, z, yaw, pitch);
            player.setYHeadRot(yaw);
            player.yBodyRot = yaw;
            player.setOnGround(false);
            player.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (kind == CombatTrackingPayload.TELEPORT) {
            if (payload.mode() == 2) {
                y += TELEPORT_HALF_STEP;
            } else if (Math.abs(player.getX() - x) < TELEPORT_FULL_STEP
                    && Math.abs(player.getY() - y) < TELEPORT_HALF_STEP
                    && Math.abs(player.getZ() - z) < TELEPORT_FULL_STEP) {
                x = player.getX();
                y = player.getY();
                z = player.getZ();
            }
        } else if (kind == CombatTrackingPayload.POSITION) {
            yaw = player.getYRot();
            pitch = player.getXRot();
        }
        this.targetX = x;
        this.targetY = y;
        this.targetZ = z;
        this.targetYaw = yaw;
        this.targetPitch = pitch;
        this.steps = INTERPOLATION_STEPS;
        if (payload.mode() == 1) {
            player.setOnGround(payload.onGround());
        }
    }

    public void tick(final RemotePlayer player) {
        if (this.steps == 0) {
            return;
        }
        final double x = player.getX() + (this.targetX - player.getX()) / this.steps;
        final double y = player.getY() + (this.targetY - player.getY()) / this.steps;
        final double z = player.getZ() + (this.targetZ - player.getZ()) / this.steps;
        double yaw = this.targetYaw - player.getYRot();
        while (yaw < -HALF_ROTATION_DEGREES) {
            yaw += FULL_ROTATION_DEGREES_DOUBLE;
        }
        while (yaw >= HALF_ROTATION_DEGREES) {
            yaw -= FULL_ROTATION_DEGREES_DOUBLE;
        }
        player.setYRot((float) (player.getYRot() + yaw / this.steps) % FULL_ROTATION_DEGREES_FLOAT);
        player.setXRot(
                (float) (player.getXRot() + (this.targetPitch - player.getXRot()) / this.steps)
                        % FULL_ROTATION_DEGREES_FLOAT);
        this.steps--;
        player.setPos(x, y, z);
    }
}
