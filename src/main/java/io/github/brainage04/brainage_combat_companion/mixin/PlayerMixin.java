package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "cannotAttackWithItem", at = @At("HEAD"), cancellable = true)
    private void companion$serverChargePermission(
            ItemStack stack, int tolerance, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == Minecraft.getInstance().player
                && CombatCompanion.POLICY.noAttackCooldown()) cir.setReturnValue(false);
    }
}
