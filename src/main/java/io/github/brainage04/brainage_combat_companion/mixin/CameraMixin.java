package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCameraMotion;
import io.github.brainage04.brainage_combat_companion.LegacyCameraState;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private Entity entity;
    @Shadow private float eyeHeight;
    @Shadow private float eyeHeightOld;

    @Inject(method = "tick", at = @At("TAIL"))
    private void companion$renderSneak(CallbackInfo ci) {
        if (entity instanceof LocalPlayer player
                && CombatCompanion.enabled(Cosmetic.SNEAK)
                && (player.isCrouching() || player.onGround())) {
            eyeHeight = player.getEyeHeight();
            eyeHeightOld = eyeHeight;
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void companion$extractLegacyPitch(
            CameraRenderState state, float partialTick, CallbackInfo ci) {
        ((LegacyCameraState) state)
                .companion$cameraPitch(
                        entity instanceof LegacyCameraMotion motion
                                ? motion.companion$cameraPitch(partialTick)
                                : 0);
    }
}
