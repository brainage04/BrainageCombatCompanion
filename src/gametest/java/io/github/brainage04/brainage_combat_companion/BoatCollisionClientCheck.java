package io.github.brainage04.brainage_combat_companion;

import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

/**
 * The player's own boat, driven by the real client on a packed-ice strip, with the teams BM sends
 * during an Ice Boat Racing match whose {@code boat_collision} is off: the player and their boat on
 * {@code bm_<match>_1}. Two boats exist only on the client, so the server (vanilla, without BM)
 * never stops the player's boat and only the client's own prediction is measured: a boat on no team
 * still stops it, and a boat on {@code bm_<match>_2} of the same match is driven through.
 */
@SuppressWarnings("UnstableApiUsage")
final class BoatCollisionClientCheck {
    private static final String RACER_TEAM = "bm_9900020_1";
    private static final String RIVAL_TEAM = "bm_9900020_2";

    /** An entity id far above any the server hands out in this test. */
    private static final int GHOST_ID = 2_000_000_000;

    /** Blocks between the player's boat and a boat put ahead of it. */
    private static final double GAP = 8.0;

    private BoatCollisionClientCheck() {}

    static void run(final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final UUID rival = UUID.randomUUID();
        final UUID stranger = UUID.randomUUID();
        server.runOnServer(
                minecraft -> {
                    final ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
                    final ServerLevel level = player.level();
                    final BlockPos origin = player.blockPosition();
                    for (int x = -2; x <= 70; x++) {
                        for (int z = -3; z <= 3; z++) {
                            level.setBlockAndUpdate(
                                    origin.offset(x, -1, z), Blocks.PACKED_ICE.defaultBlockState());
                            for (int y = 0; y <= 2; y++) {
                                level.setBlockAndUpdate(
                                        origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                    final Scoreboard scoreboard = minecraft.getScoreboard();
                    final PlayerTeam racers = team(scoreboard, RACER_TEAM);
                    final PlayerTeam rivals = team(scoreboard, RIVAL_TEAM);
                    final Boat boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.EVENT);
                    check(boat != null, "Could not create the player's boat");
                    boat.snapTo(
                            origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, -90.0F, 0.0F);
                    level.addFreshEntity(boat);
                    scoreboard.addPlayerToTeam(player.getScoreboardName(), racers);
                    scoreboard.addPlayerToTeam(boat.getScoreboardName(), racers);
                    scoreboard.addPlayerToTeam(rival.toString(), rivals);
                    check(player.startRiding(boat), "The player did not board the boat");
                });
        context.waitTicks(20);
        context.runOnClient(
                client ->
                        check(
                                client.player.getVehicle() instanceof AbstractBoat,
                                "The client did not see the player in the boat"));

        // A boat on no team still stops the player's boat.
        ghost(context, stranger, false);
        context.getInput().holdKey(options -> options.keyUp);
        final boolean[] strangerHit = {false};
        for (int tick = 0; tick < 40; tick++) {
            context.waitTick();
            context.runOnClient(client -> strangerHit[0] |= own(client).horizontalCollision);
        }
        context.runOnClient(
                client -> {
                    final Entity ghost = client.level.getEntity(GHOST_ID);
                    check(
                            strangerHit[0] && own(client).getX() < ghost.getX(),
                            "A boat on no team did not stop the player's boat");
                    client.level.removeEntity(GHOST_ID, Entity.RemovalReason.DISCARDED);
                });

        // A boat of the same match's other team is driven through, at speed.
        ghost(context, rival, true);
        final boolean[] rivalHit = {false};
        boolean passed = false;
        for (int tick = 0; tick < 80 && !passed; tick++) {
            context.waitTick();
            passed =
                    context.computeOnClient(
                            client -> {
                                rivalHit[0] |= own(client).horizontalCollision;
                                return own(client).getX()
                                        > client.level.getEntity(GHOST_ID).getX() + 3.0;
                            });
        }
        context.getInput().releaseKey(options -> options.keyUp);
        final boolean through = passed;
        context.runOnClient(
                client -> {
                    client.level.removeEntity(GHOST_ID, Entity.RemovalReason.DISCARDED);
                    check(
                            !rivalHit[0] && through,
                            "The player's boat did not pass through a boat of its own race (hit "
                                    + rivalHit[0]
                                    + ", through "
                                    + through
                                    + ")");
                });

        server.runOnServer(
                minecraft -> {
                    final ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
                    final Entity boat = player.getVehicle();
                    player.stopRiding();
                    if (boat != null) {
                        boat.discard();
                    }
                    final Scoreboard scoreboard = minecraft.getScoreboard();
                    scoreboard.removePlayerTeam(scoreboard.getPlayerTeam(RACER_TEAM));
                    scoreboard.removePlayerTeam(scoreboard.getPlayerTeam(RIVAL_TEAM));
                });
        context.waitTicks(5);
    }

    /** Puts a boat that exists only on the client {@link #GAP} blocks ahead of the player's. */
    private static void ghost(
            final ClientGameTestContext context, final UUID uuid, final boolean passesThrough) {
        context.runOnClient(
                client -> {
                    final AbstractBoat own = own(client);
                    final Boat ghost =
                            EntityTypes.OAK_BOAT.create(client.level, EntitySpawnReason.LOAD);
                    check(ghost != null, "Could not create the client-only boat");
                    ghost.setId(GHOST_ID);
                    ghost.setUUID(uuid);
                    ghost.snapTo(own.getX() + GAP, own.getY(), own.getZ(), -90.0F, 0.0F);
                    client.level.addEntity(ghost);
                    check(
                            own.getTeam().getCollisionRule() == Team.CollisionRule.ALWAYS,
                            "The boat fixture must retain vanilla player collisions");
                    final var before = own.getDeltaMovement();
                    final var ghostBefore = ghost.getDeltaMovement();
                    own.push(ghost);
                    // Vanilla can push only the unoccupied boat while the player's boat is ridden.
                    final boolean pushed =
                            !own.getDeltaMovement().equals(before)
                                    || !ghost.getDeltaMovement().equals(ghostBefore);
                    check(
                            pushed != passesThrough,
                            "Boat shove disagrees with the independent collision policy");
                    own.setDeltaMovement(before);
                    ghost.setDeltaMovement(ghostBefore);
                });
    }

    private static AbstractBoat own(final net.minecraft.client.Minecraft client) {
        if (client.player.getVehicle() instanceof AbstractBoat boat) {
            return boat;
        }
        throw new AssertionError("The player left the boat");
    }

    private static PlayerTeam team(final Scoreboard scoreboard, final String name) {
        final PlayerTeam existing = scoreboard.getPlayerTeam(name);
        if (existing != null) {
            scoreboard.removePlayerTeam(existing);
        }
        final PlayerTeam team = scoreboard.addPlayerTeam(name);
        team.setCollisionRule(Team.CollisionRule.ALWAYS);
        return team;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
