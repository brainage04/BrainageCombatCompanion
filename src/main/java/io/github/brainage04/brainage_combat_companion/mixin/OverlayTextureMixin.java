package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The legacy marker is decoded by the entity shader without changing modern or white overlays. */
/** Cosmetic only, so a texture change logs a failed injection instead of taking the game down. */
@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
    @Shadow @Final private DynamicTexture texture;
    @Unique private int companion$legacyStyle;

    @Inject(method = "getTextureView", at = @At("HEAD"), require = 0)
    private void companion$hurtComposition(CallbackInfoReturnable<GpuTextureView> cir) {
        int style =
                !CombatCompanion.enabled(Cosmetic.ARMOUR_TINT)
                        ? 0
                        : CombatCompanion.style17() ? 1 : 2;
        if (companion$legacyStyle == style) return;
        companion$legacyStyle = style;
        NativeImage pixels = texture.getPixels();
        int color = style == 1 ? 0xFFFF0000 : style == 2 ? 0x80FF0000 : 0xB2FF0000;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) pixels.setPixel(x, y, color);
        }
        texture.upload();
    }
}
