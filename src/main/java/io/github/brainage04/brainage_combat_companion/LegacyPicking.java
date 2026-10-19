package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Historical entity selection, retaining the world's actual block collision shapes. */
public final class LegacyPicking {
    private LegacyPicking() {}

    public static HitResult pick(
            LocalPlayer player, Entity camera, float partial, boolean style17) {
        boolean creative = player.isCreative();
        double blockRange = creative ? 5.0 : 4.5;
        double entityRange = creative ? 6.0 : style17 ? 3.0 : blockRange;
        Vec3 from = camera.getEyePosition(partial);
        Vec3 direction = look(camera, partial, style17);
        Vec3 blockDisplacement = direction.scale(blockRange);
        Vec3 blockEnd = from.add(blockDisplacement);
        var block =
                camera.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        blockEnd,
                                        ClipContext.Block.OUTLINE,
                                        ClipContext.Fluid.NONE,
                                        camera));
        boolean hasBlock = block.getType() == HitResult.Type.BLOCK;
        double blockDistance = hasBlock ? distance(from, block.getLocation()) : entityRange;
        double closest = blockDistance;
        Entity selected = null;
        Vec3 intersection = null;
        Vec3 displacement =
                entityRange == blockRange ? blockDisplacement : direction.scale(entityRange);
        Vec3 to = entityRange == blockRange ? blockEnd : from.add(displacement);
        AABB scan = camera.getBoundingBox().expandTowards(displacement).inflate(1.0);
        for (Entity candidate :
                camera.level().getEntities(camera, scan, EntitySelector.CAN_BE_PICKED)) {
            double border = Math.max((double) 0.1F, candidate.getPickRadius());
            AABB box = candidate.getBoundingBox().inflate(border);
            Vec3 point = clip(box, from, to);
            if (inside(box, from)) {
                if (closest >= 0.0) {
                    selected = candidate;
                    intersection = point == null ? from : point;
                    closest = 0.0;
                }
            } else if (point != null) {
                double candidateDistance = distance(from, point);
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
        if (selected != null && !style17 && !creative && distance(from, intersection) > 3.0) {
            return BlockHitResult.miss(
                    intersection,
                    Direction.getApproximateNearest(direction.x, direction.y, direction.z),
                    BlockPos.containing(intersection));
        }
        return selected != null && (closest < blockDistance || !hasBlock)
                ? new EntityHitResult(selected, intersection)
                : block;
    }

    private static Vec3 look(Entity camera, float partial, boolean style17) {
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
        float yawCos = LegacyMath.cos(-yaw * 0.017453292F - (float) Math.PI);
        float yawSin = LegacyMath.sin(-yaw * 0.017453292F - (float) Math.PI);
        float pitchCos = -LegacyMath.cos(-pitch * 0.017453292F);
        float pitchSin = LegacyMath.sin(-pitch * 0.017453292F);
        return new Vec3(yawSin * pitchCos, pitchSin, yawCos * pitchCos);
    }

    static double distance(Vec3 from, Vec3 to) {
        return (float) Math.sqrt(from.distanceToSqr(to));
    }

    static boolean inside(AABB box, Vec3 point) {
        return point.x > box.minX
                && point.x < box.maxX
                && point.y > box.minY
                && point.y < box.maxY
                && point.z > box.minZ
                && point.z < box.maxZ;
    }

    /** Six-plane clipping with the historical epsilon, face ordering and inclusive edge bounds. */
    static Vec3 clip(AABB box, Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double best = Double.POSITIVE_INFINITY;
        double bestX = 0, bestY = 0, bestZ = 0;
        boolean found = false;
        for (int plane = 0; plane < 6; plane++) {
            int axis = plane / 2;
            double delta = axis == 0 ? dx : axis == 1 ? dy : dz;
            if (delta * delta < 1.0000000116860974E-7) continue;
            double start = axis == 0 ? from.x : axis == 1 ? from.y : from.z;
            double bound =
                    switch (plane) {
                        case 0 -> box.minX;
                        case 1 -> box.maxX;
                        case 2 -> box.minY;
                        case 3 -> box.maxY;
                        case 4 -> box.minZ;
                        default -> box.maxZ;
                    };
            double amount = (bound - start) / delta;
            if (amount < 0.0 || amount > 1.0) continue;
            double x = from.x + dx * amount;
            double y = from.y + dy * amount;
            double z = from.z + dz * amount;
            if (axis != 0 && (x < box.minX || x > box.maxX)
                    || axis != 1 && (y < box.minY || y > box.maxY)
                    || axis != 2 && (z < box.minZ || z > box.maxZ)) continue;
            double px = x - from.x, py = y - from.y, pz = z - from.z;
            double squared = px * px + py * py + pz * pz;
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
