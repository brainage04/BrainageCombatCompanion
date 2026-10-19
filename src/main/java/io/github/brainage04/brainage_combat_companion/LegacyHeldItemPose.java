package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Restores the 1.7 sword attachment after the animated arm, before the item model. */
public final class LegacyHeldItemPose {
    private static final Matrix4fc RIGHT_IDLE = attachment(1, false);
    private static final Matrix4fc RIGHT_BLOCK = attachment(1, true);
    private static final Matrix4fc LEFT_IDLE = attachment(-1, false);
    private static final Matrix4fc LEFT_BLOCK = attachment(-1, true);

    private LegacyHeldItemPose() {}

    public static void apply(PoseStack pose, boolean left, boolean blocking) {
        pose.mulPose(
                left ? blocking ? LEFT_BLOCK : LEFT_IDLE : blocking ? RIGHT_BLOCK : RIGHT_IDLE);
    }

    private static Matrix4fc attachment(int sign, boolean blocking) {
        Matrix4f pose = new Matrix4f().translate(sign * -0.0625F, 0.4375F, 0.0625F);
        if (blocking) {
            pose.translate(sign * 0.05F, 0, -0.1F)
                    .rotateY(sign * -50 * Mth.DEG_TO_RAD)
                    .rotateX(-10 * Mth.DEG_TO_RAD)
                    .rotateZ(sign * -60 * Mth.DEG_TO_RAD);
        }
        pose.translate(0, 0.1875F, 0)
                .scale(0.625F, -0.625F, 0.625F)
                .rotateX(-100 * Mth.DEG_TO_RAD)
                .rotateY(sign * 45 * Mth.DEG_TO_RAD);
        // The existing layer still appends its modern attachment. Cancel it exactly once.
        return pose.translate(sign * -0.0625F, -0.125F, 0.625F)
                .rotateY(-(float) Math.PI)
                .rotateX((float) Math.PI / 2);
    }
}
