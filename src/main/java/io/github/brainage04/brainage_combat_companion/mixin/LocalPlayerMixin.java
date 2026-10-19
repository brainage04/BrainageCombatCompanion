package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @ModifyReturnValue(
            method = {"shouldStopRunSprinting", "shouldStopSwimSprinting"},
            at = @At("RETURN"))
    private boolean companion$legacyUseStopsSprint(boolean original) {
        return original
                || CombatCompanion.POLICY.legacy() && ((LocalPlayer) (Object) this).isUsingItem();
    }
}
