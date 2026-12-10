package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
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
    @Unique private static final int brainage_combat_companion$HURT_OVERLAY_ROWS = 8;
    @Unique private static final int brainage_combat_companion$OVERLAY_TEXTURE_WIDTH = 16;
    @Shadow @Final private DynamicTexture texture;
    @Unique private int brainage_combat_companion$legacyStyle;

    @Inject(method = "getTextureView", at = @At("HEAD"), require = 0)
    private void companion$hurtComposition(final CallbackInfoReturnable<GpuTextureView> cir) {
        final int style =
                !CombatCompanion.enabled(EnumCosmetic.ARMOUR_TINT)
                        ? 0
                        : CombatCompanion.style17() ? 1 : 2;
        if (this.brainage_combat_companion$legacyStyle == style) {
            return;
        }
        this.brainage_combat_companion$legacyStyle = style;
        final NativeImage pixels = this.texture.getPixels();
        final int color = style == 1 ? 0xFFFF0000 : style == 2 ? 0x80FF0000 : 0xB2FF0000;
        for (int y = 0; y < brainage_combat_companion$HURT_OVERLAY_ROWS; y++) {
            for (int x = 0; x < brainage_combat_companion$OVERLAY_TEXTURE_WIDTH; x++) {
                pixels.setPixel(x, y, color);
            }
        }
        this.texture.upload();
    }
}
