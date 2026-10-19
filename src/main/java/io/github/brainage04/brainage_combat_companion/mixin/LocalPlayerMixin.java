package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyPicking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @ModifyReturnValue(
            method = {"shouldStopRunSprinting", "shouldStopSwimSprinting"},
            at = @At("RETURN"))
    private boolean companion$legacyUseStopsSprint(boolean original) {
        return original
                || CombatCompanion.POLICY.legacy() && ((LocalPlayer) (Object) this).isUsingItem();
    }

    @WrapOperation(
            method = "modifyInput",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/player/LocalPlayer;isMovingSlowly()Z"))
    private boolean companion$legacySneakInput(LocalPlayer player, Operation<Boolean> original) {
        return CombatCompanion.POLICY.legacy()
                ? player.input.keyPresses.shift()
                : original.call(player);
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
