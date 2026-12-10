package io.github.brainage04.brainage_combat_companion;

/**
 * Historical float indexing into a sine table with the same values as vanilla's {@code Mth} table.
 * The table is built here rather than read from {@code Mth}, because client mods such as Lithium
 * replace vanilla's lookup and can leave its table field unset.
 */
public final class LegacyMath {
    private static final int SIN_TABLE_SIZE = 65536;
    private static final double SIN_TABLE_SIZE_DOUBLE = 65536.0;
    private static final int SIN_TABLE_MASK = 65535;
    private static final float RAD_TO_INDEX = 10430.378F;
    private static final float COS_PHASE_OFFSET = 16384.0F;
    private static final float[] SIN = new float[SIN_TABLE_SIZE];

    static {
        for (int i = 0; i < SIN.length; i++) {
            SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / SIN_TABLE_SIZE_DOUBLE);
        }
    }

    private LegacyMath() {}

    public static float sin(final float value) {
        return SIN[(int) (value * RAD_TO_INDEX) & SIN_TABLE_MASK];
    }

    public static float cos(final float value) {
        return SIN[(int) (value * RAD_TO_INDEX + COS_PHASE_OFFSET) & SIN_TABLE_MASK];
    }
}
