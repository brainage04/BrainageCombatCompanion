package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class LegacyHurtShaderTest {
    @Test
    void theHistoricalAlphaReplacesTheQuantizedBlend() {
        final String source =
                "void baseline() {\n    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);\n}\n";
        final String patched = LegacyHurtShader.apply(source);
        assertTrue(patched.contains("companionOverlayAlpha = 0.7"));
        assertFalse(patched.contains(LegacyHurtShader.NATIVE));
        assertNotEquals(source, patched);
        assertEquals(patched, LegacyHurtShader.applied());
    }

    @Test
    void aShaderWithoutTheBlendIsLeftAlone() {
        final String source = "void baseline() {\n}\n";
        assertEquals(source, LegacyHurtShader.apply(source));
    }

    @Test
    void anAbsentSourceStaysAbsent() {
        assertNull(LegacyHurtShader.apply(null));
    }

    /** The pinned pattern must still exist in the shader this Minecraft version ships. */
    @Test
    void theInstalledEntityShaderStillCarriesTheBlend() throws IOException {
        try (InputStream input =
                LegacyHurtShaderTest.class.getResourceAsStream(
                        "/assets/minecraft/shaders/core/entity.fsh")) {
            assertNotNull(input, "The installed entity fragment shader must be on the classpath");
            final String source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(
                    source.contains(LegacyHurtShader.NATIVE),
                    "The 1.8 hurt-tint patch no longer matches the installed entity shader");
        }
    }
}
