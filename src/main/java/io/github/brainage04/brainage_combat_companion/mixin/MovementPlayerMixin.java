package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class MovementPlayerMixin {
    @Unique private float companion$airSpeed = 0.02F;

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void companion$rememberAirSpeed(CallbackInfo callback) {
        if ((Object) this instanceof LocalPlayer player) {
            companion$airSpeed =
                    player.isSprinting() ? (float) ((double) 0.02F + (double) 0.02F * 0.3) : 0.02F;
        }
    }

    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float companion$legacyAirSpeed(float original) {
        return (Object) this instanceof LocalPlayer player
                        && CombatCompanion.POLICY.legacy()
                        && !player.getAbilities().flying
                ? companion$airSpeed
                : original;
    }
}
