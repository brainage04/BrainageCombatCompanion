package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCameraStateExtension;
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
    private static final ThreadLocal<Quaternionf> brainage_combat_companion$rotation =
            ThreadLocal.withInitial(Quaternionf::new);

    @ModifyExpressionValue(
            method = "bobHurt",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/state/level/CameraEntityRenderState;hurtDir:F"),
            require = 0)
    private float companion$fixedLegacyTilt(final float original) {
        return CombatCompanion.enabled(EnumCosmetic.HURT_TILT) ? 0 : original;
    }

    @ModifyExpressionValue(
            method = "bobHurt",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"),
            require = 0)
    private double companion$legacyTiltStrength(final double original) {
        return CombatCompanion.enabled(EnumCosmetic.HURT_TILT) ? 1.0 : original;
    }

    @Inject(method = "bobView", at = @At("TAIL"), require = 0)
    private void companion$verticalViewBob(
            final CameraRenderState state, final PoseStack pose, final CallbackInfo ci) {
        if (!state.entityRenderState.isPlayer || !CombatCompanion.enabled(EnumCosmetic.HURT_TILT)) {
            return;
        }
        final LegacyCameraStateExtension camera = (LegacyCameraStateExtension) state;
        pose.rotate(
                brainage_combat_companion$rotation
                        .get()
                        .rotationX(
                                camera.brainage_combat_companion$cameraPitch() * Mth.DEG_TO_RAD));
    }
}
