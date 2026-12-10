package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Cosmetic only, so a HUD change logs a failed injection instead of taking the game down. */
@Mixin(Hud.class)
abstract class HudMixin {
    @ModifyExpressionValue(
            method = {"extractCrosshair", "extractItemHotbar"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"),
            require = 0)
    private Object companion$hideOnlyIndicator(final Object original) {
        return original instanceof AttackIndicatorStatus
                        && CombatCompanion.enabled(EnumCosmetic.COOLDOWN_HUD)
                ? AttackIndicatorStatus.OFF
                : original;
    }
}
