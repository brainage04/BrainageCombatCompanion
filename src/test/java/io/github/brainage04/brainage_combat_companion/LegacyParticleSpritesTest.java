package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.Test;

class LegacyParticleSpritesTest {
    /** The generated sprite differs from the installed one in exactly the historical pixel. */
    @Test
    void theHistoricalSpriteAddsTheOneOpaqueWhitePixel() throws IOException {
        try (InputStream input = vanillaCritical()) {
            assertNotNull(input, "The installed vanilla critical sprite must be on the classpath");
            try (NativeImage image = NativeImage.read(input)) {
                final int width = image.getWidth();
                final int height = image.getHeight();
                final int[] before = new int[width * height];
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        before[x + y * width] = image.getPixel(x, y);
                    }
                }
                LegacyParticleSprites.patch(image);
                assertEquals(-1, image.getPixel(6, 5));
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        if (x == 6 && y == 5) {
                            continue;
                        }
                        assertEquals(before[x + y * width], image.getPixel(x, y), x + "," + y);
                    }
                }
            }
        }
    }

    /** Patching is idempotent: a second reload must not change the sprite again. */
    @Test
    void patchingTwiceKeepsTheSameSprite() throws IOException {
        try (InputStream input = vanillaCritical();
                NativeImage image = NativeImage.read(input)) {
            LegacyParticleSprites.patch(image);
            final int[] once = new int[image.getWidth() * image.getHeight()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    once[x + y * image.getWidth()] = image.getPixel(x, y);
                }
            }
            LegacyParticleSprites.patch(image);
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    assertEquals(once[x + y * image.getWidth()], image.getPixel(x, y), x + "," + y);
                }
            }
        }
    }

    private static InputStream vanillaCritical() {
        return LegacyParticleSpritesTest.class.getResourceAsStream(
                "/assets/minecraft/textures/particle/critical_hit.png");
    }
}
