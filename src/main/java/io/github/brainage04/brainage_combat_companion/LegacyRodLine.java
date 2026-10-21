package io.github.brainage04.brainage_combat_companion;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Historical render-only line origins, separate from hook motion and physical eye metadata. */
public final class LegacyRodLine {
    private LegacyRodLine() {}

    public static Vec3 hand(
            Player owner,
            float swing,
            float partial,
            boolean style17,
            boolean firstPerson,
            boolean local) {
        double px = owner.xo + (owner.getX() - owner.xo) * partial;
        double py = owner.yo + (owner.getY() - owner.yo) * partial;
        double pz = owner.zo + (owner.getZ() - owner.zo) * partial;
        double eye =
                style17 && !local
                        ? (double) 1.82F
                        : style17 && LegacySneakEye.enabled(owner)
                                ? ((LegacySneakEye) owner).companion$eyeHeight(partial)
                                : (double) (owner.isShiftKeyDown() ? 1.54F : 1.62F);
        if (!firstPerson) {
            float angle =
                    (owner.yBodyRotO + (owner.yBodyRot - owner.yBodyRotO) * partial)
                            * (float) Math.PI
                            / 180.0F;
            double sine = LegacyMath.sin(angle), cosine = LegacyMath.cos(angle);
            double depth = style17 ? 0.85 : 0.8;
            return new Vec3(
                    px - cosine * 0.35 - sine * depth,
                    py + eye - 0.45 - (!style17 && owner.isShiftKeyDown() ? 0.1875 : 0),
                    pz - sine * 0.35 + cosine * depth);
        }
        double x = style17 ? -0.5 : -0.36;
        double y = 0.03;
        double z = style17 ? 0.8 : 0.35;
        float angle =
                -(owner.xRotO + (owner.getXRot() - owner.xRotO) * partial)
                        * (float) Math.PI
                        / 180.0F;
        double sine = LegacyMath.sin(angle), cosine = LegacyMath.cos(angle);
        double next = y * cosine + z * sine;
        z = z * cosine - y * sine;
        y = next;
        angle =
                -(owner.yRotO + (owner.getYRot() - owner.yRotO) * partial)
                        * (float) Math.PI
                        / 180.0F;
        sine = LegacyMath.sin(angle);
        cosine = LegacyMath.cos(angle);
        next = x * cosine + z * sine;
        z = z * cosine - x * sine;
        x = next;
        angle = swing * 0.5F;
        sine = LegacyMath.sin(angle);
        cosine = LegacyMath.cos(angle);
        next = x * cosine + z * sine;
        z = z * cosine - x * sine;
        x = next;
        angle = -swing * 0.7F;
        sine = LegacyMath.sin(angle);
        cosine = LegacyMath.cos(angle);
        next = y * cosine + z * sine;
        z = z * cosine - y * sine;
        y = next;
        return new Vec3(px + x, py + eye + y, pz + z);
    }
}
