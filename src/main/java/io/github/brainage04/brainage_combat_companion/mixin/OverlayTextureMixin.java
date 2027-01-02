package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
    @Unique private static final int brainage_combat_companion$HURT_OVERLAY_ROWS = 8;
    @Unique private static final int brainage_combat_companion$OVERLAY_TEXTURE_SIZE = 16;
    @Unique private static final int brainage_combat_companion$LEGACY_HURT_COLOR = 0xFFFF0000;
    @Unique private static final float brainage_combat_companion$WHITE_FLASH_STEPS = 15.0F;
    @Unique private static final float brainage_combat_companion$WHITE_FLASH_SCALE = 0.75F;
    @Unique private static final float brainage_combat_companion$BYTE_MAX = 255.0F;
    @Unique private GpuTextureView brainage_combat_companion$legacyTextureView;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void companion$createLegacyOverlay(final CallbackInfo ci) {
        final GpuDevice device = RenderSystem.getDevice();
        final GpuTexture texture =
                device.createTexture(
                        () -> "Brainage Legacy Entity Color Overlay",
                        GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                        GpuFormat.RGBA8_UNORM,
                        brainage_combat_companion$OVERLAY_TEXTURE_SIZE,
                        brainage_combat_companion$OVERLAY_TEXTURE_SIZE,
                        1,
                        1);
        this.brainage_combat_companion$legacyTextureView = device.createTextureView(texture);
        try (NativeImage pixels =
                new NativeImage(
                        brainage_combat_companion$OVERLAY_TEXTURE_SIZE,
                        brainage_combat_companion$OVERLAY_TEXTURE_SIZE,
                        false)) {
            for (int y = 0; y < brainage_combat_companion$OVERLAY_TEXTURE_SIZE; y++) {
                for (int x = 0; x < brainage_combat_companion$OVERLAY_TEXTURE_SIZE; x++) {
                    if (y < brainage_combat_companion$HURT_OVERLAY_ROWS) {
                        pixels.setPixel(x, y, brainage_combat_companion$LEGACY_HURT_COLOR);
                    } else {
                        final int alpha =
                                (int)
                                        ((1.0F
                                                        - (float) x
                                                                / brainage_combat_companion$WHITE_FLASH_STEPS
                                                                * brainage_combat_companion$WHITE_FLASH_SCALE)
                                                * brainage_combat_companion$BYTE_MAX);
                        pixels.setPixel(x, y, ARGB.white(alpha));
                    }
                }
            }
            pixels.writeToGpuTexture(device.createCommandEncoder(), texture);
        } finally {
            texture.close();
        }
    }

    @Inject(method = "getTextureView", at = @At("HEAD"), cancellable = true, require = 0)
    private void companion$hurtComposition(final CallbackInfoReturnable<GpuTextureView> cir) {
        if (CombatCompanion.enabled(EnumCosmetic.ARMOUR_TINT)
                && this.brainage_combat_companion$legacyTextureView != null) {
            cir.setReturnValue(this.brainage_combat_companion$legacyTextureView);
        }
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void companion$closeLegacyOverlay(final CallbackInfo ci) {
        if (this.brainage_combat_companion$legacyTextureView != null) {
            this.brainage_combat_companion$legacyTextureView.close();
        }
    }
}
