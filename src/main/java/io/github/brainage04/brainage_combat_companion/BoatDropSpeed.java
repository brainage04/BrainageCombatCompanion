package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.BoatAirPhysics;
import io.github.brainage04.brainage_combat.protocol.BoatDropSpeedPayload;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BoatDropSpeed {
    private static final Logger LOGGER = LoggerFactory.getLogger("BrainageCombatCompanion");

    private static final double MIN_HOLD_SPEED = 0.02;
    private static final int FULL_VANILLA_DRAG_PERCENT = 100;
    private static final double PERCENT_SCALE = 100.0;

    private static final Fall FALL = new Fall();

    private BoatDropSpeed() {}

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

    static final class Fall {
        private int percent = -1;
        private double ground;
        private double takeoff;
        private double last;
        private int airTicks;
        private boolean airborne;
        private boolean walled;
        private boolean groundValid;

        int percent() {
            return this.percent;
        }

        boolean active() {
            return this.percent >= 0;
        }

        double takeoff() {
            return this.takeoff;
        }

        int airTicks() {
            return this.airTicks;
        }

        boolean walled() {
            return this.walled;
        }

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

        static double vanillaSpeed(final double takeoff, final int ticks) {
            return BoatAirPhysics.AIR_TERMINAL
                    + Math.max(0.0, takeoff - BoatAirPhysics.AIR_TERMINAL)
                            * Math.pow(BoatAirPhysics.AIR_DRAG, ticks);
        }

        static double held(final double takeoff, final int ticks, final int percent) {
            final double vanilla = vanillaSpeed(takeoff, ticks);
            return Math.min(
                    BoatAirPhysics.TOP_SPEED,
                    takeoff + (vanilla - takeoff) * (percent / PERCENT_SCALE));
        }

        double next(final double speed, final boolean inAir) {
            if (!inAir) {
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
                this.takeoff = this.groundValid ? this.ground : speed;
                this.last = this.takeoff;
            }
            this.airTicks++;
            if (speed
                    < BoatAirPhysics.AIR_DRAG * this.last
                            + BoatAirPhysics.AIR_ACCEL
                            - BoatAirPhysics.AIR_WALL) {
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
