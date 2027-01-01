package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import io.github.brainage04.brainage_combat_companion.TestCosmeticOverride;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CombatCompanion.class)
abstract class CombatCompanionProbeMixin {
    @Inject(method = "enabled", at = @At("HEAD"), cancellable = true)
    private static void companion$overrideCosmetic(
            final EnumCosmetic feature, final CallbackInfoReturnable<Boolean> callback) {
        final Boolean override = TestCosmeticOverride.sneak(feature);
        if (override != null) {
            callback.setReturnValue(override);
        }
    }
}
