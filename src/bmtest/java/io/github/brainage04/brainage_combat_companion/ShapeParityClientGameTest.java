package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import io.github.brainage04.brainage_minigames.BrainageMinigames;
import io.github.brainage04.brainage_minigames.game.GameSetting;
import io.github.brainage04.brainage_minigames.game.GameSettings;
import io.github.brainage04.brainage_minigames.game.Match;
import io.github.brainage04.brainage_minigames.game.MatchException;
import io.github.brainage04.brainage_minigames.game.MatchManager;
import io.github.brainage04.brainage_minigames.game.Minigame;
import io.github.brainage04.brainage_minigames.game.TeamLayout;
import io.github.brainage04.brainage_minigames.game.arena.Arena;
import io.github.brainage04.brainage_minigames.game.arena.BoxArena;
import io.github.brainage04.fabricmoddingconventions.ClientGameTestServers;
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

/** Observes two real clients and server dimensions across unsupported-member admission and exit. */
@SuppressWarnings("UnstableApiUsage")
public final class ShapeParityClientGameTest implements FabricClientGameTest {
    private Match match;
    private UUID primary;
    private UUID secondary;
    private ServerPlayer unsupported;
    private EmbeddedChannel unsupportedChannel;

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
                        server.runOnServer(this::openMatch);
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
                        mode(server, 0);
                        context.waitFor(client -> CombatCompanion.POLICY.mode().equals("26.2"));
                        observe(
                                context,
                                server,
                                peer,
                                trace,
                                "modern",
                                false,
                                primaryId,
                                secondaryId);
                        mode(server, 2);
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
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    } finally {
                        context.getInput().releaseKey(options -> options.keyShift);
                        server.runOnServer(
                                mc -> {
                                    if (match != null) MatchManager.stop(match);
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
        var row = new JsonObject();
        row.addProperty("stage", stage);
        row.addProperty("legacy", legacy);
        row.add("peer", peer.observe(primaryId));
        context.waitFor(
                client ->
                        client.level.getEntity(secondaryId) != null
                                && client.level.getEntity(secondaryId).getPose() == Pose.CROUCHING);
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

    private void openMatch(MinecraftServer server) {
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
        mode(server, 1);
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
