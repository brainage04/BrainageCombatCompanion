package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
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
    private static final float HELD_ARM_PITCH_DIVISOR = 10.0F;
    private static final float BLOCK_EXTRA_PITCH_MULTIPLIER = 2.0F;
    private static final float BLOCK_EXTRA_PITCH =
            (float) Math.PI / HELD_ARM_PITCH_DIVISOR * BLOCK_EXTRA_PITCH_MULTIPLIER;
    private static final float EPSILON = 0.0001F;
    private static final Predicate<HumanoidRenderState> IS_SWORD = state -> true;
    private static final Predicate<HumanoidRenderState> NOT_SWORD = state -> false;
    private static final BooleanSupplier ENABLED = () -> true;
    private static final BooleanSupplier DISABLED = () -> false;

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
            LegacyBipedPose.apply(idleModel, idleState, IS_SWORD, ENABLED, DISABLED, DISABLED);

            final AtomicBoolean swordChecked = new AtomicBoolean();
            final AtomicBoolean cosmeticChecked = new AtomicBoolean();
            final HumanoidModel<HumanoidRenderState> offHandUseModel = newModel();
            final HumanoidRenderState offHandUseState =
                    swordState(mainArm, true, InteractionHand.OFF_HAND);
            assertFalse(LegacyBipedPose.isUsingMainHand(offHandUseState));
            LegacyBipedPose.apply(
                    offHandUseModel,
                    offHandUseState,
                    state -> {
                        swordChecked.set(true);
                        return true;
                    },
                    () -> {
                        cosmeticChecked.set(true);
                        return true;
                    },
                    DISABLED,
                    DISABLED);

            assertFalse(swordChecked.get(), "main-hand sword check should stay lazy");
            assertFalse(cosmeticChecked.get(), "block-hit setting check should stay lazy");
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
            LegacyBipedPose.apply(idleModel, idleState, IS_SWORD, ENABLED, DISABLED, DISABLED);

            final HumanoidModel<HumanoidRenderState> blockingModel = newModel();
            final HumanoidRenderState blockingState =
                    swordState(mainArm, true, InteractionHand.MAIN_HAND);
            assertTrue(LegacyBipedPose.isUsingMainHand(blockingState));
            LegacyBipedPose.apply(
                    blockingModel, blockingState, IS_SWORD, ENABLED, DISABLED, DISABLED);

            assertEquals(
                    mainArmPart(idleModel, mainArm).xRot - BLOCK_EXTRA_PITCH,
                    mainArmPart(blockingModel, mainArm).xRot,
                    EPSILON,
                    "mainArm=" + mainArm);
        }
    }

    @Test
    void mainHandUseRequiresBothSwordAndBlockHitCosmetic() {
        final HumanoidModel<HumanoidRenderState> idleModel = newModel();
        final HumanoidRenderState idleState =
                swordState(HumanoidArm.RIGHT, false, InteractionHand.MAIN_HAND);
        LegacyBipedPose.apply(idleModel, idleState, IS_SWORD, ENABLED, DISABLED, DISABLED);

        final HumanoidModel<HumanoidRenderState> nonSwordModel = newModel();
        final HumanoidRenderState activeMainHand =
                swordState(HumanoidArm.RIGHT, true, InteractionHand.MAIN_HAND);
        LegacyBipedPose.apply(
                nonSwordModel, activeMainHand, NOT_SWORD, ENABLED, DISABLED, DISABLED);
        assertEquals(idleModel.rightArm.xRot, nonSwordModel.rightArm.xRot, EPSILON);

        final HumanoidModel<HumanoidRenderState> cosmeticOffModel = newModel();
        LegacyBipedPose.apply(
                cosmeticOffModel, activeMainHand, IS_SWORD, DISABLED, DISABLED, DISABLED);
        assertEquals(idleModel.rightArm.xRot, cosmeticOffModel.rightArm.xRot, EPSILON);
    }

    @Test
    void notUsingItemNeverActivatesMainHandUse() {
        final HumanoidRenderState state =
                swordState(HumanoidArm.RIGHT, false, InteractionHand.MAIN_HAND);
        assertFalse(LegacyBipedPose.isUsingMainHand(state));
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
