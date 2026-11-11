package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyMath;
import io.github.brainage04.brainage_combat_companion.LegacyRodLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cosmetic only, so a renderer change logs a failed injection instead of taking the game down. */
@Mixin(FishingHookRenderer.class)
abstract class FishingHookRendererMixin {
    @Inject(method = "getPlayerHandPos", at = @At("HEAD"), cancellable = true, require = 0)
    private void companion$renderLineOnly(
            Player owner, float swing, float partial, CallbackInfoReturnable<Vec3> callback) {
        if (!CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)) return;
        Minecraft client = Minecraft.getInstance();
        boolean local = owner == client.player;
        callback.setReturnValue(
                LegacyRodLine.hand(
                        owner,
                        swing,
                        partial,
                        CombatCompanion.style17(),
                        local && client.options.getCameraType().isFirstPerson(),
                        local));
    }

    @WrapOperation(
            method =
                    "extractRenderState(Lnet/minecraft/world/entity/projectile/FishingHook;Lnet/minecraft/client/renderer/entity/state/FishingHookRenderState;F)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;sin(D)F"),
            require = 0)
    private float companion$historicalSwingLookup(double angle, Operation<Float> original) {
        return CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)
                ? LegacyMath.sin((float) angle)
                : original.call(angle);
    }
}
