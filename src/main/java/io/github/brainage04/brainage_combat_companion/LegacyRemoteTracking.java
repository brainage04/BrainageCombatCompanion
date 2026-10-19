package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.phys.Vec3;

/** Integer remote coordinates and three-tick interpolation from the historical client handlers. */
public final class LegacyRemoteTracking {
    private int serverX;
    private int serverY;
    private int serverZ;
    private int steps;
    private double targetX;
    private double targetY;
    private double targetZ;
    private double targetYaw;
    private double targetPitch;

    public interface Access {
        void companion$track(CombatTrackingPayload payload);

        void companion$nativeTracking();
    }

    public static void receive(CombatTrackingPayload payload) {
        var client = Minecraft.getInstance();
        if (!payload.valid() || !CombatCompanion.POLICY.legacy() || client.level == null) return;
        if (!CombatCompanion.POLICY.mode().equals(payload.mode() == 2 ? "1.7" : "1.8")) return;
        var entity = client.level.getEntity(payload.entityId());
        if (entity instanceof RemotePlayer remote && LegacySneakShape.enabled(remote))
            ((Access) remote).companion$track(payload);
    }

    public void apply(RemotePlayer player, CombatTrackingPayload payload) {
        int kind = payload.kind();
        if (kind == CombatTrackingPayload.VELOCITY) {
            player.setDeltaMovement(
                    new Vec3(payload.x() / 8000.0, payload.y() / 8000.0, payload.z() / 8000.0));
            return;
        }
        float yaw = payload.yaw() * 360 / 256.0F;
        if (kind == CombatTrackingPayload.HEAD) {
            player.setYHeadRot(yaw);
            return;
        }
        float pitch = payload.pitch() * 360 / 256.0F;
        if (kind == CombatTrackingPayload.INITIAL || kind == CombatTrackingPayload.TELEPORT) {
            serverX = payload.x();
            serverY = payload.y();
            serverZ = payload.z();
        } else if (kind == CombatTrackingPayload.POSITION
                || kind == CombatTrackingPayload.POSITION_ROTATION) {
            serverX += payload.x();
            serverY += payload.y();
            serverZ += payload.z();
        }
        double x = serverX / 32.0;
        double y = serverY / 32.0;
        double z = serverZ / 32.0;
        if (kind == CombatTrackingPayload.INITIAL) {
            steps = 0;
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
                y += 0.015625;
            } else if (Math.abs(player.getX() - x) < 0.03125
                    && Math.abs(player.getY() - y) < 0.015625
                    && Math.abs(player.getZ() - z) < 0.03125) {
                x = player.getX();
                y = player.getY();
                z = player.getZ();
            }
        } else if (kind == CombatTrackingPayload.POSITION) {
            yaw = player.getYRot();
            pitch = player.getXRot();
        }
        targetX = x;
        targetY = y;
        targetZ = z;
        targetYaw = yaw;
        targetPitch = pitch;
        steps = 3;
        if (payload.mode() == 1) player.setOnGround(payload.onGround());
    }

    public void tick(RemotePlayer player) {
        if (steps == 0) return;
        double x = player.getX() + (targetX - player.getX()) / steps;
        double y = player.getY() + (targetY - player.getY()) / steps;
        double z = player.getZ() + (targetZ - player.getZ()) / steps;
        double yaw = targetYaw - player.getYRot();
        while (yaw < -180.0) yaw += 360.0;
        while (yaw >= 180.0) yaw -= 360.0;
        player.setYRot((float) (player.getYRot() + yaw / steps) % 360.0F);
        player.setXRot(
                (float) (player.getXRot() + (targetPitch - player.getXRot()) / steps) % 360.0F);
        steps--;
        player.setPos(x, y, z);
    }
}
