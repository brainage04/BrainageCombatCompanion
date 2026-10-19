package io.github.brainage04.brainage_combat_companion;

/** Test-only counters for the actual attack path's particle dispatch and sweep decision. */
public final class PredictionCapture {
    public static int critical;
    public static int enchanted;
    public static boolean sweep;

    private PredictionCapture() {}

    public static void reset() {
        critical = 0;
        enchanted = 0;
        sweep = false;
    }
}
