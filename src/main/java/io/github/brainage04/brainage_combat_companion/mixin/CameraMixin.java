package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCameraMotion;
import io.github.brainage04.brainage_combat_companion.LegacyCameraState;
import io.github.brainage04.brainage_combat_companion.LegacySneakEye;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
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

    @WrapOperation(
            method = "alignWithEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V"))
    private void companion$historicalEyePosition(
            Camera camera,
            double x,
            double y,
            double z,
            Operation<Void> original,
            float partialTick) {
        if (LegacySneakEye.enabled(entity)) {
            y =
                    entity.yo
                            + (entity.getY() - entity.yo) * partialTick
                            + ((LegacySneakEye) entity).companion$eyeHeight(partialTick);
        }
        original.call(camera, x, y, z);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void companion$extractLegacyPitch(
            CameraRenderState state, DeltaTracker deltaTracker, CallbackInfo ci) {
        ((LegacyCameraState) state)
                .companion$cameraPitch(
                        entity instanceof LegacyCameraMotion motion
                                ? motion.companion$cameraPitch(
                                        deltaTracker.getGameTimeDeltaPartialTick(true))
                                : 0);
    }
}
