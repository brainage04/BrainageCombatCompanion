package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import io.github.brainage04.brainage_combat_companion.LegacyPicking;
import io.github.brainage04.brainage_combat_companion.LegacySneakEye;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin implements LegacySneakEye {
    @Unique private float companion$sneakOffset;
    @Unique private float companion$previousSneakOffset;

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void companion$advanceSneakEye(CallbackInfo callback) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        companion$previousSneakOffset = companion$sneakOffset;
        if (!LegacySneakEye.enabled(player)) {
            companion$sneakOffset = 0;
            companion$previousSneakOffset = 0;
            return;
        }
        if (player.input.keyPresses.shift() && companion$sneakOffset < 0.2F)
            companion$sneakOffset = 0.2F;
        companion$sneakOffset *= 0.4F;
    }

    @Override
    public double companion$eyeHeight(float partialTick) {
        return (double) 1.62F
                - (companion$previousSneakOffset
                        + ((double) companion$sneakOffset - companion$previousSneakOffset)
                                * partialTick);
    }

    @ModifyReturnValue(
            method = {"shouldStopRunSprinting", "shouldStopSwimSprinting"},
            at = @At("RETURN"))
    private boolean companion$legacyUseStopsSprint(boolean original) {
        return original
                || CombatCompanion.POLICY.legacy() && ((LocalPlayer) (Object) this).isUsingItem();
    }

    @Inject(method = "modifyInput", at = @At("HEAD"), cancellable = true)
    private void companion$legacyInput(Vec2 input, CallbackInfoReturnable<Vec2> callback) {
        if (CombatCompanion.POLICY.legacy())
            callback.setReturnValue(LegacyMovement.input((LocalPlayer) (Object) this));
    }

    @Inject(method = "raycastHitResult", at = @At("HEAD"), cancellable = true)
    private void companion$legacyPicking(
            float partial, Entity camera, CallbackInfoReturnable<HitResult> callback) {
        if (CombatCompanion.POLICY.legacy()) {
            callback.setReturnValue(
                    LegacyPicking.pick(
                            (LocalPlayer) (Object) this,
                            camera,
                            partial,
                            CombatCompanion.POLICY.mode().equals("1.7")));
        }
    }
}
