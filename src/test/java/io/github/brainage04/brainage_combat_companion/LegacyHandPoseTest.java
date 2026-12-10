package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemUseAnimation;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class LegacyHandPoseTest {
    @Test
    void swingUsesTheThreeDistinctHistoricalSinePhases() {
        for (int sign : new int[] {1, -1}) {
            for (float progress : new float[] {0, 1.0F / 6, 0.25F, 0.5F, 0.75F, 1}) {
                final PoseStack actual = new PoseStack();
                LegacyHandPose.transform(
                        actual, sign, false, 0, progress, ItemUseAnimation.NONE, 0, 1);
                final PoseStack expected = new PoseStack();
                final float rootPhase = Mth.sqrt(progress) * (float) Math.PI;
                final float peak = Mth.sin(rootPhase);
                // MCP 1.8.9 ItemRenderer.doItemUsedTransformations / transformFirstPersonItem.
                // Translation precedes the base hand transform; swing rotations follow its yaw.
                expected.translate(
                        sign * -0.4F * peak,
                        0.2F * Mth.sin(rootPhase * 2.0F),
                        -0.2F * Mth.sin(progress * (float) Math.PI));
                expected.translate(sign * 0.56F, -0.52F, -0.71999997F);
                expected.rotate(Axis.YP.rotationDegrees(sign * 45));
                expected.rotate(
                        Axis.YP.rotationDegrees(
                                sign * -20 * Mth.sin(progress * progress * (float) Math.PI)));
                expected.rotate(Axis.ZP.rotationDegrees(sign * -20 * peak));
                expected.rotate(Axis.XP.rotationDegrees(-80 * peak));
                expected.scale(0.4F, 0.4F, 0.4F);
                assertMatrix(expected.last().pose(), actual.last().pose(), progress, sign);
            }
        }
    }

    @Test
    void blockingSuppressesOnlyThe18Swing() {
        for (boolean old : new boolean[] {false, true}) {
            final PoseStack actual = new PoseStack();
            LegacyHandPose.transform(actual, 1, old, 0.25F, 0.5F, ItemUseAnimation.BLOCK, 0, 1);
            final PoseStack expected = new PoseStack();
            expected.translate(0.56F, -0.52F - 0.25F * 0.6F, -0.71999997F);
            expected.rotate(Axis.YP.rotationDegrees(45));
            if (old) {
                final float root = Mth.sin(Mth.sqrt(0.5F) * (float) Math.PI);
                expected.rotate(Axis.YP.rotationDegrees(-20 * Mth.sin(0.25F * (float) Math.PI)));
                expected.rotate(Axis.ZP.rotationDegrees(-20 * root));
                expected.rotate(Axis.XP.rotationDegrees(-80 * root));
            }
            expected.scale(0.4F, 0.4F, 0.4F);
            expected.translate(-0.5F, 0.2F, 0);
            expected.rotate(Axis.YP.rotationDegrees(30));
            expected.rotate(Axis.XP.rotationDegrees(-80));
            expected.rotate(Axis.YP.rotationDegrees(60));
            assertMatrix(expected.last().pose(), actual.last().pose(), 0.5F, 1);
        }
    }

    @Test
    void theHeldUseKeyFakesABlockPoseForTheLocalHandOnly() {
        final LegacyHandPose.UseState local =
                new LegacyHandPose.UseState(
                        false, InteractionHand.MAIN_HAND, false, true, false, true);
        assertTrue(LegacyHandPose.fakeBlock(local, false));
        // Another player's sword never follows this client's use key.
        assertFalse(
                LegacyHandPose.fakeBlock(
                        new LegacyHandPose.UseState(
                                false, InteractionHand.MAIN_HAND, false, false, false, true),
                        false));
        // A screen swallows the key, and a released key fakes nothing.
        assertFalse(
                LegacyHandPose.fakeBlock(
                        new LegacyHandPose.UseState(
                                false, InteractionHand.MAIN_HAND, false, true, true, true),
                        false));
        assertFalse(
                LegacyHandPose.fakeBlock(
                        new LegacyHandPose.UseState(
                                false, InteractionHand.MAIN_HAND, false, true, false, false),
                        false));
        // While the item is genuinely in use the real animation wins.
        assertFalse(LegacyHandPose.fakeBlock(local, true));
    }

    private static void assertMatrix(
            final Matrix4f expected, final Matrix4f actual, final float progress, final int sign) {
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
