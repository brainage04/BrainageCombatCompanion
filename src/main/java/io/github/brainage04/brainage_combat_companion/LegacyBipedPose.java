package io.github.brainage04.brainage_combat_companion;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

public final class LegacyBipedPose {
    private static final int ARM_PIVOT_X = 5;
    private static final float LEG_PIVOT_X = 1.9F;
    private static final int LEG_PIVOT_Y = 12;
    private static final float LEG_PIVOT_Z = 0.1F;
    private static final float WALK_PHASE_FREQUENCY = 0.6662F;
    private static final float ARM_WALK_SWING_SCALE = 0.5F;
    private static final float LEG_WALK_SWING_AMPLITUDE = 1.4F;
    private static final int PASSENGER_PITCH_DIVISOR = 5;
    private static final int PASSENGER_LEG_SPREAD_DIVISOR = 10;
    private static final float HELD_ARM_SWING_DAMPING = 0.5F;
    private static final int HELD_ARM_PITCH_DIVISOR = 10;
    private static final int BLOCKING_ARM_PITCH_MULTIPLIER = 3;
    private static final double ATTACK_SWING_PRIMARY_PITCH = 1.2D;
    private static final float ATTACK_SWING_ROLL = -0.4F;
    private static final float CROUCH_BODY_PITCH = 0.5F;
    private static final float CROUCH_ARM_PITCH = 0.4F;
    private static final int CROUCH_LEG_PIVOT_Z = 4;
    private static final int LEGACY_CROUCH_LEG_PIVOT_Y = 9;
    private static final float MODERN_CROUCH_HEAD_Y = 4.2F;
    private static final float MODERN_CROUCH_BODY_Y = 3.2F;
    private static final float MODERN_CROUCH_ARM_Y = 5.2F;
    private static final float BOW_RIGHT_ARM_YAW = -0.1F;
    private static final float BOW_LEFT_ARM_YAW = 0.5F;
    private static final float IDLE_BOB_ROLL_FREQUENCY = 0.09F;
    private static final float IDLE_BOB_PITCH_FREQUENCY = 0.067F;
    private static final float IDLE_BOB_AMPLITUDE = 0.05F;

    private static final Predicate<HumanoidRenderState> MAIN_HAND_SWORD =
            state -> state.getUseItemStackForArm(state.mainArm).is(ItemTags.SWORDS);
    private static final BooleanSupplier BLOCK_HIT_ENABLED =
            () -> CombatCompanion.enabled(EnumCosmetic.BLOCK_HIT);
    private static final BooleanSupplier SNEAK_ENABLED =
            () -> CombatCompanion.enabled(EnumCosmetic.SNEAK);
    private static final BooleanSupplier BOW_ROD_EAT_ENABLED =
            () -> CombatCompanion.enabled(EnumCosmetic.BOW_ROD_EAT);

    private LegacyBipedPose() {}

    public static boolean isUsingMainHand(final HumanoidRenderState state) {
        return state.isUsingItem && state.useItemHand == InteractionHand.MAIN_HAND;
    }

    public static void apply(final HumanoidModel<?> model, final HumanoidRenderState state) {
        apply(model, state, MAIN_HAND_SWORD, BLOCK_HIT_ENABLED, SNEAK_ENABLED, BOW_ROD_EAT_ENABLED);
    }

