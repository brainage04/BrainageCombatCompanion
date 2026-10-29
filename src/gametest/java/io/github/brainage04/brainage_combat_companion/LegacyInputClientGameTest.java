package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The 1.7 client let an item use start while a block was being dug, and kept the dig going during
 * the use (1.8.9 and 26.3 allow neither). This fixture holds the attack binding on a stone block,
 * then presses the use binding with cooked beef in hand, in the three policy states that matter:
 * 26.2 and 1.8 keep the vanilla rule, 1.7 takes the historical one, and a client with no agreement
 * stays vanilla.
 *
 * <p>It is a non-BM lane, so the agreement arrives through the same {@link CombatPolicy#receive}
 * the {@code skyport_minigames:client_combat} receiver calls, with the payload a BM match of that
 * mode sends (see {@code CombatClientSync}: {@code noAttackCooldown} and {@code attackWhileUsing}
 * are on for every legacy mode). The transport itself is BM's, not this mod's.
 */
@SuppressWarnings("UnstableApiUsage")
public final class LegacyInputClientGameTest implements FabricClientGameTest {
    /** Level with the eye, just over two blocks ahead: the client picks this block. */
    private static final BlockPos TARGET = new BlockPos(0, 101, 3);

    /** Bounded wait for the client to react to the use press, in client ticks. */
    private static final int USE_TICKS = 8;

    /**
     * Ticks of digging sampled after the use press; punch packets carry the per-tick dig signal.
     */
    private static final int SAMPLE_TICKS = 6;

    @Override
    public void runTest(ClientGameTestContext context) {
        check(
                !FabricLoader.getInstance().isModLoaded("skyport_minigames"),
                "The input lane is the non-BM control and must not load Skyport Minigames");
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Local use-while-mining input",
                server -> {
                    server.runOnServer(LegacyInputClientGameTest::prepareArena);
                    context.waitTicks(10);
                    context.waitFor(client -> aimedAtTarget(client) && holdsFood(client));
                    // 26.3's own rule, which is 1.8.9's: a use press while digging is ignored.
                    agree(context, "26.2", false, false);
                    probe(context, server, "26.2", false);
                    // 1.8.9 refuses it too (PlayerControllerMP.getIsHittingBlock), so keep it.
                    agree(context, "1.8", true, true);
                    probe(context, server, "1.8", false);
                    // 1.7.10 starts the use and keeps the block damage going.
                    agree(context, "1.7", true, true);
                    probe(context, server, "1.7", true);
                    // No agreement (a plain server) never takes the legacy rule.
                    context.runOnClient(client -> CombatCompanion.POLICY.reset());
                    probe(context, server, "no agreement", false);
                });
    }

    /** Builds a flat stone platform, one stone block at eye level ahead, and beef in hand. */
    private static void prepareArena(MinecraftServer server) {
        var player = server.getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.SURVIVAL);
        player.stopUsingItem();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0.0F);
        player.getInventory().clearContent();
        player.getInventory().setSelectedSlot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKED_BEEF, 8));
        player.teleportTo(0.5, 100.0, 0.5);
        var level = player.level();
        for (BlockPos pos : BlockPos.betweenClosed(-3, 99, -3, 3, 102, 5)) {
            level.setBlock(
                    pos,
                    pos.getY() == 99
                            ? Blocks.SMOOTH_STONE.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(),
                    3);
        }
        level.setBlock(TARGET, Blocks.STONE.defaultBlockState(), 3);
    }

    /**
     * One probe: mine the block, press use, and report what the client did. {@code legacy} is the
     * 1.7 expectation: the use starts, and digging continues while it does.
     */
    private static void probe(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            String mode,
            boolean legacy) {
        server.runOnServer(LegacyInputClientGameTest::prepareArena);
        context.runOnClient(
                client -> {
                    client.options.keyAttack.setDown(false);
                    client.options.keyUse.setDown(false);
                    client.player.setYRot(0.0F);
                    client.player.setXRot(0.0F);
                });
        context.waitTicks(8);
        context.waitFor(
                client ->
                        !client.player.isUsingItem() && aimedAtTarget(client) && holdsFood(client));
        check(
                context.computeOnClient(
                        client -> client.gameMode.getPlayerMode() == GameType.SURVIVAL),
                mode + ": the probe was not in survival");
        // The first synthetic mouse press grabs the mouse, which arms 26.3's missTime; release once
        // so the next press starts a real dig instead of being swallowed by the grab.
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitFor(
                client -> client.gameMode.isDestroying(), ClientGameTestContext.DEFAULT_TIMEOUT);
        context.runOnClient(client -> PacketAudit.reset());
        context.getInput().holdKey(options -> options.keyUse);
        boolean started = false;
        for (int tick = 0; tick <= USE_TICKS && !started; tick++) {
            if (tick > 0) context.waitTick();
            started = context.computeOnClient(client -> client.player.isUsingItem());
        }
        check(
                started == legacy,
                mode
                        + ": pressing use while mining a block "
                        + (legacy ? "did not start the item use" : "started the item use"));
        int uses = context.computeOnClient(client -> PacketAudit.uses);
        context.waitTicks(SAMPLE_TICKS);
        int swings = context.computeOnClient(client -> PacketAudit.swings);
        int attacks = context.computeOnClient(client -> PacketAudit.attacks);
        boolean destroying = context.computeOnClient(client -> client.gameMode.isDestroying());
        boolean using = context.computeOnClient(client -> client.player.isUsingItem());
        if (legacy) {
            check(uses >= 1, mode + ": no use-item packet was sent");
            check(using, mode + ": the item use ended inside the sample window");
            check(destroying, mode + ": the 1.7 rule stopped the dig when the use started");
            check(
                    swings >= 2,
                    mode
                            + ": the 1.7 rule stopped the per-tick dig swings during the use, swings="
                            + swings);
        } else {
            check(uses == 0, mode + ": a use-item packet was sent, uses=" + uses);
            check(!using, mode + ": the item use was still active");
        }
        check(attacks == 0, mode + ": the probe sent an entity attack");
        context.getInput().releaseKey(options -> options.keyUse);
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(4);
        server.runOnServer(mc -> mc.getPlayerList().getPlayers().getFirst().stopUsingItem());
        context.waitTicks(2);
    }

    /** Delivers the mode the way BM's combat sync does for a match in that mode. */
    private static void agree(
            ClientGameTestContext context,
            String mode,
            boolean noAttackCooldown,
            boolean attackWhileUsing) {
        context.runOnClient(
                client ->
                        CombatCompanion.POLICY.receive(
                                new CombatStatePayload(
                                        CombatProtocol.VERSION,
                                        mode,
                                        noAttackCooldown,
                                        attackWhileUsing)));
        check(
                context.computeOnClient(client -> CombatCompanion.POLICY.mode().equals(mode)),
                "The client did not take mode " + mode);
    }

    private static boolean aimedAtTarget(net.minecraft.client.Minecraft client) {
        return client.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(TARGET);
    }

    private static boolean holdsFood(net.minecraft.client.Minecraft client) {
        return client.player.getMainHandItem().is(Items.COOKED_BEEF);
    }

    private static void check(boolean condition, String message) {
        CosmeticOnlyClientGameTest.check(condition, message);
    }
}
