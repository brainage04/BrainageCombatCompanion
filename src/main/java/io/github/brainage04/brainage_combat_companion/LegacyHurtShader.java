package io.github.brainage04.brainage_combat_companion;

import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
    private static final Logger LOGGER = LoggerFactory.getLogger("BrainageCombatCompanion");
    private static final AtomicBoolean REPORTED = new AtomicBoolean();
    private static volatile @Nullable String applied;

    private LegacyHurtShader() {}

    /** The source the game compiled with the historical weight, or {@code null} when unpatched. */
    public static @Nullable String applied() {
        return applied;
    }

    /**
     * Patches the installed entity shader's overlay blend. A shader that no longer carries the
     * native line is left alone and reported once: silently losing the 1.8 weight would leave no
     * trace of why the hurt tint looks modern.
     *
     * <p>ShaderManager asks for the source from several worker threads at once while it compiles
     * the entity pipelines, so it caches nothing between calls: the result depends only on {@code
     * source}, and a source vanilla found never comes back {@code null}.
     */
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
