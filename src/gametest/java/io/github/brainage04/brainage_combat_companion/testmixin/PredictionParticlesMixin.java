package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.PredictionCapture;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class PredictionParticlesMixin {
    @Inject(method = "crit", at = @At("HEAD"))
    private void companion$observeCritical(final Entity target, final CallbackInfo callback) {
        PredictionCapture.critical++;
    }

    @Inject(method = "magicCrit", at = @At("HEAD"))
    private void companion$observeEnchanted(final Entity target, final CallbackInfo callback) {
        PredictionCapture.enchanted++;
    }
}
