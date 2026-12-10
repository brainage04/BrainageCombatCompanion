package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import io.github.brainage04.brainage_combat.protocol.CombatShapePayload;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.skyport_minigames.SkyportMinigames;
import io.github.brainage04.skyport_minigames.api.MatchBots;
import io.github.brainage04.skyport_minigames.fabric.CombatShapeSync;
import io.github.brainage04.skyport_minigames.fabric.CombatTrackingSync;
import io.github.brainage04.skyport_minigames.game.CombatMode;
import io.github.brainage04.skyport_minigames.game.GameSetting;
import io.github.brainage04.skyport_minigames.game.GameSettings;
import io.github.brainage04.skyport_minigames.game.Match;
import io.github.brainage04.skyport_minigames.game.MatchException;
import io.github.brainage04.skyport_minigames.game.MatchManager;
import io.github.brainage04.skyport_minigames.game.Minigame;
import io.github.brainage04.skyport_minigames.game.TeamLayout;
import io.github.brainage04.skyport_minigames.game.arena.Arena;
import io.github.brainage04.skyport_minigames.game.arena.BoxArena;
import io.github.brainage04.sparringbots.bot.BotManager;
import io.github.brainage04.sparringbots.bot.SparringBot;
import io.github.brainage04.sparringbots.bot.SparringBotPlayer;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Real provider admission, real bot simulation, real mouse attacks and a genuinely unsupported
 * client.
 */
@SuppressWarnings("UnstableApiUsage")
public final class BotShapeClientGameTest implements FabricClientGameTest {
    private Match match;
    private UUID human;
    private SparringBot bot;
    private Vec3 origin;
    private int differences;
    private JsonObject fallbackClientShape;

    @Override
    public void runTest(final ClientGameTestContext context) {
        final var properties = CosmeticOnlyClientGameTest.localServerProperties();
        properties.setProperty("max-players", "4");
        ClientGameTestServers.withDedicatedServer(
                context,
                properties,
                "Real bot legacy shape",
                server -> {
                    final var root =
                            context.computeOnClient(client -> client.gameDirectory.toPath());
                    try (var trace =
                            new PrintWriter(
                                    Files.newBufferedWriter(
                                            root.resolve("legacy-bot-shape.jsonl")))) {
                        server.runOnServer(this::open);
                        server.waitFor(
                                mc ->
                                        this.match.alivePlayers().stream()
                                                .anyMatch(
                                                        player ->
                                                                this.match.isBot(player.getUUID())),
                                1200);
                        server.runOnServer(
                                mc -> {
                                    final ServerPlayer player =
                                            this.match.alivePlayers().stream()
                                                    .filter(
                                                            candidate ->
                                                                    this.match.isBot(
                                                                            candidate.getUUID()))
                                                    .findFirst()
                                                    .orElseThrow();
                                    if (!(player instanceof SparringBotPlayer)
                                            || !MatchBots.isBot(player.getUUID())) {
                                        throw new AssertionError(
                                                "Fixture did not admit a real provider-owned SparringBot");
                                    }
                                    this.bot =
                                            BotManager.get(player.getGameProfile().name())
                                                    .orElseThrow();
                                    this.bot.brain().setPassive(true);
                                    BotShapeSimulation.entityId = player.getId();
                                    BotShapeSimulation.ticks = 0;
                                    this.origin =
                                            mc.getPlayerList().getPlayer(this.human).position();
                                });
                        final int botId = server.computeOnServer(mc -> this.bot.player().getId());
                        context.waitFor(client -> client.level.getEntity(botId) != null);
                        for (CombatMode mode :
                                new CombatMode[] {CombatMode.V1_7, CombatMode.V1_8}) {
                            server.runOnServer(mc -> this.match.setCombatMode(mode));
                            context.waitFor(
                                    client -> CombatCompanion.POLICY.mode().equals(mode.id()));
                            context.getInput().releaseKey(options -> options.keyShift);
                            context.waitTick();
                            context.getInput().holdKey(options -> options.keyShift);
                            this.position(server);
                            context.waitTicks(20);
                            this.observe(context, server, trace, mode, true);
                            this.attack(context, server, trace, mode);
                        }
                        try (var peer = UnmoddedShapePeer.start(context, server, root)) {
                            server.runOnServer(
                                    mc -> {
                                        final ServerPlayer nativeHuman =
                                                mc.getPlayerList()
                                                        .getPlayerByName("BotShape55Native");
                                        if (hasChannels(nativeHuman)) {
                                            throw new AssertionError(
                                                    "Fallback human negotiated Companion channels");
                                        }
                                        try {
                                            MatchManager.join(nativeHuman, this.match, 0);
                                        } catch (MatchException exception) {
                                            throw new AssertionError(exception);
                                        }
                                        this.match.setCombatMode(CombatMode.V1_7);
                                    });
                            context.waitTicks(20);
                            this.fallbackClientShape = peer.crouch(context);
                            context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.7"));
                            this.position(server);
                            context.waitTicks(20);
                            this.observe(context, server, trace, CombatMode.V1_7, false);
                        }
                        if (this.differences != 0) {
                            throw new AssertionError(
                                    "Real SparringBot legacy agreement differs: "
                                            + this.differences);
                        }
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    } finally {
                        context.getInput().releaseKey(options -> options.keyAttack);
                        context.getInput().releaseKey(options -> options.keyShift);
                        server.runOnServer(
                                mc -> {
                                    BotShapeSimulation.entityId = -1;
                                    BotShapeSimulation.latest = null;
                                    if (this.match != null) {
                                        MatchManager.stop(this.match);
                                    }
                                });
                    }
                });
    }

