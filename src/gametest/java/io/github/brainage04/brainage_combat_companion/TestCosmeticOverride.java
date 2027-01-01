package io.github.brainage04.brainage_combat_companion;

import org.jetbrains.annotations.Nullable;

public final class TestCosmeticOverride {
    private static @Nullable Boolean sneak;

    private TestCosmeticOverride() {}

    public static void setSneak(final @Nullable Boolean enabled) {
        sneak = enabled;
    }

    public static @Nullable Boolean sneak(final EnumCosmetic feature) {
        return feature == EnumCosmetic.SNEAK ? sneak : null;
    }
}
