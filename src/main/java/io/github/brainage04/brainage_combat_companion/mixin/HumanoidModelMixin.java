package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart head;
    @Shadow public ModelPart body;

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("TAIL"))
    private void companion$thirdPerson(HumanoidRenderState state, CallbackInfo ci) {
        if (CombatCompanion.enabled(Cosmetic.BLOCK_HIT)
                && state.isUsingItem
                && state.useItemHand == InteractionHand.MAIN_HAND
                && state.getUseItemStackForArm(state.mainArm).is(ItemTags.SWORDS)) {
            ModelPart arm = state.mainArm == HumanoidArm.RIGHT ? rightArm : leftArm;
            int sign = state.mainArm == HumanoidArm.RIGHT ? 1 : -1;
            arm.xRot = CombatCompanion.style17() ? -1.25F : -0.95F;
            arm.yRot = sign * (CombatCompanion.style17() ? -0.65F : -0.50F);
            arm.zRot = sign * -0.10F;
        }
        if (state.isCrouching
                && CombatCompanion.enabled(Cosmetic.SNEAK)
                && CombatCompanion.style17()) {
            head.y -= 1.0F;
            body.y -= 1.0F;
            rightArm.y -= 1.0F;
            leftArm.y -= 1.0F;
        }
    }
}
