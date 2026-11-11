package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyHandPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Historical hand swap and equip animation state for the first-person hands. */
@Mixin(FirstPersonHandsAndItems.class)
abstract class FirstPersonHandsAndItemsMixin {
    @ModifyExpressionValue(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
    private float companion$renderCharge(float original) {
        return CombatCompanion.enabled(Cosmetic.ITEM_POSITIONS) ? 1 : original;
    }

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void companion$useEquip(InteractionHand hand, CallbackInfo ci) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (hand == InteractionHand.MAIN_HAND
                && player != null
                && CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)
                && LegacyHandPose.supported(player.getMainHandItem())) ci.cancel();
    }
}
