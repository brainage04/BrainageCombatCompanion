package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSoundInstance.class)
abstract class AbstractSoundInstanceMixin {
    private static final Identifier THROW =
            Identifier.withDefaultNamespace("entity.snowball.throw");
    private static final Identifier RETRIEVE =
            Identifier.withDefaultNamespace("entity.item.pickup");

    @ModifyExpressionValue(
            method = "resolve",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/resources/sounds/AbstractSoundInstance;identifier:Lnet/minecraft/resources/Identifier;"))
    private Identifier companion$existingSoundOnly(Identifier identifier) {
        if (!CombatCompanion.enabled(Cosmetic.SOUNDS)
                || !identifier.getNamespace().equals("minecraft")) return identifier;
        String path = identifier.getPath();
        if (path.equals("entity.player.attack.strong")
                || path.equals("entity.player.attack.weak")
                || path.equals("entity.player.attack.sweep")
                || path.equals("entity.player.attack.knockback")
                || path.equals("entity.player.attack.nodamage")
                || path.equals("entity.player.attack.crit")) {
            return SoundManager.INTENTIONALLY_EMPTY_SOUND_LOCATION;
        }
        if (path.equals("entity.fishing_bobber.throw")) return THROW;
        if (path.equals("entity.fishing_bobber.retrieve")) return RETRIEVE;
        return identifier;
    }
}
