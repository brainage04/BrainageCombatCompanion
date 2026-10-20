package io.github.brainage04.brainage_combat_companion;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.scores.Team;

import org.jspecify.annotations.Nullable;

/**
 * BM's Ice Boat Racing rule for which entities a racer's boat passes through, read from the
 * scoreboard teams the server sends, so the player's own boat predicts what the server does. With
 * BM's {@code boat_collision} off, each racer's boat is on its racer's match team ({@code
 * bm_<match>_<team>}, collision rule {@code never}); a boat on such a team passes through a boat on
 * a team of the same match and the racer riding it. Teams of other matches, other plugins' teams
 * and every other entity keep vanilla collisions, so on servers that send no such teams nothing
 * changes. Mirrors BM's {@code RaceBoatCollision}; keep the two in step.
 */
public final class RaceBoatCollision {
    /** BM's match team name prefix ({@code Match.TEAM_PREFIX}). */
    private static final String TEAM_PREFIX = "bm_";

    private RaceBoatCollision() {}

    /** Whether {@code boat} passes through {@code other}. */
    public static boolean passesThrough(Entity boat, Entity other) {
        Team own = raceTeam(boat);
        if (own == null) {
            return false;
        }
        Entity root = other.getRootVehicle();
        if (!(root instanceof AbstractBoat) || !sameMatch(own, raceTeam(root))) {
            return false;
        }
        return root == other || sameMatch(own, raceTeam(other));
    }

    /** The entity's team when it is a BM match team whose collision rule is {@code never}. */
    private static @Nullable Team raceTeam(Entity entity) {
        Team team = entity.getTeam();
        return team != null
                        && team.getCollisionRule() == Team.CollisionRule.NEVER
                        && matchEnd(team.getName()) > 0
                ? team
                : null;
    }

    /** Whether both teams are teams of the same match. */
    private static boolean sameMatch(Team own, @Nullable Team other) {
        if (other == null) {
            return false;
        }
        String a = own.getName();
        String b = other.getName();
        int end = matchEnd(a);
        return end == matchEnd(b) && a.regionMatches(0, b, 0, end);
    }

    /**
     * The length of the {@code bm_<match>} part of a match team's name ({@code bm_<match>_<team>},
     * both numbers, as BM names them), or -1 for any other name.
     */
    private static int matchEnd(String name) {
        int start = TEAM_PREFIX.length();
        int end = name.lastIndexOf('_');
        if (!name.startsWith(TEAM_PREFIX)
                || !digits(name, start, end)
                || !digits(name, end + 1, name.length())) {
            return -1;
        }
        return end;
    }

    /**
     * Whether {@code name} has at least one character from {@code from} to {@code to}, all digits.
     */
    private static boolean digits(String name, int from, int to) {
        if (from >= to) {
            return false;
        }
        for (int i = from; i < to; i++) {
            char c = name.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }
}
