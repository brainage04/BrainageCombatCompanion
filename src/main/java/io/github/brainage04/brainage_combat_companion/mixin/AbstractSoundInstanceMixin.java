package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.brainage_combat_companion.LegacySounds;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSoundInstance.class)
abstract class AbstractSoundInstanceMixin {
    @ModifyExpressionValue(
            method = "resolveAndSelectSound",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/resources/sounds/AbstractSoundInstance;identifier:Lnet/minecraft/resources/Identifier;"))
    private Identifier companion$existingSoundOnly(final Identifier identifier) {
        return LegacySounds.resolve(identifier);
    }
}
