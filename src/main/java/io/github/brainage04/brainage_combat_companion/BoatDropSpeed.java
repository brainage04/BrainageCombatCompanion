package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.BoatDropSpeedPayload;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The share of vanilla's air loss the server asked this client's own race boat to take ({@code
 * boat_air_drag}; 0 keeps the take-off speed, 100 is vanilla): a boat moves on its driver's client,
 * so this client, not the server, is where the setting can change the fall instead of only the
 * landing.
 *
 * <p>The arithmetic is Skyport Minigames' own landing model, applied every tick in the air instead
 * of once on the landing: a boat keeps {@link #AIR_DRAG} of its horizontal speed a tick in the air,
 * and its throttle holds it at {@link #AIR_TERMINAL}, so after {@code ticks} in the air vanilla
 * leaves {@code AIR_TERMINAL + (takeoff - AIR_TERMINAL) * AIR_DRAG^ticks}. The held speed is that
 * and the take-off speed mixed by the percentage: 0 keeps the take-off speed for the whole fall,
 * 100 is vanilla's own decay. The speed never rises above {@link #TOP_SPEED}, and a fall the boat
 * lost speed to anything other than the drag (a wall) is left to vanilla, as the server's landing
 * refund never forgives one.
 */
public final class BoatDropSpeed {
    private static final Logger LOGGER = LoggerFactory.getLogger("BrainageCombatCompanion");

    /** Vanilla's per-tick horizontal drag on a boat in the air. */
    static final double AIR_DRAG = 0.9;

    /** The speed a boat's throttle alone holds it at in the air. */
    static final double AIR_TERMINAL = 0.4;

    /** The fastest a boat goes on blue ice: Skyport Minigames never restores a speed above it. */
    static final double TOP_SPEED = 3.6;

    /** What vanilla's drag and the driver's throttle leave of last tick's held speed. */
    static final double THROTTLE = 0.04;

    /**
     * How far below that a tick may come and still be the same fall: a driver who lets go of
     * forward, turns, or brakes, against a wall's collision.
     */
    static final double WALL = 0.12;

    private static final double MIN_HOLD_SPEED = 0.02;
    private static final int FULL_VANILLA_DRAG_PERCENT = 100;
    private static final double PERCENT_SCALE = 100.0;

    private static final Fall FALL = new Fall();

    private BoatDropSpeed() {}

    /** The server's answer for this connection; anything but a live race turns the holding off. */
    static void receive(final BoatDropSpeedPayload payload) {
        final int before = FALL.percent();
        FALL.receive(payload.percent(), payload.supported() && payload.active());
        if (FALL.percent() == before) {
            return;
        }
        if (FALL.active()) {
            LOGGER.info(
                    "BOATDROPSPEED companion: applying {} % of vanilla's air loss (0 keeps the"
                            + " take-off speed, 100 is vanilla)",
                    FALL.percent());
        } else {
            LOGGER.info("BOATDROPSPEED companion: the race's air drag is the server's again");
        }
    }

    static void reset() {
        FALL.reset();
    }

    static boolean active() {
        return FALL.active();
    }

    /**
     * Called on the client that owns this boat after vanilla's drag and the driver's throttle,
     * before the boat moves: holds the speed the boat left the ground with, less the share of
     * vanilla's loss the setting gives back.
     */
    public static void tick(final AbstractBoat boat, final AbstractBoat.Status status) {
        final Vec3 movement = boat.getDeltaMovement();
        final double speed = Math.hypot(movement.x, movement.z);
        final double wanted = FALL.next(speed, status == AbstractBoat.Status.IN_AIR);
        if (Double.isNaN(wanted) || speed < MIN_HOLD_SPEED) {
            return;
        }
        final double scale = wanted / speed;
        boat.setDeltaMovement(movement.x * scale, movement.y, movement.z * scale);
    }

    /**
     * One connection's fall: the share the server asked for, the speed the boat left the ground
     * with, the ticks it has been in the air and whether a wall stopped the holding.
     *
     * <p>A payload that repeats what this client already holds changes nothing, so a server that
     * re-sends the same state mid-fall cannot restart the fall at zero. A new share keeps the fall
     * (the take-off and the ticks still hold), and turning the holding back on after it was off
     * starts from the speed the boat has now, not from nothing.
     */
    static final class Fall {
        private int percent = -1;
        private double ground;
        private double takeoff;
        private double last;
        private int airTicks;
        private boolean airborne;
        private boolean walled;
        private boolean groundValid;

        /** The share this client applies, or -1 when the server left the boat to vanilla. */
        int percent() {
            return this.percent;
        }

        boolean active() {
            return this.percent >= 0;
        }

        /** The speed the boat was falling at when this fall's holding started. */
        double takeoff() {
            return this.takeoff;
        }

        int airTicks() {
            return this.airTicks;
        }

        boolean walled() {
            return this.walled;
        }

        /** A new answer for the connection: a repeated one never touches the fall. */
        void receive(final int newPercent, final boolean active) {
            final int next =
                    active && newPercent >= 0 && newPercent < FULL_VANILLA_DRAG_PERCENT
                            ? newPercent
                            : -1;
            if (next == this.percent) {
                return;
            }
            this.percent = next;
            if (this.percent < 0) {
                this.forget();
            }
        }

        void reset() {
            this.percent = -1;
            this.forget();
        }

        private void forget() {
            this.airborne = false;
            this.walled = false;
            this.airTicks = 0;
            this.ground = 0.0;
            this.groundValid = false;
            this.takeoff = 0.0;
            this.last = 0.0;
        }

        /** Vanilla's own speed {@code ticks} into a fall entered at {@code takeoff}. */
        static double vanillaSpeed(final double takeoff, final int ticks) {
            return AIR_TERMINAL + Math.max(0.0, takeoff - AIR_TERMINAL) * Math.pow(AIR_DRAG, ticks);
        }

        /**
         * The horizontal speed a held boat moves at, {@code ticks} into a fall it entered at {@code
         * takeoff}.
         */
        static double held(final double takeoff, final int ticks, final int percent) {
            final double vanilla = vanillaSpeed(takeoff, ticks);
            return Math.min(TOP_SPEED, takeoff + (vanilla - takeoff) * (percent / PERCENT_SCALE));
        }

        /**
         * One tick: the boat's current horizontal speed and whether it is in the air in, the speed
         * to hold it at out, or {@link Double#NaN} to leave the boat to vanilla this tick.
         */
        double next(final double speed, final boolean inAir) {
            if (!inAir) {
                // On the ice or in water: the speed a take-off starts from.
                this.airborne = false;
                this.walled = false;
                this.airTicks = 0;
                this.ground = speed;
                this.groundValid = true;
                return Double.NaN;
            }
            if (!this.active() || this.walled) {
                return Double.NaN;
            }
            if (!this.airborne) {
                this.airborne = true;
                this.airTicks = 0;
                // A fall this client saw leave the ground starts from that speed; one it only
                // starts holding mid-air (a re-sent payload, or the holding turned back on) starts
                // from the speed the boat has now.
                this.takeoff = this.groundValid ? this.ground : speed;
                this.last = this.takeoff;
            }
            this.airTicks++;
            if (speed < AIR_DRAG * this.last + THROTTLE - WALL) {
                // A wall took speed the setting must not give back: the rest of the fall is
                // vanilla's.
                this.walled = true;
                return Double.NaN;
            }
            final double wanted = held(this.takeoff, this.airTicks, this.percent);
            if (speed < MIN_HOLD_SPEED || wanted <= 0.0) {
                return Double.NaN;
            }
            this.last = wanted;
            return wanted;
        }
    }
}
