package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Restores the 1.7 sword attachment after the animated arm, before the item model. */
public final class LegacyHeldItemPose {
    private static final float BLOCK_OFFSET_X = 0.05F;
    private static final float BLOCK_OFFSET_Z = -0.1F;
    private static final int BLOCK_ROTATION_Y_DEGREES = -50;
    private static final int BLOCK_ROTATION_X_DEGREES = -10;
    private static final int BLOCK_ROTATION_Z_DEGREES = -60;
    private static final float HAND_PIVOT_Y = 0.1875F;
    private static final float ITEM_SCALE = 0.625F;
    private static final int ITEM_ROTATION_X_DEGREES = -100;
    private static final int ITEM_ROTATION_Y_DEGREES = 45;
    private static final float MODERN_CANCEL_X = -0.0625F;
    private static final float MODERN_CANCEL_Y = -0.125F;
    private static final float MODERN_CANCEL_Z = 0.625F;

    private static final Matrix4fc RIGHT_IDLE = attachment(1, false);
    private static final Matrix4fc RIGHT_BLOCK = attachment(1, true);
    private static final Matrix4fc LEFT_IDLE = attachment(-1, false);
    private static final Matrix4fc LEFT_BLOCK = attachment(-1, true);

    private LegacyHeldItemPose() {}

    public static void apply(final PoseStack pose, final boolean left, final boolean blocking) {
        pose.mulPose(
                left ? blocking ? LEFT_BLOCK : LEFT_IDLE : blocking ? RIGHT_BLOCK : RIGHT_IDLE);
    }

    private static Matrix4fc attachment(final int sign, final boolean blocking) {
        final Matrix4f pose = new Matrix4f().translate(sign * -0.0625F, 0.4375F, 0.0625F);
        if (blocking) {
            pose.translate(sign * BLOCK_OFFSET_X, 0, BLOCK_OFFSET_Z)
                    .rotateY(sign * BLOCK_ROTATION_Y_DEGREES * Mth.DEG_TO_RAD)
                    .rotateX(BLOCK_ROTATION_X_DEGREES * Mth.DEG_TO_RAD)
                    .rotateZ(sign * BLOCK_ROTATION_Z_DEGREES * Mth.DEG_TO_RAD);
        }
        pose.translate(0, HAND_PIVOT_Y, 0)
                .scale(ITEM_SCALE, -ITEM_SCALE, ITEM_SCALE)
                .rotateX(ITEM_ROTATION_X_DEGREES * Mth.DEG_TO_RAD)
                .rotateY(sign * ITEM_ROTATION_Y_DEGREES * Mth.DEG_TO_RAD);
        // The existing layer still appends its modern attachment. Cancel it exactly once.
        return pose.translate(sign * MODERN_CANCEL_X, MODERN_CANCEL_Y, MODERN_CANCEL_Z)
                .rotateY(-(float) Math.PI)
                .rotateX((float) Math.PI / 2);
    }
}
