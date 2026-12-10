package io.github.brainage04.brainage_combat_companion.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeAccessMixin {
    /** The five-tick pause after a block breaks, before the next dig may start. */
    @Accessor("destroyDelay")
    int companion$destroyDelay();
}
