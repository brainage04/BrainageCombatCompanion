package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCameraState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Unique
    private static final ThreadLocal<Quaternionf> companion$rotation =
            ThreadLocal.withInitial(Quaternionf::new);

    @ModifyExpressionValue(
            method = "bobHurt",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/state/level/CameraEntityRenderState;hurtDir:F"))
    private float companion$fixedLegacyTilt(float original) {
        return CombatCompanion.enabled(Cosmetic.HURT_TILT) ? 0 : original;
    }

    @ModifyExpressionValue(
            method = "bobHurt",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"))
    private double companion$legacyTiltStrength(double original) {
        return CombatCompanion.enabled(Cosmetic.HURT_TILT) ? 1.0 : original;
    }

    @Inject(method = "bobView", at = @At("TAIL"))
    private void companion$verticalViewBob(
            CameraRenderState state, PoseStack pose, CallbackInfo ci) {
        if (!state.entityRenderState.isPlayer || !CombatCompanion.enabled(Cosmetic.HURT_TILT))
            return;
        LegacyCameraState camera = (LegacyCameraState) state;
        pose.mulPose(
                companion$rotation
                        .get()
                        .rotationX(camera.companion$cameraPitch() * Mth.DEG_TO_RAD));
    }
}