    private void position(final TestDedicatedServerContext server) {
        server.runOnServer(
                mc -> {
                    final ServerPlayer player = mc.getPlayerList().getPlayer(this.human);
                    final double x = Math.floor(this.origin.x) + 0.9;
                    final double z = Math.floor(this.origin.z) + 0.5;
                    player.teleportTo(x, this.origin.y, z);
                    player.setDeltaMovement(Vec3.ZERO);
                    player.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
                    player.getInventory().setSelectedSlot(0);
                    this.bot.player().teleportTo(x, this.origin.y, z + 2.9);
                    this.bot.player().setDeltaMovement(Vec3.ZERO);
                    this.bot.player().getInventory().clearContent();
                    this.bot.player().setPermanentlyInvulnerable(false);
                    this.bot.player().setHealth(20);
                    this.bot.player().damageCooldownTime = 0;
                });
    }

    private void observe(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final PrintWriter trace,
            final CombatMode mode,
            final boolean legacy) {
        final int id = server.computeOnServer(mc -> this.bot.player().getId());
        context.runOnClient(client -> PacketAudit.TRACKING.clear());
        server.runOnServer(
                mc ->
                        this.bot
                                .player()
                                .teleportTo(
                                        Math.floor(this.origin.x) + 8.5,
                                        this.origin.y,
                                        Math.floor(this.origin.z) + 3.4));
        context.waitTicks(10);
        server.runOnServer(
                mc ->
                        this.bot
                                .player()
                                .teleportTo(
                                        Math.floor(this.origin.x) + 0.9,
                                        this.origin.y,
                                        Math.floor(this.origin.z) + 3.4));
        context.waitTicks(12);
        final var row =
                server.computeOnServer(
                        mc -> {
                            final var result = new JsonObject();
                            result.addProperty("kind", "real-bot-shape");
                            result.addProperty("mode", mode.id());
                            result.addProperty("legacyExpected", legacy);
                            result.addProperty(
                                    "providerOwned",
                                    MatchBots.isBot(this.bot.player().getUUID())
                                            && this.match.isBot(this.bot.player().getUUID()));
                            result.addProperty("botClass", this.bot.player().getClass().getName());
                            result.addProperty(
                                    "botAdvertisesClientChannels", hasChannels(this.bot.player()));
                            result.addProperty(
                                    "serverShapeEnabled",
                                    CombatShapeSync.enabled(this.bot.player()));
                            result.addProperty(
                                    "serverTrackingEnabled",
                                    CombatTrackingSync.tracker(this.bot.player()) != null);
                            result.add("bot", ShapeParityClientGameTest.shape(this.bot.player()));
                            result.add(
                                    "insideActualBotSimulation",
                                    BotShapeSimulation.latest == null
                                            ? null
                                            : BotShapeSimulation.latest.deepCopy());
                            result.addProperty("simulationTicks", BotShapeSimulation.ticks);
                            final ServerPlayer participant =
                                    legacy
                                            ? mc.getPlayerList().getPlayer(this.human)
                                            : mc.getPlayerList()
                                                    .getPlayerByName("BotShape55Native");
                            result.add("human", ShapeParityClientGameTest.shape(participant));
                            result.add(
                                    "companionHuman",
                                    ShapeParityClientGameTest.shape(
                                            mc.getPlayerList().getPlayer(this.human)));
                            if (!legacy) {
                                result.add("nativeClient", this.fallbackClientShape.deepCopy());
                            }
                            final var humanTracker =
                                    CombatTrackingSync.tracker(
                                            mc.getPlayerList().getPlayer(this.human));
                            result.addProperty(
                                    "botUsesNativeIncomingTracking",
                                    humanTracker == null
                                            || humanTracker
                                                    .nativeViewers()
                                                    .test(this.bot.player()));
                            result.addProperty(
                                    "humanAdvertisesClientChannels", hasChannels(participant));
                            result.addProperty("sourceX", this.bot.player().getX());
                            return result;
                        });
        context.runOnClient(
                client -> {
                    final Entity remote = client.level.getEntity(id);
                    row.add("remoteClient", ShapeParityClientGameTest.shape(remote));
                    row.addProperty(
                            "receivedHistoricalTracking",
                            PacketAudit.TRACKING.stream()
                                    .anyMatch(payload -> payload.entityId() == id));
                    final double expected =
                            legacy
                                    ? (mode == CombatMode.V1_7
                                                    ? Math.ceil(
                                                            row.get("sourceX").getAsDouble() * 32)
                                                    : Math.floor(
                                                            row.get("sourceX").getAsDouble() * 32))
                                            / 32
                                    : row.get("sourceX").getAsDouble();
                    row.addProperty("expectedX", expected);
                    row.addProperty("observedX", remote.getX());
                    final boolean matches =
                            row.get("providerOwned").getAsBoolean()
                                    && !row.get("botAdvertisesClientChannels").getAsBoolean()
                                    && row.get("humanAdvertisesClientChannels").getAsBoolean()
                                            == legacy
                                    && row.get("serverShapeEnabled").getAsBoolean() == legacy
                                    && row.get("botUsesNativeIncomingTracking").getAsBoolean()
                                    && row.get("serverTrackingEnabled").getAsBoolean() == legacy
                                    && row.get("receivedHistoricalTracking").getAsBoolean()
                                            == legacy
                                    && row.get("simulationTicks").getAsInt() > 0
                                    && shape(row.getAsJsonObject("bot"), legacy, mode)
                                    && shape(
                                            row.getAsJsonObject("insideActualBotSimulation"),
                                            legacy,
                                            mode)
                                    && shape(row.getAsJsonObject("human"), legacy, mode)
                                    && shape(row.getAsJsonObject("companionHuman"), legacy, mode)
                                    && (legacy
                                            || shape(
                                                    row.getAsJsonObject("nativeClient"),
                                                    false,
                                                    mode))
                                    && shape(row.getAsJsonObject("remoteClient"), legacy, mode)
                                    && Math.abs(remote.getX() - expected)
                                            < (legacy ? 0.000001 : 1.0 / 4096);
                    row.addProperty("matches", matches);
                    if (!matches) {
                        this.differences++;
                    }
                });
        trace.println(row);
        trace.flush();
    }

