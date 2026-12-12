package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LegacyBipedPoseTest {
    private static final int TEXTURE_SIZE = 64;
    private static final float BLOCK_EXTRA_PITCH = (float) Math.PI / 10.0F * 2.0F;
    private static final float EPSILON = 0.0001F;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void offHandUseWithMainHandSwordDoesNotActivateBlockingPose() {
        for (final HumanoidArm mainArm : HumanoidArm.values()) {
            final HumanoidModel<HumanoidRenderState> idleModel = newModel();
            final HumanoidRenderState idleState =
                    swordState(mainArm, false, InteractionHand.MAIN_HAND);
            LegacyBipedPose.apply(idleModel, idleState, true, true, false, false);

            final HumanoidModel<HumanoidRenderState> offHandUseModel = newModel();
            final HumanoidRenderState offHandUseState =
                    swordState(mainArm, true, InteractionHand.OFF_HAND);
            assertFalse(LegacyBipedPose.isMainHandBlocking(offHandUseState));
            LegacyBipedPose.apply(offHandUseModel, offHandUseState, true, true, false, false);

            assertEquals(
                    mainArmPart(idleModel, mainArm).xRot,
                    mainArmPart(offHandUseModel, mainArm).xRot,
                    EPSILON,
                    "mainArm=" + mainArm);
        }
    }

    @Test
    void mainHandUseWithMainHandSwordActivatesBlockingPose() {
        for (final HumanoidArm mainArm : HumanoidArm.values()) {
            final HumanoidModel<HumanoidRenderState> idleModel = newModel();
            final HumanoidRenderState idleState =
                    swordState(mainArm, false, InteractionHand.MAIN_HAND);
            LegacyBipedPose.apply(idleModel, idleState, true, true, false, false);

            final HumanoidModel<HumanoidRenderState> blockingModel = newModel();
            final HumanoidRenderState blockingState =
                    swordState(mainArm, true, InteractionHand.MAIN_HAND);
            assertTrue(LegacyBipedPose.isMainHandBlocking(blockingState));
            LegacyBipedPose.apply(blockingModel, blockingState, true, true, false, false);

            assertEquals(
                    mainArmPart(idleModel, mainArm).xRot - BLOCK_EXTRA_PITCH,
                    mainArmPart(blockingModel, mainArm).xRot,
                    EPSILON,
                    "mainArm=" + mainArm);
        }
    }

    @Test
    void notUsingItemNeverActivatesMainHandBlocking() {
        final HumanoidRenderState state =
                swordState(HumanoidArm.RIGHT, false, InteractionHand.MAIN_HAND);
        assertFalse(LegacyBipedPose.isMainHandBlocking(state));
    }

    private static HumanoidModel<HumanoidRenderState> newModel() {
        return new HumanoidModel<>(
                LayerDefinition.create(
                                HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F),
                                TEXTURE_SIZE,
                                TEXTURE_SIZE)
                        .bakeRoot());
    }

    private static HumanoidRenderState swordState(
            final HumanoidArm mainArm,
            final boolean isUsingItem,
            final InteractionHand useItemHand) {
        final HumanoidRenderState state = new HumanoidRenderState();
        state.mainArm = mainArm;
        state.isUsingItem = isUsingItem;
        state.useItemHand = useItemHand;
        final ItemStack sword = new ItemStack(Holder.direct(Items.DIAMOND_SWORD));
        final ItemStack apple = new ItemStack(Holder.direct(Items.GOLDEN_APPLE));
        if (mainArm == HumanoidArm.RIGHT) {
            state.rightHandItemStack = sword;
            state.leftHandItemStack = apple;
        } else {
            state.leftHandItemStack = sword;
            state.rightHandItemStack = apple;
        }
        return state;
    }

    private static ModelPart mainArmPart(
            final HumanoidModel<HumanoidRenderState> model, final HumanoidArm mainArm) {
        return mainArm == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
    }
}
