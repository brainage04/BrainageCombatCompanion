package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat_companion.mixin.MthAccess;

/** Historical float indexing into the game's existing sine table. */
public final class LegacyMath {
    private static final float[] SIN = MthAccess.companion$sineTable();

    private LegacyMath() {}

    public static float sin(float value) {
        return SIN[(int) (value * 10430.378F) & 65535];
    }

    public static float cos(float value) {
        return SIN[(int) (value * 10430.378F + 16384.0F) & 65535];
    }
}
