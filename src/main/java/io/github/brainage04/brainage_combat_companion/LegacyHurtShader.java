package io.github.brainage04.brainage_combat_companion;

import org.jspecify.annotations.Nullable;

/** Keeps the 1.8 combiner's float 0.3 weight instead of quantizing it to an RGBA8 alpha. */
public final class LegacyHurtShader {
    static final String NATIVE = "color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);";
    private static final String LEGACY =
            """
            float companionOverlayAlpha = overlayColor.a;
            if (overlayColor.r > 0.999 && overlayColor.g < 0.001 && overlayColor.b < 0.001
                    && abs(overlayColor.a - 128.0 / 255.0) < 0.001) {
                companionOverlayAlpha = 0.7;
            }
            color.rgb = mix(overlayColor.rgb, color.rgb, companionOverlayAlpha);
            """;
    private static volatile @Nullable String applied;

    private LegacyHurtShader() {}

    /** The source the game compiled with the historical weight, or {@code null} when unpatched. */
    public static @Nullable String applied() {
        return applied;
    }

    /** Patches the installed entity shader's overlay blend; an unrelated source is left alone. */
    public static String apply(String source) {
        if (source == null) return null;
        if (!source.contains(NATIVE)) {
            applied = null;
            return source;
        }
        applied = source.replace(NATIVE, LEGACY);
        return applied;
    }
}
