package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyBipedPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void companion$poses(final HumanoidRenderState state, final CallbackInfo ci) {
        if (state instanceof AvatarRenderState
                && state.swimAmount == 0
                && !state.isVisuallySwimming
                && !state.isFallFlying
                && CombatCompanion.legacyModelAnimations()) {
            LegacyBipedPose.apply((HumanoidModel<?>) (Object) this, state);
        }
    }
}
