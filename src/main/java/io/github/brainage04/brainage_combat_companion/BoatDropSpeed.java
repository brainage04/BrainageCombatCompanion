package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.BoatDropSpeedPayload;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The share of vanilla's air drag the server asked this client's own race boat to keep ({@code
 * boat_air_drag}): a boat moves on its driver's client, so this client, not the server, is where
 * the setting can change the fall instead of only the landing.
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
    private static final double AIR_DRAG = 0.9;

    /** The speed a boat's throttle alone holds it at in the air. */
    private static final double AIR_TERMINAL = 0.4;

    /** The fastest a boat goes on blue ice: Skyport Minigames never restores a speed above it. */
    private static final double TOP_SPEED = 3.6;

    /** What vanilla's drag and the driver's throttle leave of last tick's held speed. */
    private static final double THROTTLE = 0.04;

    /**
     * How far below that a tick may come and still be the same fall: a driver who lets go of
     * forward, turns, or brakes, against a wall's collision.
     */
    private static final double WALL = 0.12;

    /** The share the server asked for, or -1 when the server left the boat to vanilla. */
    private static int percent = -1;

    private static double ground;
    private static double takeoff;
    private static double last;
    private static int airTicks;
    private static boolean airborne;
    private static boolean walled;

    private BoatDropSpeed() {}

    /** The server's answer for this connection; anything but a live race turns the holding off. */
    static void receive(BoatDropSpeedPayload payload) {
        int before = percent;
        percent =
                payload.supported() && payload.active() && payload.percent() < 100
                        ? payload.percent()
                        : -1;
        forget();
        if (percent == before) {
            return;
        }
        if (active()) {
            LOGGER.info(
                    "BOATDROPSPEED companion: keeping {} % of the take-off speed in the air",
                    percent);
        } else {
            LOGGER.info("BOATDROPSPEED companion: the race's air drag is the server's again");
        }
    }

    static void reset() {
        percent = -1;
        forget();
    }

    static boolean active() {
        return percent >= 0;
    }

    private static void forget() {
        airborne = false;
        walled = false;
        airTicks = 0;
        ground = 0.0;
        takeoff = 0.0;
        last = 0.0;
    }

    /** Vanilla's own speed {@code ticks} into a fall entered at {@code takeoff}. */
    static double vanillaSpeed(double takeoff, int ticks) {
        return AIR_TERMINAL
                + Math.max(0.0, takeoff - AIR_TERMINAL) * Math.pow(AIR_DRAG, ticks);
    }

    /**
     * The horizontal speed a held boat moves at, {@code ticks} into a fall it entered at {@code
     * takeoff}.
     */
    static double held(double takeoff, int ticks, int percent) {
        double vanilla = vanillaSpeed(takeoff, ticks);
        return Math.min(TOP_SPEED, takeoff + (vanilla - takeoff) * (percent / 100.0));
    }

    /**
     * Called on the client that owns this boat after vanilla's drag and the driver's throttle,
     * before the boat moves: holds the speed the boat left the ground with, less the share of
     * vanilla's loss the setting gives back.
     */
    public static void tick(AbstractBoat boat, AbstractBoat.Status status) {
        Vec3 movement = boat.getDeltaMovement();
        double speed = Math.hypot(movement.x, movement.z);
        if (status != AbstractBoat.Status.IN_AIR) {
            // On the ice or in water: the speed a take-off starts from.
            airborne = false;
            walled = false;
            airTicks = 0;
            ground = speed;
            return;
        }
        if (!active() || walled) {
            return;
        }
        if (!airborne) {
            airborne = true;
            airTicks = 0;
            takeoff = ground;
            last = ground;
        }
        airTicks++;
        if (speed < AIR_DRAG * last + THROTTLE - WALL) {
            // A wall took speed the setting must not give back: the rest of the fall is vanilla's.
            walled = true;
            return;
        }
        double wanted = held(takeoff, airTicks, percent);
        if (speed < 0.02 || wanted <= 0.0) {
            return;
        }
        double scale = wanted / speed;
        boat.setDeltaMovement(movement.x * scale, movement.y, movement.z * scale);
        last = wanted;
    }
}
