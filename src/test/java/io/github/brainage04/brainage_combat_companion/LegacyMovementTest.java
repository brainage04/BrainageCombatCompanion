package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class LegacyMovementTest {
    @Test
    void removesEachSignedSubthresholdComponent() {
        for (double value : new double[] {0.0, 0.001, 0.003, 0.004, Math.nextDown(0.005)}) {
            assertEquals(0.0, LegacyMovement.cutoff(value));
            assertEquals(0.0, LegacyMovement.cutoff(-value));
        }
    }

    @Test
    void preservesTheExactBoundaryAndLargerMotion() {
        for (double value : new double[] {0.005, Math.nextUp(0.005), 0.01, 0.4, 0.9}) {
            assertEquals(value, LegacyMovement.cutoff(value));
            assertEquals(-value, LegacyMovement.cutoff(-value));
        }
    }
}
