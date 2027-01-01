package io.github.brainage04.brainage_combat_companion.testmixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.PacketAudit;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractSoundInstance.class)
public abstract class SoundAuditMixin {
    @WrapOperation(
            method = "getOrResolve",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/sounds/SoundManager;getSoundEvent(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/sounds/WeighedSoundEvents;"))
    private WeighedSoundEvents companion$auditResolvedEvent(
            final SoundManager manager,
            final Identifier identifier,
            final Operation<WeighedSoundEvents> original) {
        PacketAudit.lastSound = identifier;
        return original.call(manager, identifier);
    }

    @Inject(method = "getOrResolve", at = @At("RETURN"))
    private void companion$auditIntentionalSilence(
            final SoundManager manager, final CallbackInfoReturnable<WeighedSoundEvents> result) {
        if (result.getReturnValue() == SoundManager.INTENTIONALLY_EMPTY_SOUND_EVENT) {
            PacketAudit.lastSound = SoundManager.INTENTIONALLY_EMPTY_SOUND_LOCATION;
        }
    }
}
