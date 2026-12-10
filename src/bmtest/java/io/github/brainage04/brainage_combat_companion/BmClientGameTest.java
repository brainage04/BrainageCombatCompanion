package io.github.brainage04.brainage_combat_companion;

import com.mojang.authlib.GameProfile;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.skyport_minigames.SkyportMinigames;
import io.github.brainage04.skyport_minigames.game.GameSetting;
import io.github.brainage04.skyport_minigames.game.Match;
import io.github.brainage04.skyport_minigames.game.MatchException;
import io.github.brainage04.skyport_minigames.game.MatchManager;
import io.github.brainage04.skyport_minigames.game.Minigames;
import io.github.brainage04.skyport_minigames.game.SettingsStorage;
import io.github.brainage04.skyport_minigames.game.TeamLayout;
import io.github.brainage04.skyport_minigames.game.arena.BoxArena;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("UnstableApiUsage")
public final class BmClientGameTest implements FabricClientGameTest {
    private Match match;
    private ServerPlayer opponent;
    private EmbeddedChannel channel;

    @Override
    public void runTest(final ClientGameTestContext context) {
        check(
                FabricLoader.getInstance().isModLoaded("skyport_minigames"),
                "BM integration run did not load BM");
        check(
                FabricLoader.getInstance().getAllMods().stream()
                                .filter(
                                        mod ->
                                                mod.getMetadata()
                                                        .getId()
                                                        .equals("brainage_combat_protocol"))
                                .count()
                        == 1,
                "Protocol mod was loaded more than once");
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Local BM combat integration",
                server -> {
                    try {
                        context.waitFor(client -> CombatCompanion.POLICY.agreed());
                        checkMode(context, "26.3", false);
                        server.runOnServer(this::openMatch);
                        context.waitTicks(4);
                        for (int value : new int[] {0, 1, 2, 0}) {
                            server.runOnServer(mc -> this.reopenForMode(mc, value));
                            // The match starts on the next ticks (kit, spawn) before its mode is
                            // visible; the original single-match flow waited the same four ticks.
                            context.waitTicks(4);
                            final String mode = value == 0 ? "26.3" : value == 1 ? "1.8" : "1.7";
                            context.waitFor(client -> CombatCompanion.POLICY.mode().equals(mode));
                            checkMode(context, mode, value != 0);
                            CosmeticOnlyClientGameTest.verifySoundMapping(context, value != 0);
                            this.attackDuringUse(context, server, value != 0);
                            server.runOnServer(
                                    mc -> {
                                        this.opponent.setPermanentlyInvulnerable(true);
                                        this.opponent.teleportTo(4.5, 100, 4.5);
                                    });
                            if (value != 0 || !RenderEvidence.hasModern()) {
                                RenderEvidence.capture(context, server, mode);
                            }
                            server.runOnServer(
                                    mc -> {
                                        this.channel.flushOutbound();
                                        check(
                                                this.channel.outboundMessages().stream()
                                                        .noneMatch(
                                                                packet ->
                                                                        packet
                                                                                        instanceof
                                                                                        ClientboundCustomPayloadPacket
                                                                                                custom
                                                                                && custom.payload()
                                                                                        .type()
                                                                                        .id()
                                                                                        .equals(
                                                                                                CombatStatePayload
                                                                                                        .TYPE
                                                                                                        .id())),
                                                "Vanilla opponent received companion payload");
                                    });
                        }
                        // Per-game settings apply to newly opened matches, not an existing
                        // snapshot.
                        server.runOnServer(
                                mc ->
                                        mc.getCommands()
                                                .performPrefixedCommand(
                                                        mc.createCommandSourceStack(),
                                                        "minigames settings classic combat_mode 2"));
                        context.waitTicks(3);
                        checkMode(context, "26.3", false);
                        server.runOnServer(
                                mc -> {
                                    MatchManager.stop(this.match);
                                    mc.getPlayerList().remove(this.opponent);
                                    this.channel.finishAndReleaseAll();
                                    this.openMatch(mc);
                                });
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.7"));
                        server.runOnServer(
                                mc ->
                                        mc.getPlayerList()
                                                .getPlayers()
                                                .getFirst()
                                                .setGameMode(GameType.SPECTATOR));
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("26.3"));
                        checkMode(context, "26.3", false);
                        server.runOnServer(
                                mc ->
                                        mc.getPlayerList()
                                                .getPlayers()
                                                .getFirst()
                                                .setGameMode(GameType.SURVIVAL));
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.7"));
                        server.runOnServer(mc -> MatchManager.stop(this.match));
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("26.3"));
                        checkMode(context, "26.3", false);
                    } finally {
                        server.runOnServer(this::closeMatch);
                    }
                });
        context.runOnClient(
                client ->
                        check(
                                !CombatCompanion.POLICY.agreed(),
                                "Disconnect retained BM authority"));
    }

    void attackDuringUse(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean legacy) {
        for (var item :
                new net.minecraft.world.item.Item[] {
                    net.minecraft.world.item.Items.BOW,
                    net.minecraft.world.item.Items.APPLE,
                    net.minecraft.world.item.Items.DIAMOND_SWORD
                }) {
            if (!legacy && item == net.minecraft.world.item.Items.DIAMOND_SWORD) {
                continue;
            }
            this.heldUseDiscardsAttack(context, server, item, legacy);
        }
        this.ordinaryAttack(context, server, legacy);
    }

    private void heldUseDiscardsAttack(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final net.minecraft.world.item.Item item,
            final boolean legacy) {
        server.runOnServer(
                mc -> {
                    final var player = mc.getPlayerList().getPlayers().getFirst();
                    player.stopUsingItem();
                    player.getInventory().setSelectedSlot(0);
                    player.getInventory().clearContent();
                    player.setItemInHand(
                            net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.item.ItemStack(item));
                    player.getInventory()
                            .setItem(
                                    9,
                                    new net.minecraft.world.item.ItemStack(
                                            net.minecraft.world.item.Items.ARROW, 64));
                    player.getFoodData().setFoodLevel(18);
                    player.teleportTo(0.5, 100, 0.5);
                    player.setYRot(0);
                    player.setXRot(0);
                    this.opponent.teleportTo(0.5, 100, 2.5);
                    // The previous item's own release (a fired bow) may have hit the opponent;
                    // this check is about the discarded click.
                    this.opponent.setHealth(20);
                    this.opponent.damageCooldownTime = 0;
                    this.opponent.getInventory().clearContent();
                    this.opponent.setPermanentlyInvulnerable(false);
                    this.opponent.setHealth(20);
                    this.opponent.damageCooldownTime = 0;
                    for (var pos :
                            net.minecraft.core.BlockPos.betweenClosed(-3, 99, -3, 3, 101, 4)) {
                        player.level()
                                .setBlock(
                                        pos,
                                        pos.getY() == 99
                                                ? Blocks.SMOOTH_STONE.defaultBlockState()
                                                : Blocks.AIR.defaultBlockState(),
                                        3);
                    }
                });
        context.waitTicks(8);
        context.runOnClient(
                client -> {
                    client.player.setYRot(0);
                    client.player.setXRot(0);
                    client.player.getInventory().setSelectedSlot(0);
                });
        context.waitFor(
                client ->
                        client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                                && client.player.getMainHandItem().is(item)
                                && (item != net.minecraft.world.item.Items.BOW
                                        || !client.player
                                                .getProjectile(client.player.getMainHandItem())
                                                .isEmpty())
                                && client.player.getFoodData().getFoodLevel() == 18
                                && hit.getEntity().getUUID().equals(this.opponent.getUUID()));
        context.runOnClient(
                client -> {
                    client.options.keyUp.setDown(true);
                    client.options.keySprint.setDown(true);
                    client.player.setSprinting(true);
                });
        if (!legacy) {
            // A match reopen teleports the player into the new arena, which resets sprint, and 26.3
            // will not start sprint while an item is in use: release the previous use, wait for the
            // server to agree, then re-establish sprint immediately before the use and confirm both
            // sides hold it, retrying across a bounded number of client ticks.
            context.getInput().releaseKey(options -> options.keyUse);
            context.waitFor(client -> !client.player.isUsingItem());
            final var localId = context.computeOnClient(client -> client.player.getUUID());
            // The server's use state can trail the client's release, and a server that still thinks
            // the player is using an item will not accept the sprint packet.
            server.waitFor(
                    mc -> {
                        final var player = mc.getPlayerList().getPlayer(localId);
                        return player != null && !player.isUsingItem();
                    });
            boolean sprintHeld = false;
            for (int tick = 0; tick < 20 && !sprintHeld; tick++) {
                // Let vanilla engage sprint from the input rather than forcing the flag: aiStep
                // recomputes sprinting from the held keys, and a standing player does not qualify.
                context.runOnClient(
                        client -> {
                            client.options.keyUp.setDown(true);
                            client.options.keySprint.setDown(true);
                        });
                context.waitTick();
                final boolean clientSprinting =
                        context.computeOnClient(client -> client.player.isSprinting());
                final boolean serverSprinting =
                        server.computeOnServer(
                                mc -> {
                                    final var player = mc.getPlayerList().getPlayer(localId);
                                    return player != null && player.isSprinting();
                                });
                sprintHeld = clientSprinting && serverSprinting;
            }
            check(sprintHeld, "Sprint did not hold before the active-use probe: " + item);
        }
        context.getInput().releaseKey(options -> options.keyUse);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(3);
        // 26.3 lets an item forbid sprinting while it is used (USE_EFFECTS.canSprint), read here
        // from
        // runtime data, so the expected state is "this mode keeps sprint and the item allows it".
        // The
        // client clears sprint for a forbidding item in LocalPlayer.aiStep, one tick after the use
        // state arrives, so read across at most two client ticks and fail by name if neither
        // settles.
        boolean sprintSettled = false;
        for (int tick = 0; tick < 2 && !sprintSettled; tick++) {
            final int attempt = tick;
            if (tick > 0) {
                context.waitTick();
            }
            sprintSettled =
                    context.computeOnClient(
                            client -> {
                                final boolean allowsSprint =
                                        client.player
                                                .getUseItem()
                                                .getOrDefault(
                                                        DataComponents.USE_EFFECTS,
                                                        UseEffects.DEFAULT)
                                                .canSprint();
                                final boolean expected = !legacy;
                                System.err.println(
                                        "SPRINT_CASE item="
                                                + item
                                                + " legacy="
                                                + legacy
                                                + " mode="
                                                + CombatCompanion.POLICY.mode()
                                                + " canSprint="
                                                + allowsSprint
                                                + " expectsSprint="
                                                + expected
                                                + " sprinting="
                                                + client.player.isSprinting()
                                                + " tick="
                                                + attempt);
                                return client.player.isSprinting() == expected;
                            });
        }
        check(sprintSettled, "Active-use sprint cancellation did not follow mode: " + item);
        // The previous item's own release (a fired bow) can still land; start the click check from
        // full health so it measures only the discarded click.
        server.runOnServer(
                mc -> {
                    this.opponent.setHealth(20);
                    this.opponent.damageCooldownTime = 0;
                });
        // 26.3 sets the using-item flags on the server and syncs them back, so the client state
        // arrives a round trip after the click rather than being predicted.
        context.waitFor(
                client -> {
                    // Holding the synthetic keys once is not enough while a match is starting:
                    // Gui.setScreen calls KeyMapping.releaseAll and MouseHandler.grabMouse calls
                    // KeyMapping.setAll, both of which re-read the real device and clear a
                    // synthetic
                    // hold, so keep the use, forward and sprint keys asserted until the server
                    // confirms the use.
                    client.options.keyUse.setDown(true);
                    client.options.keyUp.setDown(true);
                    client.options.keySprint.setDown(true);
                    return client.player.isUsingItem();
                });
        context.runOnClient(
                client -> {
                    check(
                            client.player.isUsingItem(),
                            "Item use was not active: "
                                    + item
                                    + "; hand="
                                    + client.player.getMainHandItem()
                                    + "; projectile="
                                    + client.player.getProjectile(client.player.getMainHandItem())
                                    + "; mode="
                                    + client.gameMode.getPlayerMode());

                    PacketAudit.reset();
                });
        context.getInput().releaseKey(options -> options.keyAttack);
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        context.runOnClient(
                client -> {
                    check(PacketAudit.attacks == 0, "Active item use emitted an attack: " + item);
                    check(PacketAudit.swings == 0, "Active item use emitted a swing: " + item);
                    check(
                            PacketAudit.ATTACK_ORDER.isEmpty(),
                            "Active item use emitted combat packets");
                    check(
                            !SwingProbe.swinging(client.player)
                                    && SwingProbe.progress(client.player) == 0,
                            "Active item use visibly swung the player's arm: " + item);
                    check(client.player.isUsingItem(), "Attack cancelled item use: " + item);
                });
        context.waitTicks(2);
        server.runOnServer(
                mc ->
                        check(
                                this.opponent.getHealth() == 20,
                                "Discarded active-use click damaged the opponent"));
        context.getInput().releaseKey(options -> options.keyUse);
        context.runOnClient(
                client -> {
                    client.options.keyUp.setDown(false);
                    client.options.keySprint.setDown(false);
                    client.player.setSprinting(false);
                });
        context.waitTicks(3);
    }

    private void ordinaryAttack(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final boolean legacy) {
        server.runOnServer(
                mc -> {
                    final var player = mc.getPlayerList().getPlayers().getFirst();
                    player.setItemInHand(
                            net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.item.ItemStack(
                                    net.minecraft.world.item.Items.DIAMOND_SWORD));
                    this.opponent.teleportTo(0.5, 100, 2.5);
                    this.opponent.setHealth(20);
                    this.opponent.damageCooldownTime = 0;
                });
        context.waitTicks(8);
        context.waitFor(
                client -> client.hitResult instanceof net.minecraft.world.phys.EntityHitResult);
        context.runOnClient(
                client -> {
                    check(
                            !client.player.isUsingItem(),
                            "Ordinary attack still had active item use");
                    PacketAudit.reset();
                });
        context.getInput().releaseKey(options -> options.keyAttack);
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        context.runOnClient(
                client -> {
                    check(
                            PacketAudit.attacks == 1 && PacketAudit.swings == 1,
                            "Ordinary entity attack did not send one attack and one swing");
                    // 26.3's Minecraft.startAttack sends ServerboundAttackPacket and then
                    // ServerboundPunchPacket, so the wire order is fixed; what the historical
                    // client could order freely is the local swing, which must already be running
                    // when the attack goes out in a legacy match and must not be in a modern one.
                    check(
                            PacketAudit.ATTACK_ORDER.equals(java.util.List.of("attack", "swing")),
                            "Wrong ordinary entity-attack packet order: "
                                    + PacketAudit.ATTACK_ORDER);
                    check(
                            PacketAudit.swingingWhenAttackSent == legacy,
                            "Local swing at the attack packet did not follow mode: legacy="
                                    + legacy
                                    + " swinging="
                                    + PacketAudit.swingingWhenAttackSent);
                });
        context.waitTicks(3);
    }

    void openMatch(final MinecraftServer server) {
        final ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        final var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "cc_opponent"), false);
        this.opponent =
                new ServerPlayer(
                        server,
                        server.overworld(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        final var connection = new Connection(PacketFlow.SERVERBOUND);
        this.channel =
                new EmbeddedChannel(
                        new io.netty.channel.ChannelOutboundHandlerAdapter() {
                            @Override
                            public void write(
                                    final io.netty.channel.ChannelHandlerContext context,
                                    final Object packet,
                                    final io.netty.channel.ChannelPromise promise)
                                    throws Exception {
                                super.write(context, packet, promise);
                                if (packet
                                        instanceof
                                        net.minecraft.network.protocol.common
                                                        .ClientboundKeepAlivePacket
                                                keepAlive) {
                                    BmClientGameTest.this.opponent.connection.handleKeepAlive(
                                            new net.minecraft.network.protocol.common
                                                    .ServerboundKeepAlivePacket(keepAlive.getId()));
                                }
                            }
                        },
                        connection);
        server.getPlayerList().placeNewPlayer(connection, this.opponent, cookie);
        this.opponent.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        final var countdown =
                Minigames.CLASSIC.setting(GameSetting.COUNTDOWN_SECONDS).orElseThrow();
        SettingsStorage.set(server, Minigames.CLASSIC, countdown, 0);
        try {
            this.match =
                    MatchManager.open(
                            server,
                            Minigames.CLASSIC,
                            TeamLayout.parse("1v1").orElseThrow(),
                            SkyportMinigames.id("kits/barebones"),
                            (ignored, settings) ->
                                    BoxArena.open(
                                            server.overworld(),
                                            21,
                                            Blocks.SMOOTH_STONE.defaultBlockState()));
            MatchManager.join(player, this.match, 1);
            MatchManager.join(this.opponent, this.match, 2);
        } catch (MatchException exception) {
            throw new AssertionError(exception);
        } finally {
            SettingsStorage.reset(server, Minigames.CLASSIC, countdown);
        }
    }

    void checkVanillaMotion(final Vec3 movement) {
        Object previous;
        while ((previous = this.channel.readOutbound()) != null) {
            io.netty.util.ReferenceCountUtil.release(previous);
        }
        this.opponent.connection.send(
                new ClientboundSetEntityMotionPacket(this.opponent.getId(), movement));
        this.channel.runPendingTasks();
        final Object packet = this.channel.readOutbound();
        check(
                packet instanceof ClientboundSetEntityMotionPacket motion
                        && motion.id() == this.opponent.getId()
                        && motion.movement().equals(movement),
                "A client without velocity support did not retain its native motion packet");
    }

    /**
     * BM captures every gameplay rule when a match opens (since 8386bf260, so also in the shipped
     * 26.2 freeze) and the live server applies a rule change to the next match, so a different
     * combat mode needs a fresh match: stop the open one, set the rule, open a new one.
     */
    void reopenForMode(final MinecraftServer server, final int value) {
        this.closeMatch(server);
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack(),
                        "gamerule skyport_minigames:combat_mode " + value);
        this.openMatch(server);
    }

    void closeMatch(final MinecraftServer server) {
        if (this.match != null) {
            MatchManager.stop(this.match);
        }
        if (this.opponent != null) {
            server.getPlayerList().remove(this.opponent);
        }
        if (this.channel != null) {
            this.channel.finishAndReleaseAll();
        }
    }

    private static void checkMode(
            final ClientGameTestContext context, final String mode, final boolean legacy) {
        context.runOnClient(
                client -> {
                    check(CombatCompanion.POLICY.mode().equals(mode), "Wrong synchronized mode");
                    check(
                            CombatCompanion.POLICY.noAttackCooldown() == legacy,
                            "Wrong no-cooldown permission");
                    final var chargeProbe =
                            new net.minecraft.world.item.ItemStack(
                                    net.minecraft.world.item.Items.DIAMOND_SWORD);
                    chargeProbe.set(
                            net.minecraft.core.component.DataComponents.MINIMUM_ATTACK_CHARGE,
                            1.0F);
                    client.player.resetAttackStrengthTicker();
                    check(
                            client.player.cannotAttackWithItem(chargeProbe, 0) != legacy,
                            "The real client minimum-charge gate ignored server permission");
                    for (EnumCosmetic feature : EnumCosmetic.values()) {
                        check(
                                CombatCompanion.enabled(feature) == legacy,
                                "Preset did not follow BM mode");
                    }
                });
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
