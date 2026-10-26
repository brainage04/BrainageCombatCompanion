package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import io.github.brainage04.brainage_combat.protocol.CombatShapePayload;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import io.github.brainage04.brainage_minigames.BrainageMinigames;
import io.github.brainage04.brainage_minigames.api.MatchBots;
import io.github.brainage04.brainage_minigames.fabric.CombatShapeSync;
import io.github.brainage04.brainage_minigames.fabric.CombatTrackingSync;
import io.github.brainage04.brainage_minigames.game.CombatMode;
import io.github.brainage04.brainage_minigames.game.GameSetting;
import io.github.brainage04.brainage_minigames.game.GameSettings;
import io.github.brainage04.brainage_minigames.game.Match;
import io.github.brainage04.brainage_minigames.game.MatchException;
import io.github.brainage04.brainage_minigames.game.MatchManager;
import io.github.brainage04.brainage_minigames.game.Minigame;
import io.github.brainage04.brainage_minigames.game.TeamLayout;
import io.github.brainage04.brainage_minigames.game.arena.Arena;
import io.github.brainage04.brainage_minigames.game.arena.BoxArena;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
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
    public void runTest(ClientGameTestContext context) {
        var properties = CosmeticOnlyClientGameTest.localServerProperties();
        properties.setProperty("max-players", "4");
        ClientGameTestServers.withDedicatedServer(
                context,
                properties,
                "Real bot legacy shape",
                server -> {
                    var root = context.computeOnClient(client -> client.gameDirectory.toPath());
                    try (var trace =
                            new PrintWriter(
                                    Files.newBufferedWriter(
                                            root.resolve("legacy-bot-shape.jsonl")))) {
                        server.runOnServer(this::open);
                        server.waitFor(
                                mc ->
                                        match.alivePlayers().stream()
                                                .anyMatch(player -> match.isBot(player.getUUID())),
                                1200);
                        server.runOnServer(
                                mc -> {
                                    ServerPlayer player =
                                            match.alivePlayers().stream()
                                                    .filter(
                                                            candidate ->
                                                                    match.isBot(
                                                                            candidate.getUUID()))
                                                    .findFirst()
                                                    .orElseThrow();
                                    if (!(player instanceof SparringBotPlayer)
                                            || !MatchBots.isBot(player.getUUID()))
                                        throw new AssertionError(
                                                "Fixture did not admit a real provider-owned SparringBot");
                                    bot =
                                            BotManager.get(player.getGameProfile().name())
                                                    .orElseThrow();
                                    bot.brain().setPassive(true);
                                    BotShapeSimulation.entityId = player.getId();
                                    BotShapeSimulation.ticks = 0;
                                    origin = mc.getPlayerList().getPlayer(human).position();
                                });
                        int botId = server.computeOnServer(mc -> bot.player().getId());
                        context.waitFor(client -> client.level.getEntity(botId) != null);
                        for (CombatMode mode :
                                new CombatMode[] {CombatMode.V1_7, CombatMode.V1_8}) {
                            server.runOnServer(mc -> match.setCombatMode(mode));
                            context.waitFor(
                                    client -> CombatCompanion.POLICY.mode().equals(mode.id()));
                            context.getInput().releaseKey(options -> options.keyShift);
                            context.waitTick();
                            context.getInput().holdKey(options -> options.keyShift);
                            position(server);
                            context.waitTicks(20);
                            observe(context, server, trace, mode, true);
                            attack(context, server, trace, mode);
                        }
                        try (var peer = UnmoddedShapePeer.start(context, server, root)) {
                            server.runOnServer(
                                    mc -> {
                                        ServerPlayer nativeHuman =
                                                mc.getPlayerList()
                                                        .getPlayerByName("BotShape55Native");
                                        if (hasChannels(nativeHuman))
                                            throw new AssertionError(
                                                    "Fallback human negotiated Companion channels");
                                        try {
                                            MatchManager.join(nativeHuman, match, 0);
                                        } catch (MatchException exception) {
                                            throw new AssertionError(exception);
                                        }
                                        match.setCombatMode(CombatMode.V1_7);
                                    });
                            context.waitTicks(20);
                            fallbackClientShape = peer.crouch(context);
                            context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.7"));
                            position(server);
                            context.waitTicks(20);
                            observe(context, server, trace, CombatMode.V1_7, false);
                        }
                        if (differences != 0)
                            throw new AssertionError(
                                    "Real SparringBot legacy agreement differs: " + differences);
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    } finally {
                        context.getInput().releaseMouse(io.github.brainage04.brainage_combat_companion.MouseButtons.LEFT);
                        context.getInput().releaseKey(options -> options.keyShift);
                        server.runOnServer(
                                mc -> {
                                    BotShapeSimulation.entityId = -1;
                                    BotShapeSimulation.latest = null;
                                    if (match != null) MatchManager.stop(match);
                                });
                    }
                });
    }

    private void position(TestDedicatedServerContext server) {
        server.runOnServer(
                mc -> {
                    ServerPlayer player = mc.getPlayerList().getPlayer(human);
                    double x = Math.floor(origin.x) + 0.9;
                    double z = Math.floor(origin.z) + 0.5;
                    player.teleportTo(x, origin.y, z);
                    player.setDeltaMovement(Vec3.ZERO);
                    player.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
                    player.getInventory().setSelectedSlot(0);
                    bot.player().teleportTo(x, origin.y, z + 2.9);
                    bot.player().setDeltaMovement(Vec3.ZERO);
                    bot.player().getInventory().clearContent();
                    bot.player().setPermanentlyInvulnerable(false);
                    bot.player().setHealth(20);
                    bot.player().damageCooldownTime = 0;
                });
    }

    private void observe(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            PrintWriter trace,
            CombatMode mode,
            boolean legacy) {
        int id = server.computeOnServer(mc -> bot.player().getId());
        context.runOnClient(client -> PacketAudit.tracking.clear());
        server.runOnServer(
                mc ->
                        bot.player()
                                .teleportTo(
                                        Math.floor(origin.x) + 8.5,
                                        origin.y,
                                        Math.floor(origin.z) + 3.4));
        context.waitTicks(10);
        server.runOnServer(
                mc ->
                        bot.player()
                                .teleportTo(
                                        Math.floor(origin.x) + 0.9,
                                        origin.y,
                                        Math.floor(origin.z) + 3.4));
        context.waitTicks(12);
        var row =
                server.computeOnServer(
                        mc -> {
                            var result = new JsonObject();
                            result.addProperty("kind", "real-bot-shape");
                            result.addProperty("mode", mode.id());
                            result.addProperty("legacyExpected", legacy);
                            result.addProperty(
                                    "providerOwned",
                                    MatchBots.isBot(bot.player().getUUID())
                                            && match.isBot(bot.player().getUUID()));
                            result.addProperty("botClass", bot.player().getClass().getName());
                            result.addProperty(
                                    "botAdvertisesClientChannels", hasChannels(bot.player()));
                            result.addProperty(
                                    "serverShapeEnabled", CombatShapeSync.enabled(bot.player()));
                            result.addProperty(
                                    "serverTrackingEnabled",
                                    CombatTrackingSync.tracker(bot.player()) != null);
                            result.add("bot", ShapeParityClientGameTest.shape(bot.player()));
                            result.add(
                                    "insideActualBotSimulation",
                                    BotShapeSimulation.latest == null
                                            ? null
                                            : BotShapeSimulation.latest.deepCopy());
                            result.addProperty("simulationTicks", BotShapeSimulation.ticks);
                            ServerPlayer participant =
                                    legacy
                                            ? mc.getPlayerList().getPlayer(human)
                                            : mc.getPlayerList()
                                                    .getPlayerByName("BotShape55Native");
                            result.add("human", ShapeParityClientGameTest.shape(participant));
                            result.add(
                                    "companionHuman",
                                    ShapeParityClientGameTest.shape(
                                            mc.getPlayerList().getPlayer(human)));
                            if (!legacy) result.add("nativeClient", fallbackClientShape.deepCopy());
                            var humanTracker =
                                    CombatTrackingSync.tracker(mc.getPlayerList().getPlayer(human));
                            result.addProperty(
                                    "botUsesNativeIncomingTracking",
                                    humanTracker == null
                                            || humanTracker.nativeViewers().test(bot.player()));
                            result.addProperty(
                                    "humanAdvertisesClientChannels", hasChannels(participant));
                            result.addProperty("sourceX", bot.player().getX());
                            return result;
                        });
        context.runOnClient(
                client -> {
                    Entity remote = client.level.getEntity(id);
                    row.add("remoteClient", ShapeParityClientGameTest.shape(remote));
                    row.addProperty(
                            "receivedHistoricalTracking",
                            PacketAudit.tracking.stream()
                                    .anyMatch(payload -> payload.entityId() == id));
                    double expected =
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
                    boolean matches =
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
                    if (!matches) differences++;
                });
        trace.println(row);
        trace.flush();
    }

    private void attack(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            PrintWriter trace,
            CombatMode mode) {
        position(server);
        context.waitTicks(12);
        int id = server.computeOnServer(mc -> bot.player().getId());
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
        context.getInput().holdMouse(io.github.brainage04.brainage_combat_companion.MouseButtons.LEFT);
        context.waitTick();
        context.getInput().releaseMouse(io.github.brainage04.brainage_combat_companion.MouseButtons.LEFT);
        context.waitTicks(4);
        float health = server.computeOnServer(mc -> bot.player().getHealth());
        var row =
                context.computeOnClient(
                        client -> {
                            var result = new JsonObject();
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
        if (!row.get("matches").getAsBoolean()) differences++;
        trace.println(row);
        trace.flush();
    }

    private static boolean shape(JsonObject value, boolean legacy, CombatMode mode) {
        if (value == null) return false;
        return value.get("pose").getAsString().equals(Pose.CROUCHING.name())
                && Math.abs(value.get("height").getAsDouble() - (legacy ? 1.8 : 1.5)) < 0.000001
                && Math.abs(value.get("eye").getAsDouble() - (legacy ? 1.54 : 1.27)) < 0.000001
                && Math.abs(
                                value.get("step").getAsDouble()
                                        - (legacy && mode == CombatMode.V1_7 ? 0.5 : 0.6))
                        < 0.000001;
    }

    private static boolean hasChannels(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, CombatStatePayload.TYPE)
                && ServerPlayNetworking.canSend(player, CombatShapePayload.TYPE)
                && ServerPlayNetworking.canSend(player, CombatTrackingPayload.TYPE);
    }

    private void open(MinecraftServer server) {
        human = server.getPlayerList().getPlayers().getFirst().getUUID();
        if (!MatchBots.available()) throw new AssertionError("Real SparringBots provider missing");
        try {
            match =
                    MatchManager.open(
                            server,
                            GAME,
                            TeamLayout.parse("ffa").orElseThrow(),
                            GAME.defaultKit(),
                            (ignored, settings) -> GAME.openArena(server, settings));
            match.setCombatMode(CombatMode.V1_7);
            MatchManager.join(server.getPlayerList().getPlayer(human), match, 0);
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
                    return BrainageMinigames.id("kits/barebones");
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
                public int dropInCapacity(Match match) {
                    return 4;
                }

                @Override
                public int dropInBots(Match match) {
                    return 1
                            + (int)
                                    match.alivePlayers().stream()
                                            .filter(player -> !match.isBot(player.getUUID()))
                                            .count();
                }

                @Override
                public Arena openArena(MinecraftServer server, GameSettings settings)
                        throws MatchException {
                    return BoxArena.open(
                            server.overworld(), 21, Blocks.SMOOTH_STONE.defaultBlockState());
                }
            };
}
