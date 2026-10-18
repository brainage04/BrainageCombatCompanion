package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.RenderEvidence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the GameTest jar contains this fixed-time screenshot fixture. */
@Mixin(GameRenderer.class)
abstract class RenderFrameMixin {
    @Inject(method = "extract", at = @At("HEAD"))
    private void companion$emptyChargeFrame(CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (RenderEvidence.emptyChargeFrame && player != null) player.resetAttackStrengthTicker();
    }
}
