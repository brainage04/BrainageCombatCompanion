package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.lang.reflect.Method;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class LegacyHandPoseTest {
    @Test
    void swingUsesTheThreeDistinctHistoricalSinePhases() throws Exception {
        Method arc =
                LegacyHandPose.class.getDeclaredMethod(
                        "arc", PoseStack.class, int.class, float.class, float.class);
        arc.setAccessible(true);
        for (int sign : new int[] {1, -1}) {
            for (float progress : new float[] {0, 1.0F / 6, 0.25F, 0.5F, 0.75F, 1}) {
                PoseStack actual = new PoseStack();
                arc.invoke(null, actual, sign, progress, 1.0F);
                PoseStack expected = new PoseStack();
                float rootPhase = Mth.sqrt(progress) * (float) Math.PI;
                float peak = Mth.sin(rootPhase);
                // MCP 1.8.9 ItemRenderer.doItemUsedTransformations / transformFirstPersonItem.
                // The constant hand/model transforms are not part of this swing-only helper.
                expected.translate(
                        sign * -0.4F * peak,
                        0.2F * Mth.sin(rootPhase * 2.0F),
                        -0.2F * Mth.sin(progress * (float) Math.PI));
                expected.mulPose(
                        Axis.YP.rotationDegrees(
                                sign * -20 * Mth.sin(progress * progress * (float) Math.PI)));
                expected.mulPose(Axis.ZP.rotationDegrees(sign * -20 * peak));
                expected.mulPose(Axis.XP.rotationDegrees(-80 * peak));
                assertMatrix(expected.last().pose(), actual.last().pose(), progress, sign);
            }
        }
    }

    private static void assertMatrix(Matrix4f expected, Matrix4f actual, float progress, int sign) {
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                assertEquals(
                        expected.get(column, row),
                        actual.get(column, row),
                        0.000001F,
                        "swing="
                                + progress
                                + ", hand="
                                + sign
                                + ", matrix["
                                + column
                                + ","
                                + row
                                + "]");
            }
        }
    }
}
