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
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * The 1.7 client let an item use start while a block was being dug, and kept the dig going during
 * the use (1.8.9 and 26.3 allow neither). This fixture holds the attack binding on a dirt block,
 * then presses the use binding with cooked beef in hand, in the policy states that matter: 26.3 and
 * 1.8 keep the vanilla rule, 1.7 takes the historical one, and a client with no agreement stays
 * vanilla even when its local style preference says 1.7.
 *
 * <p>For the 1.7 case the fixture also proves the two properties that a `isDestroying()` boolean
 * cannot: the block actually finishes breaking inside the 32-tick eat, and an attack click at an
 * entity in reach is still discarded while the use runs.
 *
 * <p>The second probe takes the other order, the one players call hitting the ground while eating:
 * the use runs first and the attack binding is pressed at a block afterwards. 1.7.10's
 * sendClickBlockToController damaged the block and swung the arm every tick of that (no isUsingItem
 * gate); 1.8.9 and 26.3 do nothing until the use ends.
 *
 * <p>It is a non-BM lane, so the agreement arrives through the same {@link CombatPolicy#receive}
 * the {@code skyport_minigames:client_combat} receiver calls, with the payload a BM match of that
 * mode sends (see {@code CombatClientSync}: {@code noAttackCooldown} and {@code attackWhileUsing}
 * are on for every legacy mode). The transport itself is BM's, not this mod's.
 */
@SuppressWarnings("UnstableApiUsage")
public final class UseWhileMiningClientGameTest implements FabricClientGameTest {
    /**
     * Level with the eye, just over two blocks ahead: the client picks this block. Dirt by hand
     * takes about fifteen ticks, inside the thirty-two ticks cooked beef lasts.
     */
    private static final BlockPos TARGET = new BlockPos(0, 101, 3);

    /** Bounded wait for the client to react to the use press, in client ticks. */
    private static final int USE_TICKS = 8;

    /**
     * Ticks of digging sampled after the use press; punch packets carry the per-tick dig signal.
     */
    private static final int SAMPLE_TICKS = 6;

    /** Bounded wait for the client to remove the target block, in client ticks. */
    private static final int BREAK_TICKS = 25;

    @Override
    public void runTest(final ClientGameTestContext context) {
        check(
                !FabricLoader.getInstance().isModLoaded("skyport_minigames"),
                "The input lane is the non-BM control and must not load Skyport Minigames");
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Local use-while-mining input",
                server -> {
                    server.runOnServer(UseWhileMiningClientGameTest::prepareArena);
                    context.waitTicks(10);
                    context.waitFor(client -> aimedAtTarget(client) && holdsFood(client));
                    // 26.3's own rule, which is 1.8.9's: a use press while digging is ignored.
                    agree(context, "26.3", false, false);
                    probe(context, server, "26.3", false);
                    hitWhileEating(context, server, "26.3", false);
                    // 1.8.9 refuses it too (PlayerControllerMP.getIsHittingBlock), so keep it.
                    agree(context, "1.8", true, true);
                    probe(context, server, "1.8", false);
                    hitWhileEating(context, server, "1.8", false);
                    // 1.7.10 digs a block hit during a use, swinging every tick, and starts the use
                    // during a dig and keeps the block damage going.
                    agree(context, "1.7", true, true);
                    hitWhileEating(context, server, "1.7", true);
                    probe(context, server, "1.7", true);
                    // A client with no agreement stays vanilla even when its local style says
                    // 1.7: gameplay permission is the server's, never the preference's.
                    context.runOnClient(
                            client -> {
                                CombatCompanion.POLICY.reset();
                                CombatCompanion.CONFIG.reset();
                                if (!CombatCompanion.CONFIG.style17()) {
                                    CombatCompanion.CONFIG.toggleStyle();
                                }
                            });
                    check(
                            context.computeOnClient(
                                    client ->
                                            !CombatCompanion.POLICY.agreed()
                                                    && CombatCompanion.CONFIG.style17()),
                            "The unagreed probe lost the local 1.7 style");
                    probe(context, server, "no agreement, local 1.7", false);
                    hitWhileEating(context, server, "no agreement, local 1.7", false);
                    context.runOnClient(client -> CombatCompanion.CONFIG.reset());
                });
    }

    /** Builds a flat stone platform, one dirt block at eye level ahead, and beef in hand. */
    private static void prepareArena(final MinecraftServer server) {
        final var player = server.getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.SURVIVAL);
        player.stopUsingItem();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0.0F);
        player.getInventory().clearContent();
        player.getInventory().setSelectedSlot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKED_BEEF, 8));
        player.teleportTo(0.5, 100.0, 0.5);
        final var level = player.level();
        for (BlockPos pos : BlockPos.betweenClosed(-3, 99, -3, 3, 102, 5)) {
            level.setBlock(
                    pos,
                    pos.getY() == 99
                            ? Blocks.SMOOTH_STONE.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(),
                    3);
        }
        level.setBlock(TARGET, Blocks.DIRT.defaultBlockState(), 3);
    }

    /**
     * One probe: mine the block, press use, and report what the client did. {@code legacy} is the
     * 1.7 expectation: the use starts and the dig still finishes while it is active.
     */
    private static void probe(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String mode,
            final boolean legacy) {
        server.runOnServer(UseWhileMiningClientGameTest::prepareArena);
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
            if (tick > 0) {
                context.waitTick();
            }
            started = context.computeOnClient(client -> client.player.isUsingItem());
        }
        check(
                started == legacy,
                mode
                        + ": pressing use while mining a block "
                        + (legacy ? "did not start the item use" : "started the item use"));
        final int uses = context.computeOnClient(client -> PacketAudit.uses);
        check(
                legacy ? uses >= 1 : uses == 0,
                mode + ": use-item packets did not follow mode, uses=" + uses);
        if (legacy) {
            // Digging continues: the dirt must finish breaking inside the eat, and the client must
            // still be using the item at that moment. A `destroying` boolean would not show this,
            // because it stays set when `continueAttack` stops sending dig ticks.
            context.waitTicks(SAMPLE_TICKS);
            check(
                    blockBroke(context),
                    mode + ": the 1.7 rule stopped the dig during the use (the dirt never broke)");
            check(
                    context.computeOnClient(client -> client.player.isUsingItem()),
                    mode + ": the block broke after the item use ended");
            check(
                    context.computeOnClient(client -> PacketAudit.swings) >= 2,
                    mode + ": the 1.7 rule stopped the per-tick dig swings during the use");
            // Entity attacks stay discarded while using, with a real entity in reach and aimed at.
            final int stand =
                    server.computeOnServer(
                            mc -> {
                                final var player = mc.getPlayerList().getPlayers().getFirst();
                                final var armorStand =
                                        new ArmorStand(player.level(), 0.5, 100.0, 2.5);
                                armorStand.setNoGravity(true);
                                player.level().addFreshEntity(armorStand);
                                return armorStand.getId();
                            });
            context.waitFor(
                    client ->
                            client.hitResult instanceof EntityHitResult hit
                                    && hit.getEntity().getId() == stand);
            context.getInput().releaseKey(options -> options.keyAttack);
            context.waitTick();
            context.getInput().holdKey(options -> options.keyAttack);
            context.waitTick();
            context.getInput().releaseKey(options -> options.keyAttack);
            check(
                    context.computeOnClient(client -> client.player.isUsingItem()),
                    mode + ": the attack click cancelled the item use");
            check(
                    context.computeOnClient(client -> PacketAudit.attacks) == 0,
                    mode + ": the attack click hit the entity in reach during the use");
            server.runOnServer(
                    mc -> {
                        final var entity =
                                mc.getPlayerList().getPlayers().getFirst().level().getEntity(stand);
                        if (entity != null) {
                            entity.discard();
                        }
                    });
        } else {
            check(
                    blockBroke(context),
                    mode + ": mining did not finish, so the fixture is not digging");
            check(
                    !context.computeOnClient(client -> client.player.isUsingItem()),
                    mode + ": the item use was still active");
        }
        context.getInput().releaseKey(options -> options.keyUse);
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(4);
        server.runOnServer(mc -> mc.getPlayerList().getPlayers().getFirst().stopUsingItem());
        context.waitTicks(2);
    }

    /**
     * The other order: eat first, then press attack at the block. {@code legacy} is the 1.7
     * expectation: the dig starts during the use, with a real arm swing every dig tick, and the
     * block breaks before the eat ends. Otherwise the press does nothing until the use ends.
     */
    private static void hitWhileEating(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String mode,
            final boolean legacy) {
        server.runOnServer(UseWhileMiningClientGameTest::prepareArena);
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
        // Tap the block once before the eat, as a player hitting the same spot twice does: the
        // stopped tap stays the client's last dig target, so the dig during the eat must start
        // afresh (a START_DESTROY_BLOCK) rather than continue one the server already dropped.
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(2);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitFor(
                client -> client.player.isUsingItem(), ClientGameTestContext.DEFAULT_TIMEOUT);
        context.runOnClient(client -> PacketAudit.reset());
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTicks(SAMPLE_TICKS);
        check(
                context.computeOnClient(client -> client.player.isUsingItem()),
                mode + ": the attack press ended the item use");
        final int swings = context.computeOnClient(client -> PacketAudit.swings);
        final int digStarts = context.computeOnClient(client -> PacketAudit.digStarts);
        final boolean armSwinging =
                context.computeOnClient(client -> SwingProbe.swinging(client.player));
        final String counts = ", swings=" + swings + ", dig starts=" + digStarts;
        if (legacy) {
            check(digStarts >= 1, mode + ": hitting a block while eating started no dig" + counts);
            check(swings >= 2, mode + ": hitting a block while eating sent no dig swings" + counts);
            check(armSwinging, mode + ": the arm did not swing at the block during the eat");
            check(blockBroke(context), mode + ": the block hit during the eat stayed" + counts);
            check(
                    context.computeOnClient(client -> client.player.isUsingItem()),
                    mode + ": the block broke after the item use ended");
        } else {
            check(digStarts == 0, mode + ": hitting a block while eating started a dig" + counts);
            check(swings == 0, mode + ": hitting a block while eating swung, swings=" + swings);
            check(
                    context.computeOnClient(client -> !client.level.getBlockState(TARGET).isAir()),
                    mode + ": the block hit during the eat broke");
        }
        check(
                context.computeOnClient(client -> PacketAudit.attacks) == 0,
                mode + ": hitting a block while eating sent an entity attack");
        context.getInput().releaseKey(options -> options.keyUse);
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(4);
        server.runOnServer(mc -> mc.getPlayerList().getPlayers().getFirst().stopUsingItem());
        context.waitTicks(2);
    }

    /** Bounded wait for the target block to be gone; the dig is what removes it. */
    private static boolean blockBroke(final ClientGameTestContext context) {
        for (int tick = 0; tick <= BREAK_TICKS; tick++) {
            if (context.computeOnClient(client -> client.level.getBlockState(TARGET).isAir())) {
                return true;
            }
            context.waitTick();
        }
        return false;
    }

    /** Delivers the mode the way BM's combat sync does for a match in that mode. */
    private static void agree(
            final ClientGameTestContext context,
            final String mode,
            final boolean noAttackCooldown,
            final boolean attackWhileUsing) {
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

    private static boolean aimedAtTarget(final net.minecraft.client.Minecraft client) {
        return client.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(TARGET);
    }

    private static boolean holdsFood(final net.minecraft.client.Minecraft client) {
        return client.player.getMainHandItem().is(Items.COOKED_BEEF);
    }

    private static void check(final boolean condition, final String message) {
        CosmeticOnlyClientGameTest.check(condition, message);
    }
}
