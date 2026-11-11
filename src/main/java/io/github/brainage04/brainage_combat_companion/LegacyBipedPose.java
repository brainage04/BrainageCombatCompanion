package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** The legacy held-item pose precedes the attack, crouch and idle-bob transformations. */
public final class LegacyBipedPose {
    private LegacyBipedPose() {}

    public static void apply(HumanoidModel<?> model, HumanoidRenderState state, boolean old) {
        boolean left = state.mainArm == HumanoidArm.LEFT;
        int sign = left ? -1 : 1;
        ModelPart main = left ? model.leftArm : model.rightArm;
        ModelPart other = left ? model.rightArm : model.leftArm;
        model.head.xRot = state.xRot * Mth.DEG_TO_RAD;
        model.head.yRot = state.yRot * Mth.DEG_TO_RAD;
        model.head.zRot = 0;
        model.body.xRot = 0;
        model.body.yRot = 0;
        model.body.zRot = 0;
        model.body.x = model.body.y = model.body.z = 0;
        model.rightArm.setPos(-5, 2, 0);
        model.leftArm.setPos(5, 2, 0);
        model.rightLeg.setPos(-1.9F, 12, 0.1F);
        model.leftLeg.setPos(1.9F, 12, 0.1F);
        float walk = state.walkAnimationPos;
        float amount = state.walkAnimationSpeed;
        model.rightArm.xRot = LegacyMath.cos(walk * 0.6662F + (float) Math.PI) * 2 * amount * 0.5F;
        model.leftArm.xRot = LegacyMath.cos(walk * 0.6662F) * 2 * amount * 0.5F;
        model.rightArm.yRot = model.rightArm.zRot = 0;
        model.leftArm.yRot = model.leftArm.zRot = 0;
        model.rightLeg.xRot = LegacyMath.cos(walk * 0.6662F) * 1.4F * amount;
        model.leftLeg.xRot = LegacyMath.cos(walk * 0.6662F + (float) Math.PI) * 1.4F * amount;
        model.rightLeg.yRot = model.rightLeg.zRot = 0;
        model.leftLeg.yRot = model.leftLeg.zRot = 0;
        if (state.isPassenger) {
            model.rightArm.xRot -= (float) Math.PI / 5;
            model.leftArm.xRot -= (float) Math.PI / 5;
            model.rightLeg.xRot = model.leftLeg.xRot = -(float) Math.PI * 2 / 5;
            model.rightLeg.yRot = (float) Math.PI / 10;
            model.leftLeg.yRot = -(float) Math.PI / 10;
        }
        boolean blocking =
                state.isUsingItem
                        && state.getUseItemStackForArm(state.mainArm).is(ItemTags.SWORDS)
                        && CombatCompanion.enabled(Cosmetic.BLOCK_HIT);
        if (!state.getMainHandItemStack().isEmpty()) {
            main.xRot = main.xRot * 0.5F - (float) Math.PI / 10 * (blocking ? 3 : 1);
        }
        if (blocking && !old) main.yRot = sign * -0.5235988F;
        float swing = state.swingAnimation;
        float body = LegacyMath.sin(Mth.sqrt(swing) * (float) Math.PI * 2) * 0.2F * sign;
        model.body.yRot = body;
        model.rightArm.z = LegacyMath.sin(body) * 5;
        model.rightArm.x = -LegacyMath.cos(body) * 5;
        model.leftArm.z = -LegacyMath.sin(body) * 5;
        model.leftArm.x = LegacyMath.cos(body) * 5;
        model.rightArm.yRot += body;
        model.leftArm.yRot += body;
        other.xRot += body;
        float phase = 1 - swing;
        phase *= phase;
        phase *= phase;
        float a = LegacyMath.sin((1 - phase) * (float) Math.PI);
        float b = LegacyMath.sin(swing * (float) Math.PI) * -(model.head.xRot - 0.7F) * 0.75F;
        main.xRot = (float) ((double) main.xRot - ((double) a * 1.2D + b));
        main.yRot += body * 2;
        main.zRot += LegacyMath.sin(swing * (float) Math.PI) * -0.4F * sign;
        model.head.y = 0;
        if (state.isCrouching) {
            model.body.xRot = 0.5F;
            model.rightArm.xRot += 0.4F;
            model.leftArm.xRot += 0.4F;
            model.rightLeg.z = model.leftLeg.z = 4;
            if (CombatCompanion.enabled(Cosmetic.SNEAK)) {
                model.rightLeg.y = model.leftLeg.y = 9;
                model.head.y = 1;
            } else {
                model.head.y = 4.2F;
                model.body.y = 3.2F;
                model.rightArm.y = model.leftArm.y = 5.2F;
            }
        }
        bob(model.rightArm, state.ageInTicks, 1);
        bob(model.leftArm, state.ageInTicks, -1);
        boolean bow =
                state.isUsingItem
                        && (state.rightArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW
                                || state.leftArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW);
        if (bow && CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)) {
            model.rightArm.zRot = model.leftArm.zRot = 0;
            model.rightArm.yRot = -0.1F + model.head.yRot;
            model.leftArm.yRot = 0.5F + model.head.yRot;
            model.rightArm.xRot = model.leftArm.xRot = -(float) Math.PI / 2 + model.head.xRot;
            bob(model.rightArm, state.ageInTicks, 1);
            bob(model.leftArm, state.ageInTicks, -1);
        }
    }

    private static void bob(ModelPart arm, float age, int sign) {
        arm.zRot += sign * (LegacyMath.cos(age * 0.09F) * 0.05F + 0.05F);
        arm.xRot += sign * LegacyMath.sin(age * 0.067F) * 0.05F;
    }
}
