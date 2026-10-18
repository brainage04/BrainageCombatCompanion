package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow
    protected abstract boolean startAttack();

    @WrapOperation(
            method = "handleKeybinds",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"))
    private boolean companion$discardedUseClick(KeyMapping key, Operation<Boolean> original) {
        boolean clicked = original.call(key);
        Minecraft client = (Minecraft) (Object) this;
        if (clicked
                && key == client.options.keyAttack
                && client.player != null
                && client.player.isUsingItem()) {
            if (CombatCompanion.enabled(Cosmetic.BLOCK_HIT)
                    || CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)) CombatCompanion.SWING.click();
            // Only an entity attack is agreed. Never mine blocks while using or replace targeting.
            if (CombatCompanion.POLICY.attackWhileUsing()
                    && client.hitResult instanceof EntityHitResult) startAttack();
        }
        return clicked;
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void companion$worldReplacement(CallbackInfo ci) {
        CombatCompanion.resetConnection();
    }
}
