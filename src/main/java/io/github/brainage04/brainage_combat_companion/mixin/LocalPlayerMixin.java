package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import io.github.brainage04.brainage_combat_companion.LegacyPicking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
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