    private void attack(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final PrintWriter trace,
            final CombatMode mode) {
        this.position(server);
        context.waitTicks(12);
        final int id = server.computeOnServer(mc -> this.bot.player().getId());
        context.runOnClient(
                client -> {
                    client.player.setYRot(0);
                    client.player.setXRot(0);
                });
        context.waitFor(
                client ->
                        client.hitResult instanceof EntityHitResult hit
                                && hit.getEntity().getId() == id);
        context.runOnClient(client -> PacketAudit.reset());
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(4);
        final float health = server.computeOnServer(mc -> this.bot.player().getHealth());
        final var row =
                context.computeOnClient(
                        client -> {
                            final var result = new JsonObject();
                            result.addProperty("kind", "real-bot-registered-hit");
                            result.addProperty("mode", mode.id());
                            result.addProperty("attacks", PacketAudit.attacks);
                            result.addProperty("swings", PacketAudit.swings);
                            result.addProperty("healthBefore", 20);
                            result.addProperty("healthAfter", health);
                            result.addProperty(
                                    "matches",
                                    PacketAudit.attacks == 1
                                            && PacketAudit.swings == 1
                                            && health < 20);
                            return result;
                        });
        if (!row.get("matches").getAsBoolean()) {
            this.differences++;
        }
        trace.println(row);
        trace.flush();
    }

