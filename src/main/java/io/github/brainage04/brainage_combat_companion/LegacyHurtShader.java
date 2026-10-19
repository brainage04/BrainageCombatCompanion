package io.github.brainage04.brainage_combat_companion;

/** Keeps the 1.8 combiner's float 0.3 weight instead of quantizing it to an RGBA8 alpha. */
public final class LegacyHurtShader {
    private static final String NATIVE =
            "color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);";
    private static final String LEGACY =
            """
            float companionOverlayAlpha = overlayColor.a;
            if (overlayColor.r > 0.999 && overlayColor.g < 0.001 && overlayColor.b < 0.001
                    && abs(overlayColor.a - 128.0 / 255.0) < 0.001) {
                companionOverlayAlpha = 0.7;
            }
            color.rgb = mix(overlayColor.rgb, color.rgb, companionOverlayAlpha);
            """;

    private LegacyHurtShader() {}

    public static String apply(String source) {
        return source == null ? null : source.replace(NATIVE, LEGACY);
    }
}
