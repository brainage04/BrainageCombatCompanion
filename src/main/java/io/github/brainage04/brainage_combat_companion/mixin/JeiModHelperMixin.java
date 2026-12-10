package io.github.brainage04.brainage_combat_companion.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Supplies BM's display name only when JEI cannot read an installed BM mod's metadata.
 *
 * <p>JEI is optional and this target is its internal helper, so the injector is not required: a JEI
 * update that renames it must degrade to JEI's own "unknown mod" label, not stop the game.
 */
@Pseudo
@Mixin(targets = "mezz.jei.fabric.platform.ModHelper", remap = false)
abstract class JeiModHelperMixin {
    @Inject(
            method = "computeModNameForModId(Ljava/lang/String;)Ljava/lang/String;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void companion$serverRecipeName(
            final String modId, final CallbackInfoReturnable<String> cir) {
        if (modId.equals("skyport_minigames")
                && !FabricLoader.getInstance().isModLoaded("skyport_minigames")) {
            cir.setReturnValue("Skyport Minigames");
        }
    }
}
