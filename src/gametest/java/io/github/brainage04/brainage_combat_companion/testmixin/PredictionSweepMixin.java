package io.github.brainage04.brainage_combat_companion.testmixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.PredictionCapture;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PredictionSweepMixin {
    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/player/Player;isSweepAttack(ZZZ)Z"))
    private boolean companion$observeSweep(
            final Player player,
            final boolean charged,
            final boolean critical,
            final boolean sprinting,
            final Operation<Boolean> original) {
        final boolean sweep = original.call(player, charged, critical, sprinting);
        PredictionCapture.sweep = sweep;
        return sweep;
    }
}
