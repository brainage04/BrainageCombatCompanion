package io.github.brainage04.brainage_combat_companion;

/** Historical movement rules shared by the two legacy clients. */
public final class LegacyMovement {
    private LegacyMovement() {}

    public static double cutoff(double component) {
        return Math.abs(component) < 0.005 ? 0.0 : component;
    }
}
