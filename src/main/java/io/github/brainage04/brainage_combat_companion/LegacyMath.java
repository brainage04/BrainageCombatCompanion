package io.github.brainage04.brainage_combat_companion;

/**
 * Historical float indexing into a sine table with the same values as vanilla's {@code Mth} table.
 * The table is built here rather than read from {@code Mth}, because client mods such as Lithium
 * replace vanilla's lookup and can leave its table field unset.
 */
public final class LegacyMath {
    private static final float[] SIN = new float[65536];

    static {
        for (int i = 0; i < SIN.length; i++) {
            SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0);
        }
    }

    private LegacyMath() {}

    public static float sin(float value) {
        return SIN[(int) (value * 10430.378F) & 65535];
    }

    public static float cos(float value) {
        return SIN[(int) (value * 10430.378F + 16384.0F) & 65535];
    }
}
