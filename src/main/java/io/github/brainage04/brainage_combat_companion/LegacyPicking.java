package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Historical entity selection, retaining the world's actual block collision shapes. */
public final class LegacyPicking {
    private static final int BOX_PLANE_COUNT = 6;
    private static final int MIN_X_PLANE = 0;
    private static final int MAX_X_PLANE = 1;
    private static final int MIN_Y_PLANE = 2;
    private static final int MAX_Y_PLANE = 3;
    private static final int MIN_Z_PLANE = 4;
    private static final double MIN_AXIS_DELTA_SQR = 1.0000000116860974E-7;

    private LegacyPicking() {}

    public static HitResult pick(
            final LocalPlayer player,
            final Entity camera,
            final float partial,
            final boolean style17) {
        final boolean creative = player.isCreative();
        final double blockRange = creative ? 5.0 : 4.5;
        final double entityRange = creative ? 6.0 : style17 ? 3.0 : blockRange;
        final Vec3 from = camera.getEyePosition(partial);
        final Vec3 direction = look(camera, partial, style17);
        final Vec3 blockDisplacement = direction.scale(blockRange);
        final Vec3 blockEnd = from.add(blockDisplacement);
        final var block =
                camera.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        blockEnd,
                                        ClipContext.Block.OUTLINE,
                                        ClipContext.Fluid.NONE,
                                        camera));
        final boolean hasBlock = block.getType() == HitResult.Type.BLOCK;
        final double blockDistance = hasBlock ? distance(from, block.getLocation()) : entityRange;
        double closest = blockDistance;
        Entity selected = null;
        Vec3 intersection = null;
        final Vec3 displacement =
                entityRange == blockRange ? blockDisplacement : direction.scale(entityRange);
        final Vec3 to = entityRange == blockRange ? blockEnd : from.add(displacement);
        final AABB scan = camera.getBoundingBox().expandTowards(displacement).inflate(1.0);
        for (Entity candidate :
                camera.level().getEntities(camera, scan, EntitySelector.CAN_BE_PICKED)) {
            final double border = Math.max((double) 0.1F, candidate.getPickRadius());
            final AABB box = candidate.getBoundingBox().inflate(border);
            final Vec3 point = clip(box, from, to);
            if (inside(box, from)) {
                if (closest >= 0.0) {
                    selected = candidate;
                    intersection = point == null ? from : point;
                    closest = 0.0;
                }
            } else if (point != null) {
                final double candidateDistance = distance(from, point);
                if (candidateDistance < closest || closest == 0.0) {
                    if (candidate == camera.getVehicle()) {
                        if (closest == 0.0) {
                            selected = candidate;
                            intersection = point;
                        }
                    } else {
                        selected = candidate;
                        intersection = point;
                        closest = candidateDistance;
                    }
                }
            }
        }
        if (selected != null
                && !style17
                && !creative
                && distance(from, intersection) > Player.DEFAULT_ENTITY_INTERACTION_RANGE) {
            return BlockHitResult.miss(
                    intersection,
                    Direction.getApproximateNearest(direction.x, direction.y, direction.z),
                    BlockPos.containing(intersection));
        }
        return selected != null && (closest < blockDistance || !hasBlock)
                ? new EntityHitResult(selected, intersection)
                : block;
    }

    private static Vec3 look(final Entity camera, final float partial, final boolean style17) {
        float yaw = camera.getYRot();
        float oldYaw = camera.yRotO;
        if (!style17 && camera instanceof LivingEntity living) {
            yaw = living.yHeadRot;
            oldYaw = living.yHeadRotO;
        }
        float pitch = camera.getXRot();
        if (partial != 1.0F) {
            pitch = camera.xRotO + (pitch - camera.xRotO) * partial;
            yaw = oldYaw + (yaw - oldYaw) * partial;
        }
        final float yawCos = LegacyMath.cos(-yaw * 0.017453292F - (float) Math.PI);
        final float yawSin = LegacyMath.sin(-yaw * 0.017453292F - (float) Math.PI);
        final float pitchCos = -LegacyMath.cos(-pitch * 0.017453292F);
        final float pitchSin = LegacyMath.sin(-pitch * 0.017453292F);
        return new Vec3(yawSin * pitchCos, pitchSin, yawCos * pitchCos);
    }

    static double distance(final Vec3 from, final Vec3 to) {
        return (float) Math.sqrt(from.distanceToSqr(to));
    }

    static boolean inside(final AABB box, final Vec3 point) {
        return point.x > box.minX
                && point.x < box.maxX
                && point.y > box.minY
                && point.y < box.maxY
                && point.z > box.minZ
                && point.z < box.maxZ;
    }

    /** Six-plane clipping with the historical epsilon, face ordering and inclusive edge bounds. */
    static Vec3 clip(final AABB box, final Vec3 from, final Vec3 to) {
        final double dx = to.x - from.x;
        final double dy = to.y - from.y;
        final double dz = to.z - from.z;
        double best = Double.POSITIVE_INFINITY;
        double bestX = 0, bestY = 0, bestZ = 0;
        boolean found = false;
        for (int plane = 0; plane < BOX_PLANE_COUNT; plane++) {
            final int axis = plane / 2;
            final double delta = axis == 0 ? dx : axis == 1 ? dy : dz;
            if (delta * delta < MIN_AXIS_DELTA_SQR) {
                continue;
            }
            final double start = axis == 0 ? from.x : axis == 1 ? from.y : from.z;
            final double bound =
                    switch (plane) {
                        case MIN_X_PLANE -> box.minX;
                        case MAX_X_PLANE -> box.maxX;
                        case MIN_Y_PLANE -> box.minY;
                        case MAX_Y_PLANE -> box.maxY;
                        case MIN_Z_PLANE -> box.minZ;
                        default -> box.maxZ;
                    };
            final double amount = (bound - start) / delta;
            if (amount < 0.0 || amount > 1.0) {
                continue;
            }
            final double x = from.x + dx * amount;
            final double y = from.y + dy * amount;
            final double z = from.z + dz * amount;
            if (axis != 0 && (x < box.minX || x > box.maxX)
                    || axis != 1 && (y < box.minY || y > box.maxY)
                    || axis != 2 && (z < box.minZ || z > box.maxZ)) {
                continue;
            }
            final double px = x - from.x, py = y - from.y, pz = z - from.z;
            final double squared = px * px + py * py + pz * pz;
            if (!found || squared < best) {
                found = true;
                best = squared;
                bestX = x;
                bestY = y;
                bestZ = z;
            }
        }
        return found ? new Vec3(bestX, bestY, bestZ) : null;
    }
}
