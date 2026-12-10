package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.skyport_minigames.anticheat.Heuristics;
import io.github.brainage04.skyport_minigames.game.Match;
import io.github.brainage04.skyport_minigames.game.MatchException;
import io.github.brainage04.skyport_minigames.game.MatchManager;
import io.github.brainage04.skyport_minigames.game.MatchPhase;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * A real BM 1.7 match: the Companion client eats while it hits a block and while it clicks at a
 * player. As in 1.7.10 the block is dug and breaks on the server during the eat, the click at the
 * player is discarded (the old client drained the attack queue during a use), and BM's anticheat
 * records no finding for the player.
 */
@SuppressWarnings("UnstableApiUsage")
public final class EatSwingBmClientGameTest implements FabricClientGameTest {
    /** The local player's feet once the match is active; everything is placed relative to it. */
    private static BlockPos origin;

    @Override
    public void runTest(final ClientGameTestContext context) {
        final var fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Eating while hitting in a BM 1.7 match",
                server -> {
                    try {
                        context.waitFor(client -> CombatCompanion.POLICY.agreed());
                        server.runOnServer(mc -> fixture.reopenForMode(mc, 2));
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.7"));
                        startMatch(context, server);
                        // One window for both probes: the report must stay empty across them.
                        server.runOnServer(mc -> Heuristics.reset());
                        hitBlockWhileEating(context, server);
                        clickPlayerWhileEating(context, server);
                        context.waitTicks(40);
                        final List<String> report = server.computeOnServer(mc -> report(mc));
                        System.err.println("EAT_SWING_HEURISTICS " + String.join(" | ", report));
                        check(
                                report.size() == 1,
                                "The anticheat recorded findings: " + String.join(" | ", report));
                    } finally {
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }

    /** The heuristics report header plus one line per finding of the local player, if any. */
    private static List<String> report(final MinecraftServer server) {
        final String name = local(server).getGameProfile().name();
        final List<String> lines = Heuristics.report();
        return lines.stream()
                .filter(line -> line.startsWith("Heuristics report") || line.contains(name))
                .toList();
    }

    private static ServerPlayer local(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
                .filter(player -> !player.getGameProfile().name().equals("cc_opponent"))
                .findFirst()
                .orElseThrow();
    }

    private static ServerPlayer opponent(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
                .filter(player -> player.getGameProfile().name().equals("cc_opponent"))
                .findFirst()
                .orElseThrow();
    }

    /** Starts the lobby and waits for play: a lobby protects everyone and allows no digging. */
    private static void startMatch(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        server.runOnServer(
                mc -> {
                    final Match match = MatchManager.matchOf(local(mc).getUUID()).orElseThrow();
                    try {
                        if (match.phase() == MatchPhase.LOBBY && !match.isStarting()) {
                            match.startNow(true);
                        }
                    } catch (MatchException exception) {
                        throw new AssertionError(exception);
                    }
                });
        boolean active = false;
        for (int tick = 0; tick < 1200 && !active; tick++) {
            context.waitTick();
            active =
                    server.computeOnServer(
                            mc ->
                                    MatchManager.matchOf(local(mc).getUUID())
                                            .map(match -> match.phase() == MatchPhase.ACTIVE)
                                            .orElse(false));
        }
        check(active, "The 1.7 match never became active");
        context.waitTicks(20);
        origin = server.computeOnServer(mc -> local(mc).blockPosition());
        System.err.println(
                "EAT_SWING_MATCH origin="
                        + origin
                        + " "
                        + server.computeOnServer(
                                mc ->
                                        local(mc).level().dimension()
                                                + " "
                                                + local(mc).gameMode.getGameModeForPlayer()));
    }

    private static BlockPos target() {
        return origin.offset(0, 1, 3);
    }

    /** Places the player, the opponent (or not) and the target; beef in hand, room to eat. */
    private static void prepare(final MinecraftServer server, final boolean opponentAhead) {
        final ServerPlayer player = local(server);
        final var level = player.level();
        player.stopUsingItem();
        player.getInventory().clearContent();
        player.getInventory().setSelectedSlot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKED_BEEF, 8));
        player.getFoodData().setFoodLevel(10);
        player.setHealth(20);
        // Classic plays in adventure, where neither 1.7.10 nor 26.3 digs or swings at a block; the
        // building games (Bed Wars, Skywars, UHC) play in survival, as this probe does.
        player.setGameMode(GameType.SURVIVAL);
        for (BlockPos pos :
                BlockPos.betweenClosed(origin.offset(-3, -1, -3), origin.offset(3, 2, 5))) {
            level.setBlock(
                    pos,
                    pos.getY() == origin.getY() - 1
                            ? Blocks.SMOOTH_STONE.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(),
                    3);
        }
        player.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
        player.setYRot(0);
        player.setXRot(0);
        final ServerPlayer opponent = opponent(server);
        opponent.setHealth(20);
        opponent.damageCooldownTime = 0;
        if (opponentAhead) {
            opponent.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 2.5);
        } else {
            opponent.teleportTo(origin.getX() + 3.5, origin.getY(), origin.getZ() - 2.5);
            level.setBlock(target(), Blocks.DIRT.defaultBlockState(), 3);
        }
    }

    private static void aim(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    client.options.keyAttack.setDown(false);
                    client.options.keyUse.setDown(false);
                    client.player.setYRot(0);
                    client.player.setXRot(0);
                });
        context.waitTicks(8);
    }

    /** Eat, then hold attack at a dirt block: it must break on the server inside the eat. */
    private static void hitBlockWhileEating(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        server.runOnServer(mc -> prepare(mc, false));
        aim(context);
        context.waitFor(
                client ->
                        client.hitResult instanceof BlockHitResult hit
                                && hit.getBlockPos().equals(target())
                                && client.player.getMainHandItem().is(Items.COOKED_BEEF));
        // The first synthetic press grabs the mouse, which arms 26.3's missTime until a release.
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(2);
        startEating(context);
        context.runOnClient(client -> PacketAudit.reset());
        context.getInput().holdKey(options -> options.keyAttack);
        boolean broke = false;
        boolean usingAtBreak = false;
        for (int tick = 0; tick < 30 && !broke; tick++) {
            context.runOnClient(client -> client.options.keyAttack.setDown(true));
            context.waitTick();
            broke = server.computeOnServer(mc -> local(mc).level().getBlockState(target()).isAir());
            if (broke) {
                usingAtBreak = context.computeOnClient(client -> client.player.isUsingItem());
            }
        }
        final int swings = context.computeOnClient(client -> PacketAudit.swings);
        final int digStarts = context.computeOnClient(client -> PacketAudit.digStarts);
        System.err.println(
                "EAT_SWING_BLOCK broke="
                        + broke
                        + " usingAtBreak="
                        + usingAtBreak
                        + " swings="
                        + swings
                        + " digStarts="
                        + digStarts);
        check(broke, "The block hit while eating did not break on the server");
        check(usingAtBreak, "The block broke after the eat ended");
        check(swings >= 2 && digStarts >= 1, "No dig swings while eating, swings=" + swings);
        release(context);
    }

    /** Eat, then click at the opponent: as in 1.7.10 the click is discarded and nothing lands. */
    private static void clickPlayerWhileEating(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        server.runOnServer(mc -> prepare(mc, true));
        aim(context);
        context.waitFor(
                client ->
                        client.hitResult instanceof EntityHitResult hit
                                && hit.getEntity()
                                        instanceof net.minecraft.world.entity.player.Player
                                && client.player.getMainHandItem().is(Items.COOKED_BEEF));
        startEating(context);
        context.runOnClient(client -> PacketAudit.reset());
        for (int click = 0; click < 3; click++) {
            context.getInput().holdKey(options -> options.keyAttack);
            context.waitTick();
            context.getInput().releaseKey(options -> options.keyAttack);
            context.waitTicks(3);
        }
        final int attacks = context.computeOnClient(client -> PacketAudit.attacks);
        final float health = server.computeOnServer(mc -> opponent(mc).getHealth());
        final boolean using = context.computeOnClient(client -> client.player.isUsingItem());
        System.err.println(
                "EAT_SWING_PLAYER attacks=" + attacks + " health=" + health + " using=" + using);
        check(using, "The clicks at the player ended the eat");
        check(attacks == 0, "A click at the player during the eat sent an attack");
        check(health == 20, "The opponent took damage during the eat: " + health);
        release(context);
    }

    private static void startEating(final ClientGameTestContext context) {
        context.getInput().holdKey(options -> options.keyUse);
        context.waitFor(
                client -> {
                    client.options.keyUse.setDown(true);
                    return client.player.isUsingItem();
                });
    }

    private static void release(final ClientGameTestContext context) {
        context.getInput().releaseKey(options -> options.keyUse);
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(6);
    }

    private static void check(final boolean condition, final String message) {
        CosmeticOnlyClientGameTest.check(condition, message);
    }
}
