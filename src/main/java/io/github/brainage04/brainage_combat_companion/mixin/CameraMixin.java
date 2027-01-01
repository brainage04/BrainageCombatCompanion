package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCameraMotionExtension;
import io.github.brainage04.brainage_combat_companion.LegacyCameraStateExtension;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import io.github.brainage04.brainage_combat_companion.LegacySneakEyeExtension;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Unique private static final float brainage_combat_companion$SETTLED_EYE_HEIGHT = 0.01F;

    @Shadow private Entity entity;
    @Shadow private float eyeHeight;
    @Shadow private float eyeHeightOld;

    @Unique private @Nullable LocalPlayer brainage_combat_companion$vanillaView;

    @Inject(method = "tick", at = @At("TAIL"))
    private void companion$renderSneak(final CallbackInfo ci) {
        if (!(this.entity instanceof LocalPlayer player)) {
            this.brainage_combat_companion$vanillaView = null;
            return;
        }
        if (LegacyMovement.vanillaSwim(player)) {
            this.brainage_combat_companion$vanillaView = player;
        } else if (this.brainage_combat_companion$vanillaView != player
                || Math.abs(player.getEyeHeight() - this.eyeHeight)
                                + Math.abs(this.eyeHeight - this.eyeHeightOld)
                        < brainage_combat_companion$SETTLED_EYE_HEIGHT) {
            this.brainage_combat_companion$vanillaView = null;
        }
        if (this.brainage_combat_companion$vanillaView == null
                && CombatCompanion.enabled(EnumCosmetic.SNEAK)
                && (player.isCrouching() || player.onGround())) {
            this.eyeHeight = player.getEyeHeight();
            this.eyeHeightOld = this.eyeHeight;
        }
    }

    @Inject(method = "reset", at = @At("TAIL"))
    private void companion$forgetPlayer(final CallbackInfo ci) {
        this.brainage_combat_companion$vanillaView = null;
    }

    @WrapOperation(
            method = "alignWithEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V"))
    private void companion$historicalEyePosition(
            final Camera camera,
            final double x,
            final double y,
            final double z,
            final Operation<Void> original,
            final float partialTick) {
        final boolean legacyEye =
                LegacySneakEyeExtension.brainage_combat_companion$enabled(this.entity)
                        && this.brainage_combat_companion$vanillaView != this.entity;
        final double eyeY =
                legacyEye
                        ? this.entity.yo
                                + (this.entity.getY() - this.entity.yo) * partialTick
                                + ((LegacySneakEyeExtension) this.entity)
                                        .brainage_combat_companion$eyeHeight(partialTick)
                        : y;
        original.call(camera, x, eyeY, z);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void companion$extractLegacyPitch(
            final CameraRenderState state, final DeltaTracker deltaTracker, final CallbackInfo ci) {
        ((LegacyCameraStateExtension) state)
                .brainage_combat_companion$cameraPitch(
                        this.entity instanceof LegacyCameraMotionExtension motion
                                ? motion.brainage_combat_companion$cameraPitch(
                                        deltaTracker.getGameTimeDeltaPartialTick(true))
                                : 0);
    }
}