    private static boolean shape(
            final JsonObject value, final boolean legacy, final CombatMode mode) {
        if (value == null) {
            return false;
        }
        return value.get("pose").getAsString().equals(Pose.CROUCHING.name())
                && Math.abs(value.get("height").getAsDouble() - (legacy ? 1.8 : 1.5)) < 0.000001
                && Math.abs(value.get("eye").getAsDouble() - (legacy ? 1.54 : 1.27)) < 0.000001
                && Math.abs(
                                value.get("step").getAsDouble()
                                        - (legacy && mode == CombatMode.V1_7 ? 0.5 : 0.6))
                        < 0.000001;
    }

    private static boolean hasChannels(final ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, CombatStatePayload.TYPE)
                && ServerPlayNetworking.canSend(player, CombatShapePayload.TYPE)
                && ServerPlayNetworking.canSend(player, CombatTrackingPayload.TYPE);
    }

    private void open(final MinecraftServer server) {
        this.human = server.getPlayerList().getPlayers().getFirst().getUUID();
        if (!MatchBots.available()) {
            throw new AssertionError("Real SparringBots provider missing");
        }
        try {
            this.match =
                    MatchManager.open(
                            server,
                            GAME,
                            TeamLayout.parse("ffa").orElseThrow(),
                            GAME.defaultKit(),
                            (ignored, settings) -> GAME.openArena(server, settings));
            this.match.setCombatMode(CombatMode.V1_7);
            MatchManager.join(server.getPlayerList().getPlayer(this.human), this.match, 0);
        } catch (MatchException exception) {
            throw new AssertionError(exception);
        }
    }

    private static final Minigame GAME =
            new Minigame() {
                @Override
                public String id() {
                    return "bot_shape_parity_test";
                }

                @Override
                public String displayName() {
                    return "Real bot shape agreement";
                }

                @Override
                public List<GameSetting> settings() {
                    return GameSetting.common(0, 60, false);
                }

                @Override
                public Identifier defaultKit() {
                    return SkyportMinigames.id("kits/barebones");
                }

                @Override
                public GameType playerGameMode() {
                    return GameType.SURVIVAL;
                }

                @Override
                public boolean dropIn() {
                    return true;
                }

                @Override
                public int dropInCapacity(final Match match) {
                    return 4;
                }

                @Override
                public int dropInBots(final Match match) {
                    return 1
                            + (int)
                                    match.alivePlayers().stream()
                                            .filter(player -> !match.isBot(player.getUUID()))
                                            .count();
                }

                @Override
                public Arena openArena(final MinecraftServer server, final GameSettings settings)
                        throws MatchException {
                    return BoxArena.open(
                            server.overworld(), 21, Blocks.SMOOTH_STONE.defaultBlockState());
                }
            };
}
