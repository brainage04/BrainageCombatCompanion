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

/** Cosmetic only, so a camera-renderer change logs a failed injection instead of a crash. */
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
                                    "Lnet/minecraft/client/renderer/state/level/CameraEntityRenderState;hurtDir:F"),
            require = 0)
    private float companion$fixedLegacyTilt(float original) {
        return CombatCompanion.enabled(Cosmetic.HURT_TILT) ? 0 : original;
    }

    @ModifyExpressionValue(
            method = "bobHurt",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"),
            require = 0)
    private double companion$legacyTiltStrength(double original) {
        return CombatCompanion.enabled(Cosmetic.HURT_TILT) ? 1.0 : original;
    }

    @Inject(method = "bobView", at = @At("TAIL"), require = 0)
    private void companion$verticalViewBob(
            CameraRenderState state, PoseStack pose, CallbackInfo ci) {
        if (!state.entityRenderState.isPlayer || !CombatCompanion.enabled(Cosmetic.HURT_TILT))
            return;
        LegacyCameraState camera = (LegacyCameraState) state;
        pose.rotate(
                companion$rotation
                        .get()
                        .rotationX(camera.companion$cameraPitch() * Mth.DEG_TO_RAD));
    }
}
