package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import io.github.brainage04.brainage_minigames.BrainageMinigames;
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
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Observes two real clients and server dimensions across unsupported-member admission and exit. */
@SuppressWarnings("UnstableApiUsage")
public final class ShapeParityClientGameTest implements FabricClientGameTest {
    private Match match;
    private Match mixedMatch;
    private UUID primary;
    private UUID secondary;
    private ServerPlayer unsupported;
    private EmbeddedChannel unsupportedChannel;
    private int trackingDifferences;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (System.getProperty("cp55.shape.role", "A").equals("B")) {
            ShapePeer.run(context);
            return;
        }
        var properties = CosmeticOnlyClientGameTest.localServerProperties();
        properties.setProperty("max-players", "4");
        ClientGameTestServers.withDedicatedServer(
                context,
                properties,
                "Legacy shape agreement",
                server -> {
                    var root = context.computeOnClient(client -> client.gameDirectory.toPath());
                    try (ShapePeer peer = ShapePeer.start(context, server, root);
                            var trace =
                                    new PrintWriter(
                                            Files.newBufferedWriter(
                                                    root.resolve("legacy-shape.jsonl")))) {
                        server.runOnServer(mc -> openMatch(mc, 1));
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.8"));
                        context.getInput().holdKey(options -> options.keyShift);
                        int primaryId =
                                server.computeOnServer(
                                        mc -> mc.getPlayerList().getPlayer(primary).getId());
                        int secondaryId =
                                server.computeOnServer(
                                        mc -> mc.getPlayerList().getPlayer(secondary).getId());
                        context.waitFor(client -> client.level.getEntity(secondaryId) != null);
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "all-companion-1.8",
                                true,
                                primaryId,
                                secondaryId);
                        server.runOnServer(
                                mc -> {
                                    ServerPlayer target = mc.getPlayerList().getPlayer(secondary);
                                    target.teleportTo(
                                            target.getX() + 0.002, target.getY(), target.getZ());
                                    reopenMatch(mc, 0);
                                });
                        context.waitTicks(4);
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("26.2"));
                        observeNativeResume(context, server, trace, secondaryId);
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "modern",
                                false,
                                primaryId,
                                secondaryId);
                        server.runOnServer(mc -> reopenMatch(mc, 2));
                        context.waitTicks(4);
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.7"));
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "all-companion-1.7",
                                true,
                                primaryId,
                                secondaryId);
                        observeSneakEye(context, root);
                        server.runOnServer(this::admitUnsupported);
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "unsupported-joined-mid-match",
                                false,
                                primaryId,
                                secondaryId);
                        server.runOnServer(mc -> leave(unsupported));
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "unsupported-left-mid-match",
                                true,
                                primaryId,
                                secondaryId);
                        server.runOnServer(mc -> join(unsupported));
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "unsupported-rejoined",
                                false,
                                primaryId,
                                secondaryId);
                        server.runOnServer(
                                mc -> {
                                    mc.getPlayerList().remove(unsupported);
                                    unsupportedChannel.finishAndReleaseAll();
                                    unsupported = null;
                                    unsupportedChannel = null;
                                });
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "unsupported-disconnected",
                                true,
                                primaryId,
                                secondaryId);
                        observeMixedModes(context, server, peer, trace, primaryId, secondaryId);
                        server.runOnServer(mc -> MatchManager.stop(match));
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("26.2"));
                        // The peer remains online, but both players have left the legacy match.
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "match-stopped",
                                false,
                                primaryId,
                                secondaryId);
                        if (trackingDifferences != 0)
                            throw new AssertionError(
                                    "Historical remote tracking differs: " + trackingDifferences);
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    } finally {
                        context.getInput().releaseKey(options -> options.keyShift);
                        server.runOnServer(
                                mc -> {
                                    if (match != null) MatchManager.stop(match);
                                    if (mixedMatch != null) MatchManager.stop(mixedMatch);
                                    if (unsupported != null) mc.getPlayerList().remove(unsupported);
                                    if (unsupportedChannel != null)
                                        unsupportedChannel.finishAndReleaseAll();
                                });
                    }
                });
    }

    private static void observeSneakEye(ClientGameTestContext context, java.nio.file.Path root) {
        try (var trace =
                new PrintWriter(Files.newBufferedWriter(root.resolve("legacy-sneak-eye.jsonl")))) {
            float offset = 0.2F * 0.4F;
            context.getInput().releaseKey(options -> options.keyShift);
            for (int step = 1; step <= 6; step++) {
                float previous = offset;
                offset *= 0.4F;
                double expected = (double) 1.62F - offset;
                double expectedHalf =
                        (double) 1.62F - (previous + ((double) offset - previous) * 0.5);
                int releaseTick = step;
                context.waitTick();
                var row =
                        context.computeOnClient(
                                client -> {
                                    var player = client.player;
                                    var observation = new JsonObject();
                                    observation.addProperty("releaseTick", releaseTick);
                                    observation.addProperty("entityTick", player.tickCount);
                                    observation.addProperty("expectedEye", expected);
                                    observation.addProperty(
                                            "observedEye",
                                            player.getEyePosition(1).y - player.getY());
                                    observation.addProperty("expectedHalfEye", expectedHalf);
                                    observation.addProperty(
                                            "observedHalfEye",
                                            player.getEyePosition(0.5F).y
                                                    - (player.yo
                                                            + (player.getY() - player.yo) * 0.5));
                                    return observation;
                                });
                trace.println(row);
                trace.flush();
                if (Math.abs(row.get("observedEye").getAsDouble() - expected) > 1.0E-10
                        || Math.abs(row.get("observedHalfEye").getAsDouble() - expectedHalf)
                                > 1.0E-10) {
                    throw new AssertionError("Historical sneaking ray differs: " + row);
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(3);
        }
    }

    private void observe(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            ShapePeer peer,
            PrintWriter trace,
            String stage,
            boolean legacy,
            int primaryId,
            int secondaryId) {
        context.waitTicks(12);
        float expectedStep = legacy && !stage.equals("all-companion-1.8") ? 0.5F : 0.6F;
        var row = new JsonObject();
        row.addProperty("stage", stage);
        row.addProperty("legacy", legacy);
        row.add("peer", peer.observe(primaryId, legacy, expectedStep, expectedStep));
        context.waitFor(
                client ->
                        ShapePeer.crouched(client.player, legacy, expectedStep)
                                && ShapePeer.crouched(
                                        client.level.getEntity(secondaryId), legacy, expectedStep));
        row.add(
                "client",
                context.computeOnClient(
                        client -> {
                            var state = new JsonObject();
                            state.add("self", shape(client.player));
                            state.add("remote", shape(client.level.getEntity(secondaryId)));
                            return state;
                        }));
        row.add(
                "server",
                server.computeOnServer(
                        mc -> {
                            var state = new JsonObject();
                            state.add("primary", shape(mc.getPlayerList().getPlayer(primary)));
                            state.add("secondary", shape(mc.getPlayerList().getPlayer(secondary)));
                            if (unsupported != null) state.add("unsupported", shape(unsupported));
                            return state;
                        }));
        trace.println(row);
        trace.flush();
        for (String side : List.of("client", "peer", "server")) {
            for (var entry : row.getAsJsonObject(side).entrySet()) {
                boolean expected = legacy && !entry.getKey().equals("unsupported");
                var actual = entry.getValue().getAsJsonObject();
                float height = expected ? 1.8F : 1.5F;
                float eye = expected ? 1.54F : 1.27F;
                float step = expected && !stage.equals("all-companion-1.8") ? 0.5F : 0.6F;
                if (Float.floatToIntBits(actual.get("step").getAsFloat())
                        != Float.floatToIntBits(step)) {
                    throw new AssertionError(
                            "Legacy step height differs: "
                                    + side
                                    + "/"
                                    + entry.getKey()
                                    + " "
                                    + row);
                }
                if (Float.floatToIntBits(actual.get("crouchHeight").getAsFloat())
                                != Float.floatToIntBits(height)
                        || Float.floatToIntBits(actual.get("crouchEye").getAsFloat())
                                != Float.floatToIntBits(eye)
                        || !entry.getKey().equals("unsupported")
                                && (!actual.get("pose").getAsString().equals("CROUCHING")
                                        || Float.floatToIntBits(actual.get("height").getAsFloat())
                                                != Float.floatToIntBits(height)
                                        || Float.floatToIntBits(actual.get("eye").getAsFloat())
                                                != Float.floatToIntBits(eye))) {
                    throw new AssertionError(
                            "Legacy sneak shape differs: "
                                    + side
                                    + "/"
                                    + entry.getKey()
                                    + " "
                                    + row);
                }
            }
        }
        server.runOnServer(
                mc -> {
                    if (unsupportedChannel == null) return;
                    unsupportedChannel.flushOutbound();
                    boolean leaked =
                            unsupportedChannel.outboundMessages().stream()
                                    .anyMatch(
                                            packet ->
                                                    packet
                                                                    instanceof
                                                                    ClientboundCustomPayloadPacket
                                                                            custom
                                                            && custom.payload()
                                                                    .type()
                                                                    .id()
                                                                    .getPath()
                                                                    .equals("combat_shape"));
                    if (leaked)
                        throw new AssertionError("Unsupported player received a shape payload");
                });
        observeTracking(context, server, trace, stage, legacy, secondaryId, true);
    }

    private void observeTracking(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            PrintWriter trace,
            String stage,
            boolean legacy,
            int secondaryId,
            boolean application) {
        context.runOnClient(client -> PacketAudit.tracking.clear());
        Vec3 origin =
                server.computeOnServer(mc -> mc.getPlayerList().getPlayer(secondary).position());
        // Spawn encoding and the first 1.7 tracker base can differ by one unit. Force a
        // historical absolute teleport before comparing the later size-dependent rounding.
        server.runOnServer(
                mc -> {
                    ServerPlayer target = mc.getPlayerList().getPlayer(secondary);
                    target.teleportTo(
                            Math.floor(origin.x) + 8.5, target.getY(), Math.floor(origin.z) + 0.5);
                });
        context.waitTicks(16);
        server.runOnServer(
                mc -> {
                    ServerPlayer target = mc.getPlayerList().getPlayer(secondary);
                    target.teleportTo(
                            Math.floor(origin.x) + 0.9, target.getY(), Math.floor(origin.z) + 0.9);
                });
        context.waitTicks(16);
        Vec3 source =
                server.computeOnServer(mc -> mc.getPlayerList().getPlayer(secondary).position());
        Vec3 observed =
                context.computeOnClient(client -> client.level.getEntity(secondaryId).position());
        boolean old17 = legacy && !stage.equals("all-companion-1.8");
        double expectedX = legacy ? tracked(source.x, old17) : source.x;
        double expectedZ = legacy ? tracked(source.z, old17) : source.z;
        // Native relative packets have 1/4096 precision; legacy targets must be exact 1/32 values.
        double tolerance = legacy ? 0.000001 : 1.0 / 4096.0;
        boolean matches =
                Math.abs(observed.x - expectedX) < tolerance
                        && Math.abs(observed.z - expectedZ) < tolerance;
        var row = new JsonObject();
        row.addProperty("kind", application ? "tracking" : "mixed-mode-tracking");
        row.addProperty("stage", stage);
        row.addProperty("legacy", legacy);
        row.addProperty("sourceX", source.x);
        row.addProperty("sourceZ", source.z);
        row.addProperty("expectedX", expectedX);
        row.addProperty("expectedZ", expectedZ);
        row.addProperty("observedX", observed.x);
        row.addProperty("observedZ", observed.z);
        row.addProperty("tolerance", tolerance);
        row.addProperty("matches", matches);
        row.add(
                "packets",
                context.computeOnClient(
                        client -> {
                            var packets = new JsonArray();
                            for (var payload : PacketAudit.tracking) {
                                if (payload.entityId() != secondaryId) continue;
                                var packet = new JsonObject();
                                packet.addProperty("mode", payload.mode());
                                packet.addProperty("kind", payload.kind());
                                packet.addProperty("x", payload.x());
                                packet.addProperty("y", payload.y());
                                packet.addProperty("z", payload.z());
                                packets.add(packet);
                            }
                            return packets;
                        }));
        trace.println(row);
        trace.flush();
        if (!matches) trackingDifferences++;
        if (application)
            trackingDifferences += TrackingEvidence.check(context, trace, secondaryId, legacy);
    }

    private void observeMixedModes(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            ShapePeer peer,
            PrintWriter trace,
            int primaryId,
            int secondaryId) {
        server.runOnServer(
                mc -> {
                    ServerPlayer target = mc.getPlayerList().getPlayer(secondary);
                    Vec3 origin = target.position();
                    leave(target);
                    try {
                        mixedMatch =
                                MatchManager.open(
                                        mc,
                                        SHAPE_GAME,
                                        TeamLayout.parse("ffa").orElseThrow(),
                                        SHAPE_GAME.defaultKit(),
                                        (ignored, settings) -> SHAPE_GAME.openArena(mc, settings));
                        mixedMatch.setCombatMode(CombatMode.V1_8);
                        MatchManager.join(target, mixedMatch, 0);
                        target.teleportTo(origin.x, origin.y, origin.z);
                    } catch (MatchException exception) {
                        throw new AssertionError(exception);
                    }
                });
        context.waitTicks(12);
        peer.observe(primaryId, true, 0.6F, 0.5F);
        observeTracking(context, server, trace, "target-other-mode", false, secondaryId, false);
        server.runOnServer(mc -> mixedMatch.setCombatMode(CombatMode.V1_7));
        context.waitTicks(12);
        peer.observe(primaryId, true, 0.5F, 0.5F);
        observeTracking(context, server, trace, "target-matching-mode", true, secondaryId, false);
        server.runOnServer(mc -> match.setCombatMode(CombatMode.V1_8));
        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.8"));
        context.waitTicks(12);
        peer.observe(primaryId, true, 0.5F, 0.6F);
        observeTracking(context, server, trace, "observer-other-mode", false, secondaryId, false);
        server.runOnServer(mc -> match.setCombatMode(CombatMode.V1_7));
        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("1.7"));
        context.waitTicks(12);
        peer.observe(primaryId, true, 0.5F, 0.5F);
        observeTracking(context, server, trace, "observer-matching-mode", true, secondaryId, false);
        server.runOnServer(
                mc -> {
                    MatchManager.stop(mixedMatch);
                    mixedMatch = null;
                    join(mc.getPlayerList().getPlayer(secondary));
                });
    }

    private void observeNativeResume(
            ClientGameTestContext context,
            TestDedicatedServerContext server,
            PrintWriter trace,
            int secondaryId) {
        server.runOnServer(
                mc -> {
                    ServerPlayer target = mc.getPlayerList().getPlayer(secondary);
                    target.teleportTo(target.getX() + 0.01, target.getY(), target.getZ());
                });
        context.waitTicks(8);
        Vec3 source =
                server.computeOnServer(mc -> mc.getPlayerList().getPlayer(secondary).position());
        Vec3 observed =
                context.computeOnClient(client -> client.level.getEntity(secondaryId).position());
        boolean matches = Math.abs(source.x - observed.x) < 1.0 / 4096.0;
        var row = new JsonObject();
        row.addProperty("kind", "native-resume");
        row.addProperty("sourceX", source.x);
        row.addProperty("observedX", observed.x);
        row.addProperty("matches", matches);
        trace.println(row);
        trace.flush();
        if (!matches) trackingDifferences++;
    }

    private static double tracked(double coordinate, boolean old17) {
        if (!old17) return Math.floor(coordinate * 32.0) / 32.0;
        double offset = coordinate - (Math.floor(coordinate) + 0.5);
        return (offset < -0.3125 || offset >= 0.0 && offset < 0.3125
                        ? Math.floor(coordinate * 32.0)
                        : Math.ceil(coordinate * 32.0))
                / 32.0;
    }

    static JsonObject shape(Entity entity) {
        if (entity == null) throw new AssertionError("Shape observation lost its tracked player");
        var result = new JsonObject();
        result.addProperty("id", entity.getId());
        result.addProperty("pose", entity.getPose().name());
        result.addProperty("height", entity.getBbHeight());
        result.addProperty("eye", entity.getEyeHeight());
        result.addProperty("crouchHeight", entity.getDimensions(Pose.CROUCHING).height());
        result.addProperty("crouchEye", entity.getDimensions(Pose.CROUCHING).eyeHeight());
        result.addProperty("step", entity.maxUpStep());
        return result;
    }

    private void openMatch(MinecraftServer server, int combatMode) {
        primary =
                server.getPlayerList().getPlayers().stream()
                        .filter(player -> !player.getGameProfile().name().equals("Shape55B"))
                        .findFirst()
                        .orElseThrow()
                        .getUUID();
        secondary =
                server.getPlayerList().getPlayers().stream()
                        .filter(player -> player.getGameProfile().name().equals("Shape55B"))
                        .findFirst()
                        .orElseThrow()
                        .getUUID();
        mode(server, combatMode);
        try {
            match =
                    MatchManager.open(
                            server,
                            SHAPE_GAME,
                            TeamLayout.parse("ffa").orElseThrow(),
                            SHAPE_GAME.defaultKit(),
                            (ignored, settings) -> SHAPE_GAME.openArena(server, settings));
            join(server.getPlayerList().getPlayer(primary));
            join(server.getPlayerList().getPlayer(secondary));
        } catch (MatchException exception) {
            throw new AssertionError(exception);
        }
    }

    /**
     * BM captures every gameplay rule when a match opens (since 8386bf260, so also in the shipped 26.2
     * freeze) and the live server applies a rule change to the next match, so a mode transition stops
     * the match and opens a new one with the same players.
     */
    private void reopenMatch(MinecraftServer server, int combatMode) {
        if (match != null) MatchManager.stop(match);
        openMatch(server, combatMode);
    }

    private void admitUnsupported(MinecraftServer server) {
        var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "Shape55Vanilla"), false);
        unsupported =
                new ServerPlayer(
                        server,
                        server.overworld(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        unsupportedChannel = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, unsupported, cookie);
        unsupported.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        unsupported.setShiftKeyDown(true);
        join(unsupported);
    }

    private void join(ServerPlayer player) {
        try {
            MatchManager.join(player, match, 0);
        } catch (MatchException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void leave(ServerPlayer player) {
        try {
            MatchManager.leave(player);
        } catch (MatchException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void mode(TestDedicatedServerContext server, int value) {
        server.runOnServer(mc -> mode(mc, value));
    }

    private static void mode(MinecraftServer server, int value) {
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack(),
                        "gamerule brainage_minigames:combat_mode " + value);
    }

    private static final Minigame SHAPE_GAME =
            new Minigame() {
                @Override
                public String id() {
                    return "shape_parity_test";
                }

                @Override
                public String displayName() {
                    return "Shape agreement test";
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
                public Arena openArena(MinecraftServer server, GameSettings settings)
                        throws MatchException {
                    return BoxArena.open(
                            server.overworld(), 21, Blocks.SMOOTH_STONE.defaultBlockState());
                }
            };
}
