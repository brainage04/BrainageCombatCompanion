package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BoatDropSpeedTest {
    private static final double TAKEOFF = 1.5;

    @Test
    void zeroKeepsTheTakeOffSpeedForTheWholeFall() {
        for (int ticks = 1; ticks <= 40; ticks++) {
            assertEquals(TAKEOFF, BoatDropSpeed.held(TAKEOFF, ticks, 0), 1e-9, "at " + ticks);
        }
    }

    @Test
    void aHundredIsVanillasOwnDecay() {
        for (int ticks = 1; ticks <= 40; ticks++) {
            assertEquals(
                    BoatDropSpeed.vanillaSpeed(TAKEOFF, ticks),
                    BoatDropSpeed.held(TAKEOFF, ticks, 100),
                    1e-9,
                    "at " + ticks);
        }
        assertEquals(0.4 + 1.1 * Math.pow(0.9, 24), BoatDropSpeed.held(TAKEOFF, 24, 100), 1e-9);
    }

    @Test
    void halfSharesTheLossWithVanilla() {
        for (int ticks = 1; ticks <= 40; ticks++) {
            double held = BoatDropSpeed.held(TAKEOFF, ticks, 50);
            double vanilla = BoatDropSpeed.vanillaSpeed(TAKEOFF, ticks);
            assertEquals((TAKEOFF + vanilla) / 2.0, held, 1e-9, "at " + ticks);
            assertTrue(vanilla < held && held < TAKEOFF, "between vanilla and the take-off");
        }
    }

    @Test
    void aSlowerBoatIsNotGivenSpeedItNeverHad() {
        // Below the speed the throttle alone holds, vanilla speeds the boat up in the air.
        assertTrue(BoatDropSpeed.vanillaSpeed(0.2, 1) > 0.2);
        assertEquals(0.2, BoatDropSpeed.held(0.2, 1, 0), 1e-9);
        assertEquals(0.2, BoatDropSpeed.held(0.2, 40, 0), 1e-9);
        assertEquals(
                BoatDropSpeed.vanillaSpeed(0.2, 40), BoatDropSpeed.held(0.2, 40, 100), 1e-9);
    }

    @Test
    void theHeldSpeedNeverPassesTheTopSpeed() {
        assertEquals(3.6, BoatDropSpeed.held(3.6, 10, 0), 1e-9);
        assertEquals(4.0, BoatDropSpeed.vanillaSpeed(4.0, 0), 1e-9);
        assertEquals(3.6, BoatDropSpeed.held(4.0, 1, 0), 1e-9);
    }

    @Test
    void everyTickOfAPercentageRisesOrFallsWithIt() {
        for (int ticks = 1; ticks <= 20; ticks += 4) {
            double previous = Double.NaN;
            for (int percent = 0; percent <= 100; percent += 25) {
                double held = BoatDropSpeed.held(TAKEOFF, ticks, percent);
                assertTrue(Double.isNaN(previous) || held <= previous, "at " + ticks);
                previous = held;
            }
        }
    }
}
