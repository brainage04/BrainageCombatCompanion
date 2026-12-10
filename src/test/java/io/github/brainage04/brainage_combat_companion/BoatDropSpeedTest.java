package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainage_combat_companion.BoatDropSpeed.Fall;
import org.junit.jupiter.api.Test;

class BoatDropSpeedTest {
    private static final double TAKEOFF = 1.5;

    /** Vanilla's first move in the air from {@link #TAKEOFF}. */
    private static final double FIRST_MOVE = Fall.vanillaSpeed(TAKEOFF, 1);

    /** What the client moves at next tick after holding at {@code held}. */
    private static double nextMove(final double held) {
        return 0.9 * held + 0.04;
    }

    /**
     * A fall that left the ground at {@link #TAKEOFF}, {@code ticks} moves in, as a client lives
     * it.
     */
    private static Fall falling(final int percent, final int ticks) {
        final Fall fall = new Fall();
        fall.receive(percent, true);
        assertTrue(Double.isNaN(fall.next(TAKEOFF, false)), "the ground is not held");
        double speed = nextMove(TAKEOFF);
        for (int tick = 1; tick <= ticks; tick++) {
            final double held = fall.next(speed, true);
            if (!Double.isNaN(held)) {
                speed = nextMove(held);
            }
        }
        return fall;
    }

    @Test
    void zeroKeepsTheTakeOffSpeedForTheWholeFall() {
        for (int ticks = 1; ticks <= 40; ticks++) {
            assertEquals(TAKEOFF, Fall.held(TAKEOFF, ticks, 0), 1e-9, "at " + ticks);
        }
    }

    @Test
    void aHundredIsVanillasOwnDecay() {
        for (int ticks = 1; ticks <= 40; ticks++) {
            assertEquals(
                    Fall.vanillaSpeed(TAKEOFF, ticks),
                    Fall.held(TAKEOFF, ticks, 100),
                    1e-9,
                    "at " + ticks);
        }
        assertEquals(0.4 + 1.1 * Math.pow(0.9, 24), Fall.held(TAKEOFF, 24, 100), 1e-9);
    }

    @Test
    void halfSharesTheLossWithVanilla() {
        for (int ticks = 1; ticks <= 40; ticks++) {
            final double held = Fall.held(TAKEOFF, ticks, 50);
            final double vanilla = Fall.vanillaSpeed(TAKEOFF, ticks);
            assertEquals((TAKEOFF + vanilla) / 2.0, held, 1e-9, "at " + ticks);
            assertTrue(vanilla < held && held < TAKEOFF, "between vanilla and the take-off");
        }
    }

    @Test
    void aSlowerBoatIsNotGivenSpeedItNeverHad() {
        // Below the speed the throttle alone holds, vanilla speeds the boat up in the air.
        assertTrue(Fall.vanillaSpeed(0.2, 1) > 0.2);
        assertEquals(0.2, Fall.held(0.2, 1, 0), 1e-9);
        assertEquals(0.2, Fall.held(0.2, 40, 0), 1e-9);
        assertEquals(Fall.vanillaSpeed(0.2, 40), Fall.held(0.2, 40, 100), 1e-9);
    }

    @Test
    void theHeldSpeedNeverPassesTheTopSpeed() {
        assertEquals(3.6, Fall.held(3.6, 10, 0), 1e-9);
        assertEquals(4.0, Fall.vanillaSpeed(4.0, 0), 1e-9);
        assertEquals(3.6, Fall.held(4.0, 1, 0), 1e-9);
    }

    @Test
    void everyTickOfAPercentageRisesOrFallsWithIt() {
        for (int ticks = 1; ticks <= 20; ticks += 4) {
            double previous = Double.NaN;
            for (int percent = 0; percent <= 100; percent += 25) {
                final double held = Fall.held(TAKEOFF, ticks, percent);
                assertTrue(Double.isNaN(previous) || held <= previous, "at " + ticks);
                previous = held;
            }
        }
    }

    @Test
    void aWallStopsTheHoldingForThatFall() {
        final Fall fall = falling(0, 2);
        assertTrue(Double.isNaN(fall.next(0.2, true)), "a wall is not held through");
        assertTrue(fall.walled());
        assertTrue(Double.isNaN(fall.next(FIRST_MOVE, true)), "the fall stays vanilla's");
    }

    @Test
    void aRepeatedPayloadDoesNotRestartTheFall() {
        final Fall fall = falling(0, 3);
        final double takeoff = fall.takeoff();
        final int ticks = fall.airTicks();

        // The server re-sends the same state (a tick of the gate re-evaluating the race).
        fall.receive(0, true);

        assertEquals(takeoff, fall.takeoff(), 1e-9, "the take-off is where the boat left the ice");
        assertEquals(ticks, fall.airTicks(), "the fall carries on from its own tick");
        assertEquals(
                Fall.held(takeoff, ticks + 1, 0),
                fall.next(nextMove(takeoff), true),
                1e-9,
                "and keeps holding at the take-off speed");
    }

    @Test
    void aNewShareMidAirKeepsTheTakeOff() {
        final Fall fall = falling(0, 3);
        final double takeoff = fall.takeoff();

        fall.receive(50, true);

        assertEquals(50, fall.percent());
        assertEquals(takeoff, fall.takeoff(), 1e-9, "a new share is not a new fall");
        final double held = fall.next(nextMove(takeoff), true);
        assertEquals(Fall.held(takeoff, 4, 50), held, 1e-9, "the new share is what is held");
        assertTrue(held < Fall.held(takeoff, 4, 0), "and 50 % keeps less than 0 %");
    }

    @Test
    void turningTheHoldingOffAndOnKeepsTheFall() {
        final Fall fall = falling(0, 2);

        fall.receive(0, false);
        assertFalse(fall.active());
        assertTrue(Double.isNaN(fall.next(FIRST_MOVE, true)), "off holds nothing");

        // Back on while the boat is still in the air: it holds the speed it has now, never zero.
        fall.receive(0, true);
        final double speed = nextMove(TAKEOFF);
        final double held = fall.next(speed, true);
        assertFalse(Double.isNaN(held), "the fall is held again, not clamped at nothing");
        assertEquals(speed, held, 1e-9, "from the speed the boat has at that tick");
    }

    @Test
    void aFallFirstHeldMidAirStartsFromTheSpeedItHas() {
        final Fall fall = new Fall();
        // The client was in the air before the server told it anything (a payload mid-fall).
        fall.receive(0, true);
        final double speed = 1.1;
        assertEquals(speed, fall.next(speed, true), 1e-9);
        assertTrue(fall.takeoff() > 0.0, "a mid-air start is never a take-off of nothing");
    }
}
