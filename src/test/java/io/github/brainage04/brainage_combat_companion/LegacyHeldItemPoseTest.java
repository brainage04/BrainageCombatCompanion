package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.junit.jupiter.api.Test;

class LegacyHeldItemPoseTest {
    @Test
    void historicalAttachmentSurvivesTheExistingModernLayer() {
        for (boolean left : new boolean[] {false, true}) {
            final int sign = left ? -1 : 1;
            for (boolean blocking : new boolean[] {false, true}) {
                final PoseStack actual = new PoseStack();
                LegacyHeldItemPose.apply(actual, left, blocking);
                actual.rotate(Axis.XP.rotationDegrees(-90));
                actual.rotate(Axis.YP.rotationDegrees(180));
                actual.translate(sign * 0.0625F, 0.125F, -0.625F);

                // MCP 1.7.10 RenderPlayer.renderEquippedItems, full-3D sword branch.
                // The left-handed case mirrors that historical right-handed attachment.
                final PoseStack expected = new PoseStack();
                expected.translate(sign * -0.0625F, 0.4375F, 0.0625F);
                if (blocking) {
                    expected.translate(sign * 0.05F, 0, -0.1F);
                    expected.rotate(Axis.YP.rotationDegrees(sign * -50));
                    expected.rotate(Axis.XP.rotationDegrees(-10));
                    expected.rotate(Axis.ZP.rotationDegrees(sign * -60));
                }
                expected.translate(0, 0.1875F, 0);
                expected.scale(0.625F, -0.625F, 0.625F);
                expected.rotate(Axis.XP.rotationDegrees(-100));
                expected.rotate(Axis.YP.rotationDegrees(sign * 45));
                for (int column = 0; column < 4; column++) {
                    for (int row = 0; row < 4; row++) {
                        assertEquals(
                                expected.last().pose().get(column, row),
                                actual.last().pose().get(column, row),
                                0.000001F,
                                "left="
                                        + left
                                        + ", blocking="
                                        + blocking
                                        + ", matrix["
                                        + column
                                        + ","
                                        + row
                                        + "]");
                    }
                }
            }
        }
    }
}
