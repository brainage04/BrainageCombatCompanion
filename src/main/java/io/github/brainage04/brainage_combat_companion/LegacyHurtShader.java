package io.github.brainage04.brainage_combat_companion;

import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
    private static final Logger LOGGER = LoggerFactory.getLogger("BrainageCombatCompanion");
    private static final AtomicBoolean REPORTED = new AtomicBoolean();
    private static volatile @Nullable String applied;

    private LegacyHurtShader() {}

    public static @Nullable String applied() {
        return applied;
    }

    // ShaderManager.getShader runs on worker threads (ShaderManager.java:299), so never cache.
    public static String apply(final String source) {
        if (source == null) {
            return null;
        }
        if (!source.contains(NATIVE)) {
            if (REPORTED.compareAndSet(false, true)) {
                LOGGER.warn(
                        "The installed entity shader no longer contains '{}'; the historical hurt tint keeps the modern weight.",
                        NATIVE);
            }
            applied = null;
            return source;
        }
        applied = source.replace(NATIVE, LEGACY);
        return applied;
    }
}
