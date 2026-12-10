package io.github.brainage04.brainage_combat_companion;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Historical render-only line origins, separate from hook motion and physical eye metadata. */
public final class LegacyRodLine {
    private static final double THIRD_PERSON_HAND_SIDE = 0.35;
    private static final double THIRD_PERSON_HAND_DROP = 0.45;
    private static final double SNEAK_HAND_DROP = 0.1875;
    private static final double FIRST_PERSON_X_17 = -0.5;
    private static final double FIRST_PERSON_X_18 = -0.36;
    private static final double FIRST_PERSON_Y = 0.03;
    private static final double FIRST_PERSON_Z_17 = 0.8;
    private static final double FIRST_PERSON_Z_18 = 0.35;
    private static final float HALF_TURN_DEGREES = 180.0F;
    private static final float SWING_YAW_SCALE = 0.5F;
    private static final float SWING_PITCH_SCALE = 0.7F;

    private LegacyRodLine() {}

    public static Vec3 hand(
            final Player owner,
            final float swing,
            final float partial,
            final boolean style17,
            final boolean firstPerson,
            final boolean local) {
        final double px = owner.xo + (owner.getX() - owner.xo) * partial;
        final double py = owner.yo + (owner.getY() - owner.yo) * partial;
        final double pz = owner.zo + (owner.getZ() - owner.zo) * partial;
        final double eye =
                style17 && !local
                        ? (double) 1.82F
                        : style17
                                        && LegacySneakEyeExtension
                                                .brainage_combat_companion$enabled(owner)
                                ? ((LegacySneakEyeExtension) owner)
                                        .brainage_combat_companion$eyeHeight(partial)
                                : (double) (owner.isShiftKeyDown() ? 1.54F : 1.62F);
        if (!firstPerson) {
            final float angle =
                    (owner.yBodyRotO + (owner.yBodyRot - owner.yBodyRotO) * partial)
                            * (float) Math.PI
                            / HALF_TURN_DEGREES;
            final double sine = LegacyMath.sin(angle), cosine = LegacyMath.cos(angle);
            final double depth = style17 ? 0.85 : 0.8;
            return new Vec3(
                    px - cosine * THIRD_PERSON_HAND_SIDE - sine * depth,
                    py
                            + eye
                            - THIRD_PERSON_HAND_DROP
                            - (!style17 && owner.isShiftKeyDown() ? SNEAK_HAND_DROP : 0),
                    pz - sine * THIRD_PERSON_HAND_SIDE + cosine * depth);
        }
        double x = style17 ? FIRST_PERSON_X_17 : FIRST_PERSON_X_18;
        double y = FIRST_PERSON_Y;
        double z = style17 ? FIRST_PERSON_Z_17 : FIRST_PERSON_Z_18;
        float angle =
                -(owner.xRotO + (owner.getXRot() - owner.xRotO) * partial)
                        * (float) Math.PI
                        / HALF_TURN_DEGREES;
        double sine = LegacyMath.sin(angle), cosine = LegacyMath.cos(angle);
        double next = y * cosine + z * sine;
        z = z * cosine - y * sine;
        y = next;
        angle =
                -(owner.yRotO + (owner.getYRot() - owner.yRotO) * partial)
                        * (float) Math.PI
                        / HALF_TURN_DEGREES;
        sine = LegacyMath.sin(angle);
        cosine = LegacyMath.cos(angle);
        next = x * cosine + z * sine;
        z = z * cosine - x * sine;
        x = next;
        angle = swing * SWING_YAW_SCALE;
        sine = LegacyMath.sin(angle);
        cosine = LegacyMath.cos(angle);
        next = x * cosine + z * sine;
        z = z * cosine - x * sine;
        x = next;
        angle = -swing * SWING_PITCH_SCALE;
        sine = LegacyMath.sin(angle);
        cosine = LegacyMath.cos(angle);
        next = y * cosine + z * sine;
        z = z * cosine - y * sine;
        y = next;
        return new Vec3(px + x, py + eye + y, pz + z);
    }
}