    static void apply(
            final HumanoidModel<?> model,
            final HumanoidRenderState state,
            final Predicate<HumanoidRenderState> mainHandSword,
            final BooleanSupplier blockHitEnabled,
            final BooleanSupplier sneakEnabled,
            final BooleanSupplier bowRodEatEnabled) {
        final boolean left = state.mainArm == HumanoidArm.LEFT;
        final int sign = left ? -1 : 1;
        final ModelPart main = left ? model.leftArm : model.rightArm;
        final ModelPart other = left ? model.rightArm : model.leftArm;
        model.head.xRot = state.xRot * Mth.DEG_TO_RAD;
        model.head.yRot = state.yRot * Mth.DEG_TO_RAD;
        model.head.zRot = 0;
        model.body.xRot = 0;
        model.body.yRot = 0;
        model.body.zRot = 0;
        model.body.x = model.body.y = model.body.z = 0;
        model.rightArm.setPos(-ARM_PIVOT_X, 2, 0);
        model.leftArm.setPos(ARM_PIVOT_X, 2, 0);
        model.rightLeg.setPos(-LEG_PIVOT_X, LEG_PIVOT_Y, LEG_PIVOT_Z);
        model.leftLeg.setPos(LEG_PIVOT_X, LEG_PIVOT_Y, LEG_PIVOT_Z);
        final float walk = state.walkAnimationPos;
        final float amount = state.walkAnimationSpeed;
        model.rightArm.xRot =
                LegacyMath.cos(walk * WALK_PHASE_FREQUENCY + (float) Math.PI)
                        * 2
                        * amount
                        * ARM_WALK_SWING_SCALE;
        model.leftArm.xRot =
                LegacyMath.cos(walk * WALK_PHASE_FREQUENCY) * 2 * amount * ARM_WALK_SWING_SCALE;
        model.rightArm.yRot = model.rightArm.zRot = 0;
        model.leftArm.yRot = model.leftArm.zRot = 0;
        model.rightLeg.xRot =
                LegacyMath.cos(walk * WALK_PHASE_FREQUENCY) * LEG_WALK_SWING_AMPLITUDE * amount;
        model.leftLeg.xRot =
                LegacyMath.cos(walk * WALK_PHASE_FREQUENCY + (float) Math.PI)
                        * LEG_WALK_SWING_AMPLITUDE
                        * amount;
        model.rightLeg.yRot = model.rightLeg.zRot = 0;
        model.leftLeg.yRot = model.leftLeg.zRot = 0;
        if (state.isPassenger) {
            model.rightArm.xRot -= (float) Math.PI / PASSENGER_PITCH_DIVISOR;
            model.leftArm.xRot -= (float) Math.PI / PASSENGER_PITCH_DIVISOR;
            model.rightLeg.xRot =
                    model.leftLeg.xRot = -(float) Math.PI * 2 / PASSENGER_PITCH_DIVISOR;
            model.rightLeg.yRot = (float) Math.PI / PASSENGER_LEG_SPREAD_DIVISOR;
            model.leftLeg.yRot = -(float) Math.PI / PASSENGER_LEG_SPREAD_DIVISOR;
        }
        final boolean blocking =
                isUsingMainHand(state)
                        && mainHandSword.test(state)
                        && blockHitEnabled.getAsBoolean();
        if (!state.getMainHandItemStack().isEmpty()) {
            main.xRot =
                    main.xRot * HELD_ARM_SWING_DAMPING
                            - (float) Math.PI
                                    / HELD_ARM_PITCH_DIVISOR
                                    * (blocking ? BLOCKING_ARM_PITCH_MULTIPLIER : 1);
        }
        final float swing = state.swingAnimation;
        final float body = LegacyMath.sin(Mth.sqrt(swing) * (float) Math.PI * 2) * 0.2F * sign;
        model.body.yRot = body;
        model.rightArm.z = LegacyMath.sin(body) * ARM_PIVOT_X;
        model.rightArm.x = -LegacyMath.cos(body) * ARM_PIVOT_X;
        model.leftArm.z = -LegacyMath.sin(body) * ARM_PIVOT_X;
        model.leftArm.x = LegacyMath.cos(body) * ARM_PIVOT_X;
        model.rightArm.yRot += body;
        model.leftArm.yRot += body;
        other.xRot += body;
        float phase = 1 - swing;
        phase *= phase;
        phase *= phase;
        final float a = LegacyMath.sin((1 - phase) * (float) Math.PI);
        final float b = LegacyMath.sin(swing * (float) Math.PI) * -(model.head.xRot - 0.7F) * 0.75F;
        main.xRot = (float) ((double) main.xRot - ((double) a * ATTACK_SWING_PRIMARY_PITCH + b));
        main.yRot += body * 2;
        main.zRot += LegacyMath.sin(swing * (float) Math.PI) * ATTACK_SWING_ROLL * sign;
        model.head.y = 0;
        if (state.isCrouching) {
            model.body.xRot = CROUCH_BODY_PITCH;
            model.rightArm.xRot += CROUCH_ARM_PITCH;
            model.leftArm.xRot += CROUCH_ARM_PITCH;
            model.rightLeg.z = model.leftLeg.z = CROUCH_LEG_PIVOT_Z;
            if (sneakEnabled.getAsBoolean()) {
                model.rightLeg.y = model.leftLeg.y = LEGACY_CROUCH_LEG_PIVOT_Y;
                model.head.y = 1;
            } else {
                model.head.y = MODERN_CROUCH_HEAD_Y;
                model.body.y = MODERN_CROUCH_BODY_Y;
                model.rightArm.y = model.leftArm.y = MODERN_CROUCH_ARM_Y;
            }
        }
        bob(model.rightArm, state.ageInTicks, 1);
        bob(model.leftArm, state.ageInTicks, -1);
        final boolean bow =
                state.isUsingItem
                        && (state.rightArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW
                                || state.leftArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW);
        if (bow && bowRodEatEnabled.getAsBoolean()) {
            model.rightArm.zRot = model.leftArm.zRot = 0;
            model.rightArm.yRot = BOW_RIGHT_ARM_YAW + model.head.yRot;
            model.leftArm.yRot = BOW_LEFT_ARM_YAW + model.head.yRot;
            model.rightArm.xRot = model.leftArm.xRot = -(float) Math.PI / 2 + model.head.xRot;
            bob(model.rightArm, state.ageInTicks, 1);
            bob(model.leftArm, state.ageInTicks, -1);
        }
    }

    private static void bob(final ModelPart arm, final float age, final int sign) {
        arm.zRot +=
                sign
                        * (LegacyMath.cos(age * IDLE_BOB_ROLL_FREQUENCY) * IDLE_BOB_AMPLITUDE
                                + IDLE_BOB_AMPLITUDE);
        arm.xRot += sign * LegacyMath.sin(age * IDLE_BOB_PITCH_FREQUENCY) * IDLE_BOB_AMPLITUDE;
    }
}
