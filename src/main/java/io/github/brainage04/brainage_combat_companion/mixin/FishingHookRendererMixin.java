package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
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
            final Player owner,
            final float swing,
            final float partial,
            final CallbackInfoReturnable<Vec3> callback) {
        if (!CombatCompanion.enabled(EnumCosmetic.BOW_ROD_EAT)) {
            return;
        }
        final Minecraft client = Minecraft.getInstance();
        final boolean local = owner == client.player;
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
    private float companion$historicalSwingLookup(
            final double angle, final Operation<Float> original) {
        return CombatCompanion.enabled(EnumCosmetic.BOW_ROD_EAT)
                ? LegacyMath.sin((float) angle)
                : original.call(angle);
    }
}
