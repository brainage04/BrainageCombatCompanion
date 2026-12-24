package io.github.brainage04.brainage_combat_companion;

import static io.github.brainage04.brainage_combat_companion.GameTestUtil.check;

import com.google.gson.JsonObject;
import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatShapePayload;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.skyport_minigames.game.CombatRules;
import io.github.brainage04.skyport_minigames.game.EnumMatchPhase;
import io.github.brainage04.skyport_minigames.game.Match;
import io.github.brainage04.skyport_minigames.game.MatchException;
import io.github.brainage04.skyport_minigames.game.MatchManager;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("UnstableApiUsage") // the client GameTest API is experimental
public final class SwimParityClientGameTest implements FabricClientGameTest {
    private static final double START_X = 100.5;
    private static final double START_Y = 64.0;
    private static final double START_Z = 100.5;
    private static final int BASE_X = 100;
    private static final int BASE_Y = 64;
    private static final int BASE_Z = 100;
    private static final int COURSE_MIN_X = -8;
    private static final int COURSE_MAX_X = 70;
    private static final int COURSE_HALF_Z = 14;
    private static final int SHALLOW_FIRST = 2;
    private static final int SHALLOW_LAST = 5;
    private static final int POOL_FIRST = 6;
    private static final int POOL_LAST = 33;
    private static final int TUNNEL_FIRST = POOL_LAST + 1;
    private static final int TUNNEL_LAST = 44;
    private static final int TUNNEL_EXIT_PLATFORM_LAST = 52;
    private static final double TUNNEL_START_X = BASE_X + POOL_LAST - 2.5;
    private static final double DRY_STAND_X = BASE_X + TUNNEL_LAST + 2.5;
    private static final double DRY_LAND_Y = BASE_Y - 2;
    private static final double GLIDE_X = START_X;
    private static final double GLIDE_Y = 70.0;
    private static final double GLIDE_Z = BASE_Z + 11.5;
    private static final float STRAIGHT_YAW = -90.0F;
    private static final float TURNED_YAW = -60.0F;
    private static final int WALK_IN_TICKS = 55;
    private static final int CROUCH_TICKS = 110;
    // Short enough to stay in the water: above it 1.7 air movement applies.
    private static final int UP_TICKS = 9;
    private static final int SURFACE_TICKS = 13;
    private static final int DRY_TICKS = 25;
    private static final int CAMERA_SETTLE_TICKS = 20;
    private static final int GLIDE_TICKS = 80;
    private static final int RESPAWN_SNEAK_TICKS = 10;
    private static final float LEGACY_STAND_EYE_HEIGHT = 1.62F;
    private static final float LEGACY_SNEAK_EYE_HEIGHT = 1.54F;
    private static final float LEGACY_SNEAK_HEIGHT = 1.8F;
    private static final float VANILLA_SNEAK_EYE_HEIGHT = 1.27F;
    private static final float VANILLA_SNEAK_HEIGHT = 1.5F;
    private static final double CAMERA_TOLERANCE = 1.0E-3;
    private static final double HANDOVER_TOLERANCE = 0.0101;
    private static final Predicate<Row> CROSSED = row -> crouchWalk(row) && row.client().inWater();
    private static final Set<String> RESET_STAGES =
            Set.of("crouch_in", "tunnel_enter", "glide", "respawn_swim", "respawn_sneak");
    // Float order of operations can differ by 3.2E-4 across combat modes.
    private static final double MOTION_TOLERANCE = 1.0E-3;
    private static final double EYE_TOLERANCE = 1.0E-4;
    private static final double BOB_TOLERANCE = 0.005;
    private static final Field EXHAUSTION = exhaustionField();

    private enum Scenario {
        VANILLA("vanilla 26.3", 0, true, null, false, "unknown", false),
        OTHER_SERVER_ON("no agreement, sneak on", 0, true, Boolean.TRUE, false, "unknown", true),
        MODERN("26.3 agreed, sneak off", 0, false, null, true, "26.3", false),
        MODERN_ON("26.3 agreed, sneak on", 0, false, Boolean.TRUE, true, "26.3", true),
        LEGACY_ON("1.7 agreed, sneak on", 1, false, null, true, "1.7", true),
        LEGACY_OFF("1.7 agreed, sneak off", 1, false, Boolean.FALSE, true, "1.7", false);

        private final String label;
        private final int mode;
        private final boolean resetPolicy;
        private final @Nullable Boolean overrideSneak;
        private final boolean expectedAgreed;
        private final String expectedMode;
        private final boolean expectedCosmetic;

        Scenario(
                final String label,
                final int mode,
                final boolean resetPolicy,
                final @Nullable Boolean overrideSneak,
                final boolean expectedAgreed,
                final String expectedMode,
                final boolean expectedCosmetic) {
            this.label = label;
            this.mode = mode;
            this.resetPolicy = resetPolicy;
            this.overrideSneak = overrideSneak;
            this.expectedAgreed = expectedAgreed;
            this.expectedMode = expectedMode;
            this.expectedCosmetic = expectedCosmetic;
        }

        private String label() {
            return this.label;
        }

        private int mode() {
            return this.mode;
        }

        private String modeName() {
            return this.mode == 1 ? "1.7" : "26.3";
        }

        private boolean resetPolicy() {
            return this.resetPolicy;
        }

        private @Nullable Boolean overrideSneak() {
            return this.overrideSneak;
        }

        private boolean expectedAgreed() {
            return this.expectedAgreed;
        }

        private String expectedMode() {
            return this.expectedMode;
        }

        private boolean expectedCosmetic() {
            return this.expectedCosmetic;
        }
    }

    private record ModelPose(
            float headX,
            float headY,
            float headZ,
            float rightArmX,
            float rightArmY,
            float rightArmZ,
            float leftArmX,
            float leftArmY,
            float leftArmZ,
            float rightLegX,
            float rightLegY,
            float rightLegZ,
            float leftLegX,
            float leftLegY,
            float leftLegZ) {}

    private record ClientSample(
            int playerId,
            String mode,
            boolean agreed,
            boolean cosmeticSneak,
            boolean legacyShape,
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            float yaw,
            String pose,
            float eyeHeight,
            double eyeY,
            float bbHeight,
            boolean sprinting,
            boolean swimming,
            boolean crawling,
            boolean fallFlying,
            boolean usingItem,
            boolean crouching,
            boolean inWater,
            boolean eyeInWater,
            boolean onGround,
            double cameraHeight,
            double cameraRendered,
            float cameraEyeHeight,
            float cameraEyeHeightOld,
            float cameraPartial,
            int cameraEntityId,
            long cameraSequence,
            float bobM00,
            float bobM01,
            float bobM02,
            float bobM10,
            float bobM11,
            float bobM12,
            float bobM20,
            float bobM21,
            float bobM22,
            int bobEntityId,
            long bobSequence,
            ModelPose model) {}

    private record ServerSample(
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            float yaw,
            String pose,
            float eyeHeight,
            double eyeY,
            float bbHeight,
            boolean sprinting,
            boolean swimming,
            boolean crawling,
            boolean fallFlying,
            boolean crouching,
            boolean inWater,
            boolean eyeInWater,
            float exhaustion,
            int foodLevel,
            float saturation) {}

    private record Row(int tick, String stage, ClientSample client, ServerSample server) {}

    @Override
    public void runTest(final ClientGameTestContext context) {
        final BmClientGameTest fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Vanilla swimming parity course",
                server -> {
                    server.runOnServer(SwimParityClientGameTest::buildCourse);
                    context.runOnClient(client -> client.options.framerateLimit().set(20));
                    final String traceName = "swim-vanilla-parity.jsonl";
                    try (PrintWriter trace = GameTestUtil.openTrace(context, traceName)) {
                        final Map<String, List<Row>> traces = new LinkedHashMap<>();
                        for (final Scenario scenario : Scenario.values()) {
                            traces.put(
                                    scenario.label(),
                                    runScenario(context, server, fixture, trace, scenario));
                        }
                        compareScenarios(traces);
                        checkCoverage(traces.get(Scenario.VANILLA.label()));
                    } catch (final IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        context.runOnClient(client -> TestCosmeticOverride.setSneak(null));
                        releaseAll(context);
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }

    private static List<Row> runScenario(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final BmClientGameTest fixture,
            final PrintWriter trace,
            final Scenario scenario)
            throws IOException {
        context.runOnClient(client -> TestCosmeticOverride.setSneak(scenario.overrideSneak()));
        prepareScenario(context, server, fixture, scenario);
        final List<Row> rows = new ArrayList<>();
        int tick = 0;
        try {
            resetSegment(context, server, START_X, START_Y, START_Z, STRAIGHT_YAW, 80);
            context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
            tick = record(context, server, trace, scenario, rows, tick, "start", 1);
            context.getInput().holdKey(options -> options.keyUp);
            tick = record(context, server, trace, scenario, rows, tick, "walk_in", WALK_IN_TICKS);
            tick = record(context, server, trace, scenario, rows, tick, "swim", 12);
            context.getInput().holdKey(options -> options.keySprint);
            tick = record(context, server, trace, scenario, rows, tick, "sprint_swim", 22);
            context.getInput().holdKey(options -> options.keyJump);
            tick = record(context, server, trace, scenario, rows, tick, "up", UP_TICKS);
            context.getInput().releaseKey(options -> options.keyJump);
            context.getInput().holdKey(options -> options.keyShift);
            tick = record(context, server, trace, scenario, rows, tick, "down", 12);
            context.getInput().releaseKey(options -> options.keyShift);
            context.getInput().lookAt(TURNED_YAW, 0.0F);
            tick = record(context, server, trace, scenario, rows, tick, "turn", 8);
            context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
            tick = record(context, server, trace, scenario, rows, tick, "straight", 8);
            context.getInput().holdKey(options -> options.keyUse);
            tick = record(context, server, trace, scenario, rows, tick, "use", 10);
            context.getInput().releaseKey(options -> options.keyUse);
            context.getInput().releaseKey(options -> options.keySprint);
            context.getInput().releaseKey(options -> options.keyUp);
            tick = record(context, server, trace, scenario, rows, tick, "stop", 3);
            context.getInput().holdKey(options -> options.keyUp);
            context.getInput().holdKey(options -> options.keyShift);
            tick = record(context, server, trace, scenario, rows, tick, "sneak", 12);
            context.getInput().releaseKey(options -> options.keyShift);
            context.getInput().holdKey(options -> options.keyJump);
            context.getInput().holdKey(options -> options.keySprint);
            tick = record(context, server, trace, scenario, rows, tick, "surface", SURFACE_TICKS);
            context.getInput().releaseKey(options -> options.keyJump);
            context.getInput().holdKey(options -> options.keyShift);
            tick = record(context, server, trace, scenario, rows, tick, "dive", 15);
            releaseAll(context);

            resetSegment(context, server, START_X, START_Y, START_Z, STRAIGHT_YAW, 80);
            context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
            context.getInput().holdKey(options -> options.keyShift);
            context.getInput().holdKey(options -> options.keyUp);
            tick = record(context, server, trace, scenario, rows, tick, "crouch_in", CROUCH_TICKS);
            context.getInput().releaseKey(options -> options.keyUp);
            context.getInput().holdKey(options -> options.keyDown);
            tick = record(context, server, trace, scenario, rows, tick, "crouch_out", CROUCH_TICKS);
            context.getInput().releaseKey(options -> options.keyDown);
            context.getInput().releaseKey(options -> options.keyShift);
            tick = record(context, server, trace, scenario, rows, tick, "crouch_dry", 10);
            releaseAll(context);

            resetSegment(context, server, TUNNEL_START_X, 62.0, START_Z, STRAIGHT_YAW, 80);
            context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
            context.getInput().holdKey(options -> options.keyUp);
            context.getInput().holdKey(options -> options.keySprint);
            tick = record(context, server, trace, scenario, rows, tick, "tunnel_enter", 20);
            tick = record(context, server, trace, scenario, rows, tick, "tunnel", 70);
            tick = record(context, server, trace, scenario, rows, tick, "tunnel_exit", 20);
            releaseAll(context);
            tick = record(context, server, trace, scenario, rows, tick, "dry_stand", DRY_TICKS);
            context.getInput().holdKey(options -> options.keyShift);
            tick = record(context, server, trace, scenario, rows, tick, "dry_sneak", DRY_TICKS);
            releaseAll(context);

            context.waitTicks(CAMERA_SETTLE_TICKS);
            resetSegment(context, server, GLIDE_X, GLIDE_Y, GLIDE_Z, STRAIGHT_YAW, 2);
            context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
            context.getInput().holdKey(options -> options.keyJump);
            context.getInput().holdKey(options -> options.keyUp);
            for (int i = 0; i < GLIDE_TICKS; i++) {
                tick = record(context, server, trace, scenario, rows, tick, "glide", 1);
                if (rows.get(rows.size() - 1).client().onGround()) {
                    break;
                }
            }
            releaseAll(context);
            tick = record(context, server, trace, scenario, rows, tick, "glide_land", 10);

            resetSegment(context, server, START_X + 10.0, 62.0, START_Z, STRAIGHT_YAW, 10);
            context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
            context.getInput().holdKey(options -> options.keyUp);
            context.getInput().holdKey(options -> options.keySprint);
            tick = record(context, server, trace, scenario, rows, tick, "respawn_swim", 10);
            releaseAll(context);
            killAndRespawn(context, server);
            server.runOnServer(
                    mc -> resetPlayer(mc, DRY_STAND_X, DRY_LAND_Y, START_Z, STRAIGHT_YAW));
            context.waitTicks(2);
            if (scenario.expectedMode.equals("1.7")) {
                context.runOnClient(
                        client -> {
                            CombatCompanion.POLICY.receive(
                                    new CombatStatePayload(
                                            CombatProtocol.VERSION, "1.7", true, false));
                            LegacySneakShape.receive(
                                    new CombatShapePayload(
                                            CombatProtocol.VERSION,
                                            new int[] {client.player.getId()}));
                        });
            }
            context.runOnClient(client -> resetClientPlayer(client, STRAIGHT_YAW));
            context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
            context.getInput().holdKey(options -> options.keyShift);
            tick =
                    record(
                            context,
                            server,
                            trace,
                            scenario,
                            rows,
                            tick,
                            "respawn_sneak",
                            RESPAWN_SNEAK_TICKS);
            releaseAll(context);
        } finally {
            context.runOnClient(client -> TestCosmeticOverride.setSneak(null));
        }
        trace.flush();
        return rows;
    }

    private static int record(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final PrintWriter trace,
            final Scenario scenario,
            final List<Row> rows,
            final int startTick,
            final String stage,
            final int ticks) {
        int tick = startTick;
        for (int i = 0; i < ticks; i++) {
            context.waitTick();
            final Row row =
                    new Row(
                            tick,
                            stage,
                            context.computeOnClient(SwimParityClientGameTest::clientSample),
                            server.computeOnServer(SwimParityClientGameTest::serverSample));
            validateRow(scenario, rows, row);
            rows.add(row);
            writeRow(trace, scenario, row);
            tick++;
        }
        return tick;
    }

    private static void prepareScenario(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final BmClientGameTest fixture,
            final Scenario scenario) {
        server.runOnServer(
                mc -> {
                    fixture.reopenForMode(mc, scenario.mode());
                    markOpponentBot(fixture);
                });
        startMatch(context, server);
        context.runOnClient(client -> CombatCompanion.POLICY.reset());
        clearSentCombatState(server);
        context.waitFor(client -> CombatCompanion.POLICY.agreed());
        context.waitFor(client -> CombatCompanion.POLICY.mode().equals(scenario.modeName()));
        if (scenario.resetPolicy()) {
            context.runOnClient(
                    client -> {
                        CombatCompanion.POLICY.reset();
                        CombatCompanion.CONFIG.reset();
                    });
            context.waitTicks(2);
        } else {
            context.runOnClient(client -> CombatCompanion.CONFIG.reset());
            context.waitTicks(2);
        }
        context.runOnClient(
                client -> {
                    check(
                            CombatCompanion.POLICY.agreed() == scenario.expectedAgreed(),
                            scenario.label() + ": combat agreement");
                    check(
                            CombatCompanion.POLICY.mode().equals(scenario.expectedMode()),
                            scenario.label() + ": combat mode " + CombatCompanion.POLICY.mode());
                    check(
                            CombatCompanion.enabled(EnumCosmetic.SNEAK)
                                    == scenario.expectedCosmetic(),
                            scenario.label() + ": sneak cosmetic state");
                });
        releaseAll(context);
        context.runOnClient(
                client -> {
                    client.gui.setScreen(null);
                    if (client.player != null) {
                        client.player.closeContainer();
                    }
                });
        server.runOnServer(SwimParityClientGameTest::resetPlayer);
        context.waitTicks(2);
        context.runOnClient(client -> resetClientPlayer(client, STRAIGHT_YAW));
        context.waitTicks(100);
        if (scenario.expectedMode().equals("1.7")) {
            final boolean serverShape =
                    server.computeOnServer(
                            mc -> {
                                try {
                                    final ServerPlayer player = local(mc);
                                    final Class<?> sync =
                                            Class.forName(
                                                    "io.github.brainage04.skyport_minigames.fabric.CombatShapeSync");
                                    final boolean enabled =
                                            (boolean)
                                                    sync.getDeclaredMethod(
                                                                    "enabled", ServerPlayer.class)
                                                            .invoke(null, player);
                                    if (enabled) {
                                        return true;
                                    }
                                    final Class<?> clientSync =
                                            Class.forName(
                                                    "io.github.brainage04.skyport_minigames.fabric.CombatClientSync");
                                    final boolean legacySent =
                                            (boolean)
                                                    clientSync
                                                            .getDeclaredMethod(
                                                                    "legacyStateSent",
                                                                    ServerPlayer.class)
                                                            .invoke(null, player);
                                    final java.lang.reflect.Field enabledField =
                                            sync.getDeclaredField("ENABLED");
                                    enabledField.setAccessible(true);
                                    final Map<?, ?> enabledMap = (Map<?, ?>) enabledField.get(null);
                                    throw new AssertionError(
                                            "enabled=false legacySent="
                                                    + legacySent
                                                    + " classic="
                                                    + CombatRules.classic(player)
                                                    + " canState="
                                                    + ServerPlayNetworking.canSend(
                                                            player, CombatStatePayload.TYPE)
                                                    + " canShape="
                                                    + ServerPlayNetworking.canSend(
                                                            player, CombatShapePayload.TYPE)
                                                    + " canTrack="
                                                    + ServerPlayNetworking.canSend(
                                                            player, CombatTrackingPayload.TYPE)
                                                    + " enabledMapSize="
                                                    + enabledMap.size());
                                } catch (final ReflectiveOperationException failure) {
                                    throw new AssertionError(failure);
                                }
                            });
            final boolean clientShape =
                    context.computeOnClient(client -> LegacySneakShape.enabled(client.player));
            check(serverShape, scenario.label() + ": server shape disabled");
            check(clientShape, scenario.label() + ": client shape disabled");
        }
    }

    private static void resetSegment(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final double x,
            final double y,
            final double z,
            final float yaw,
            final int settleTicks) {
        releaseAll(context);
        server.runOnServer(mc -> resetPlayer(mc, x, y, z, yaw));
        context.waitTicks(2);
        context.runOnClient(client -> resetClientPlayer(client, yaw));
        context.waitTicks(settleTicks);
    }

    private static void killAndRespawn(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        server.runOnServer(
                mc -> {
                    final ServerPlayer player = local(mc);
                    player.damageCooldownTime = 0;
                    player.hurtServer(
                            player.level(),
                            player.level().damageSources().genericKill(),
                            Float.MAX_VALUE);
                });
        boolean dead = false;
        for (int tick = 0; tick < 200 && !dead; tick++) {
            context.waitTick();
            dead =
                    server.computeOnServer(
                            mc -> {
                                final ServerPlayer player = local(mc);
                                return player.isDeadOrDying()
                                        || player.getHealth() <= 0.0F
                                        || player.gameMode.getGameModeForPlayer()
                                                == GameType.SPECTATOR;
                            });
        }
        check(dead, "The player never died");
        context.runOnClient(
                client -> {
                    client.player.respawn();
                    client.gui.setScreen(null);
                });
        context.waitTicks(10);
    }

    private static void clearSentCombatState(final TestDedicatedServerContext server) {
        server.runOnServer(
                mc -> {
                    try {
                        final Field sentField =
                                Class.forName(
                                                "io.github.brainage04.skyport_minigames.fabric.CombatClientSync")
                                        .getDeclaredField("SENT");
                        sentField.setAccessible(true);
                        final Map<?, ?> sent = (Map<?, ?>) sentField.get(null);
                        sent.remove(local(mc));
                    } catch (final ReflectiveOperationException failure) {
                        throw new AssertionError(failure);
                    }
                });
    }

    @SuppressWarnings("unchecked") // the reflected bot set is generic
    private static void markOpponentBot(final BmClientGameTest fixture) {
        try {
            final Field opponentField = BmClientGameTest.class.getDeclaredField("opponent");
            opponentField.setAccessible(true);
            final ServerPlayer opponent = (ServerPlayer) opponentField.get(fixture);
            final Class<?> bots =
                    Class.forName("io.github.brainage04.skyport_minigames.api.MatchBots");
            final Field ownersField = bots.getDeclaredField("OWNERS");
            ownersField.setAccessible(true);
            final Map<Object, Object> owners = (Map<Object, Object>) ownersField.get(null);
            owners.put(opponent.getUUID(), null);
        } catch (final ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void startMatch(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        server.runOnServer(
                mc -> {
                    final Match match = MatchManager.matchOf(local(mc).getUUID()).orElseThrow();
                    try {
                        if (match.phase() == EnumMatchPhase.LOBBY && !match.isStarting()) {
                            match.startNow(true);
                        }
                    } catch (final MatchException failure) {
                        throw new AssertionError(failure);
                    }
                });
        boolean active = false;
        for (int tick = 0; tick < 1200 && !active; tick++) {
            context.waitTick();
            active =
                    server.computeOnServer(
                            mc ->
                                    MatchManager.matchOf(local(mc).getUUID())
                                            .map(match -> match.phase() == EnumMatchPhase.ACTIVE)
                                            .orElse(false));
        }
        check(active, "The match never became active");
        context.waitTicks(5);
    }

    private static void buildCourse(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final BlockState stone = Blocks.STONE.defaultBlockState();
        final BlockState water = Blocks.WATER.defaultBlockState();
        final BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = COURSE_MIN_X; x <= COURSE_MAX_X; x++) {
            for (int z = -COURSE_HALF_Z; z <= COURSE_HALF_Z; z++) {
                final boolean shallow =
                        x >= SHALLOW_FIRST && x <= SHALLOW_LAST && Math.abs(z) <= 10;
                final boolean pool = x >= POOL_FIRST && x <= POOL_LAST && Math.abs(z) <= 10;
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 3, BASE_Z + z), stone, 3);
                if (pool) {
                    level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 2, BASE_Z + z), water, 3);
                    level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 1, BASE_Z + z), water, 3);
                } else if (shallow) {
                    level.setBlock(
                            new BlockPos(BASE_X + x, BASE_Y - 1, BASE_Z + z),
                            Blocks.STONE_SLAB
                                    .defaultBlockState()
                                    .setValue(BlockStateProperties.WATERLOGGED, true),
                            3);
                } else {
                    level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 2, BASE_Z + z), stone, 3);
                    // A crouching 1.7 player stops at a drop of half a block, so the shore is
                    // lower.
                    level.setBlock(
                            new BlockPos(BASE_X + x, BASE_Y - 1, BASE_Z + z),
                            x == SHALLOW_FIRST - 1 ? Blocks.MUD.defaultBlockState() : stone,
                            3);
                }
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y, BASE_Z + z), air, 3);
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y + 1, BASE_Z + z), air, 3);
            }
        }
        for (int x = TUNNEL_FIRST; x <= TUNNEL_LAST; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 2, BASE_Z + z), air, 3);
            }
        }
        for (int x = TUNNEL_LAST + 1; x <= TUNNEL_EXIT_PLATFORM_LAST; x++) {
            for (int z = -3; z <= 3; z++) {
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 2, BASE_Z + z), air, 3);
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 1, BASE_Z + z), air, 3);
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y, BASE_Z + z), air, 3);
            }
        }
    }

    private static void resetPlayer(final MinecraftServer server) {
        resetPlayer(server, START_X, START_Y, START_Z, STRAIGHT_YAW);
    }

    private static void resetPlayer(
            final MinecraftServer server,
            final double x,
            final double y,
            final double z,
            final float yaw) {
        final ServerPlayer player = local(server);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKED_BEEF, 64));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        player.getInventory().setSelectedSlot(0);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(8);
        player.getFoodData().setSaturation(5.0F);
        setExhaustion(player.getFoodData(), 0.0F);
        player.removeAllEffects();
        player.tickCount = 0;
        player.walkAnimation.stop();
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().flying = false;
        player.setDeltaMovement(Vec3.ZERO);
        player.setSwimming(false);
        player.setSprinting(false);
        player.stopFallFlying();
        player.setPose(Pose.STANDING);
        player.resetFallDistance();
        player.connection.teleport(x, y, z, yaw, 0.0F);
    }

    private static void resetClientPlayer(final Minecraft client, final float yaw) {
        final LocalPlayer player = client.player;
        player.setDeltaMovement(Vec3.ZERO);
        player.setSwimming(false);
        player.setSprinting(false);
        player.stopFallFlying();
        player.tickCount = 0;
        player.walkAnimation.stop();
        player.setPose(Pose.STANDING);
        player.resetFallDistance();
        player.setYRot(yaw);
        player.setXRot(0.0F);
        player.yRotO = yaw;
        player.xRotO = 0.0F;
        player.xo = player.getX();
        player.yo = player.getY();
        player.zo = player.getZ();
        player.getInventory().setSelectedSlot(0);
    }

    private static void releaseAll(final ClientGameTestContext context) {
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keyDown);
        context.getInput().releaseKey(options -> options.keySprint);
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().releaseKey(options -> options.keyUse);
        context.getInput().releaseKey(options -> options.keyShift);
    }

    private static ClientSample clientSample(final Minecraft client) {
        final LocalPlayer player = client.player;
        final Vec3 movement = player.getDeltaMovement();
        final CameraProbe.Snapshot camera = CameraProbe.latest();
        final BobProbe.Snapshot bob = BobProbe.latest();
        final ModelPose model = modelPose(player);
        return new ClientSample(
                player.getId(),
                CombatCompanion.POLICY.mode(),
                CombatCompanion.POLICY.agreed(),
                CombatCompanion.enabled(EnumCosmetic.SNEAK),
                LegacySneakShape.enabled(player),
                player.getX(),
                player.getY(),
                player.getZ(),
                movement.x,
                movement.y,
                movement.z,
                player.getYRot(),
                player.getPose().name(),
                player.getEyeHeight(),
                player.getEyeY() - player.getY(),
                player.getBbHeight(),
                player.isSprinting(),
                player.isSwimming(),
                player.isVisuallyCrawling(),
                player.isFallFlying(),
                player.isUsingItem(),
                player.isCrouching(),
                player.isInWater(),
                player.isEyeInFluid(FluidTags.WATER),
                player.onGround(),
                camera.height(),
                camera.rendered(),
                camera.eyeHeight(),
                camera.eyeHeightOld(),
                camera.partial(),
                camera.entityId(),
                camera.sequence(),
                bob.m00(),
                bob.m01(),
                bob.m02(),
                bob.m10(),
                bob.m11(),
                bob.m12(),
                bob.m20(),
                bob.m21(),
                bob.m22(),
                bob.entityId(),
                bob.sequence(),
                model);
    }

    @SuppressWarnings("unchecked") // the renderer lookup is generic
    private static ModelPose modelPose(final LocalPlayer player) {
        final AvatarRenderer<AbstractClientPlayer> renderer =
                (AvatarRenderer<AbstractClientPlayer>)
                        (Object)
                                Minecraft.getInstance()
                                        .getEntityRenderDispatcher()
                                        .getRenderer(player);
        final AvatarRenderState state = renderer.createRenderState(player, 1.0F);
        final PlayerModel model = renderer.getModel();
        model.setupAnim(state);
        return new ModelPose(
                model.head.xRot,
                model.head.yRot,
                model.head.zRot,
                model.rightArm.xRot,
                model.rightArm.yRot,
                model.rightArm.zRot,
                model.leftArm.xRot,
                model.leftArm.yRot,
                model.leftArm.zRot,
                model.rightLeg.xRot,
                model.rightLeg.yRot,
                model.rightLeg.zRot,
                model.leftLeg.xRot,
                model.leftLeg.yRot,
                model.leftLeg.zRot);
    }

    private static ServerSample serverSample(final MinecraftServer server) {
        final ServerPlayer player = local(server);
        final Vec3 movement = player.getDeltaMovement();
        return new ServerSample(
                player.getX(),
                player.getY(),
                player.getZ(),
                movement.x,
                movement.y,
                movement.z,
                player.getYRot(),
                player.getPose().name(),
                player.getEyeHeight(),
                player.getEyeY() - player.getY(),
                player.getBbHeight(),
                player.isSprinting(),
                player.isSwimming(),
                player.isVisuallyCrawling(),
                player.isFallFlying(),
                player.isCrouching(),
                player.isInWater(),
                player.isEyeInFluid(FluidTags.WATER),
                exhaustion(player.getFoodData()),
                player.getFoodData().getFoodLevel(),
                player.getFoodData().getSaturationLevel());
    }

    private static ServerPlayer local(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
                .filter(player -> !player.getGameProfile().name().equals("cc_opponent"))
                .findFirst()
                .orElseThrow();
    }

    private static void validateRow(
            final Scenario scenario, final List<Row> previous, final Row row) {
        final ClientSample sample = row.client();
        final String prefix = scenario.label() + " tick " + row.tick() + " (" + row.stage() + "): ";
        if (!sample.mode().equals(scenario.expectedMode())) {
            throw new AssertionError(
                    prefix
                            + "mode expected "
                            + scenario.expectedMode()
                            + " actual "
                            + sample.mode());
        }
        if (sample.agreed() != scenario.expectedAgreed()) {
            throw new AssertionError(
                    prefix
                            + "agreement expected "
                            + scenario.expectedAgreed()
                            + " actual "
                            + sample.agreed());
        }
        if (sample.cosmeticSneak() != scenario.expectedCosmetic()) {
            throw new AssertionError(
                    prefix
                            + "cosmetic expected "
                            + scenario.expectedCosmetic()
                            + " actual "
                            + sample.cosmeticSneak());
        }
        validateFinite(prefix, sample);
        if (sample.cameraEntityId() != sample.playerId()) {
            throw new AssertionError(
                    prefix
                            + "camera owner "
                            + sample.cameraEntityId()
                            + " does not match player "
                            + sample.playerId());
        }
        if (sample.bobEntityId() != sample.playerId()) {
            throw new AssertionError(
                    prefix
                            + "bob owner "
                            + sample.bobEntityId()
                            + " does not match player "
                            + sample.playerId());
        }
        if (!previous.isEmpty()) {
            final ClientSample last = previous.get(previous.size() - 1).client();
            if (sample.cameraSequence() <= last.cameraSequence()) {
                throw new AssertionError(
                        prefix
                                + "camera sequence "
                                + sample.cameraSequence()
                                + " did not advance from "
                                + last.cameraSequence());
            }
            if (sample.bobSequence() <= last.bobSequence()) {
                throw new AssertionError(
                        prefix
                                + "bob sequence "
                                + sample.bobSequence()
                                + " did not advance from "
                                + last.bobSequence());
            }
            if (!RESET_STAGES.contains(row.stage())
                    || previous.get(previous.size() - 1).stage().equals(row.stage())) {
                checkVanillaEasing(prefix, last, sample);
                if (comparedState(sample)
                        || easesSinceWater(previous, row)
                        || crouchWalk(row) && previous.stream().anyMatch(CROSSED)) {
                    checkEvenCamera(prefix, last, sample);
                }
            }
        }
    }

    private static boolean easesSinceWater(final List<Row> previous, final Row row) {
        String stage = row.stage();
        for (int i = previous.size() - 1; i >= 0; i--) {
            final Row before = previous.get(i);
            if (RESET_STAGES.contains(stage) && !before.stage().equals(stage)) {
                return false;
            }
            stage = before.stage();
            final ClientSample client = before.client();
            if (comparedState(client)) {
                return true;
            }
            if (Math.abs(client.eyeHeight() - client.cameraEyeHeight())
                            + Math.abs(client.cameraEyeHeight() - client.cameraEyeHeightOld())
                    < HANDOVER_TOLERANCE) {
                return false;
            }
        }
        return false;
    }

    private static void checkEvenCamera(
            final String prefix, final ClientSample last, final ClientSample sample) {
        final double drawn =
                sample.cameraEyeHeightOld()
                        + (sample.cameraEyeHeight() - sample.cameraEyeHeightOld())
                                * sample.cameraPartial();
        check(
                Math.abs(sample.cameraEyeHeightOld() - last.cameraEyeHeight()) < HANDOVER_TOLERANCE
                        && Math.abs(sample.cameraRendered() - drawn) < HANDOVER_TOLERANCE,
                prefix
                        + "the camera was at "
                        + last.cameraEyeHeight()
                        + ", starts at "
                        + sample.cameraEyeHeightOld()
                        + " and is drawn at "
                        + sample.cameraRendered()
                        + " instead of "
                        + drawn);
    }

    /** Camera.tick moves half the way to the eye height of the tick before, and frames blend it. */
    private static void checkVanillaEasing(
            final String prefix, final ClientSample last, final ClientSample sample) {
        if (!comparedState(last) || !comparedState(sample)) {
            return;
        }
        final double eased =
                last.cameraEyeHeight() + (last.eyeHeight() - last.cameraEyeHeight()) / 2.0;
        final double rendered =
                last.cameraEyeHeight()
                        + (sample.cameraEyeHeight() - last.cameraEyeHeight())
                                * sample.cameraPartial();
        check(
                Math.abs(sample.cameraEyeHeight() - eased) < CAMERA_TOLERANCE
                        && Math.abs(sample.cameraRendered() - rendered) < CAMERA_TOLERANCE,
                prefix
                        + "camera eye "
                        + sample.cameraEyeHeight()
                        + " drawn at "
                        + sample.cameraRendered()
                        + ", vanilla eases to "
                        + eased
                        + " and draws "
                        + rendered);
    }

    private static void validateFinite(final String prefix, final ClientSample sample) {
        final double[] values = {
            sample.x(),
            sample.y(),
            sample.z(),
            sample.vx(),
            sample.vy(),
            sample.vz(),
            sample.yaw(),
            sample.eyeHeight(),
            sample.eyeY(),
            sample.bbHeight(),
            sample.cameraHeight(),
            sample.cameraRendered(),
            sample.cameraEyeHeight(),
            sample.cameraEyeHeightOld(),
            sample.cameraPartial(),
            sample.bobM00(),
            sample.bobM01(),
            sample.bobM02(),
            sample.bobM10(),
            sample.bobM11(),
            sample.bobM12(),
            sample.bobM20(),
            sample.bobM21(),
            sample.bobM22(),
            sample.model().headX(),
            sample.model().headY(),
            sample.model().headZ(),
            sample.model().rightArmX(),
            sample.model().rightArmY(),
            sample.model().rightArmZ(),
            sample.model().leftArmX(),
            sample.model().leftArmY(),
            sample.model().leftArmZ(),
            sample.model().rightLegX(),
            sample.model().rightLegY(),
            sample.model().rightLegZ(),
            sample.model().leftLegX(),
            sample.model().leftLegY(),
            sample.model().leftLegZ()
        };
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i])) {
                throw new AssertionError(prefix + "non-finite sample value at index " + i);
            }
        }
    }

    private static void writeRow(final PrintWriter trace, final Scenario scenario, final Row row) {
        final JsonObject root = new JsonObject();
        root.addProperty("scenario", scenario.label());
        root.addProperty("tick", row.tick());
        root.addProperty("stage", row.stage());
        final JsonObject client = new JsonObject();
        final ClientSample sample = row.client();
        client.addProperty("mode", sample.mode());
        client.addProperty("agreed", sample.agreed());
        client.addProperty("cosmetic_sneak", sample.cosmeticSneak());
        client.addProperty("legacy_shape", sample.legacyShape());
        client.addProperty("x", sample.x());
        client.addProperty("y", sample.y());
        client.addProperty("z", sample.z());
        client.addProperty("vx", sample.vx());
        client.addProperty("vy", sample.vy());
        client.addProperty("vz", sample.vz());
        client.addProperty("yaw", sample.yaw());
        client.addProperty("pose", sample.pose());
        client.addProperty("eye_height", sample.eyeHeight());
        client.addProperty("eye_y", sample.eyeY());
        client.addProperty("bb_height", sample.bbHeight());
        client.addProperty("sprinting", sample.sprinting());
        client.addProperty("swimming", sample.swimming());
        client.addProperty("crawling", sample.crawling());
        client.addProperty("fall_flying", sample.fallFlying());
        client.addProperty("using_item", sample.usingItem());
        client.addProperty("crouching", sample.crouching());
        client.addProperty("in_water", sample.inWater());
        client.addProperty("eye_in_water", sample.eyeInWater());
        client.addProperty("on_ground", sample.onGround());
        client.addProperty("camera_height", sample.cameraHeight());
        client.addProperty("camera_rendered", sample.cameraRendered());
        client.addProperty("camera_eye_height", sample.cameraEyeHeight());
        client.addProperty("camera_eye_height_old", sample.cameraEyeHeightOld());
        client.addProperty("camera_partial", sample.cameraPartial());
        client.addProperty("camera_entity", sample.cameraEntityId());
        client.addProperty("camera_sequence", sample.cameraSequence());
        client.addProperty("bob_m00", sample.bobM00());
        client.addProperty("bob_m01", sample.bobM01());
        client.addProperty("bob_m02", sample.bobM02());
        client.addProperty("bob_m10", sample.bobM10());
        client.addProperty("bob_m11", sample.bobM11());
        client.addProperty("bob_m12", sample.bobM12());
        client.addProperty("bob_m20", sample.bobM20());
        client.addProperty("bob_m21", sample.bobM21());
        client.addProperty("bob_m22", sample.bobM22());
        client.addProperty("bob_sequence", sample.bobSequence());
        client.addProperty("model_head_x", sample.model().headX());
        client.addProperty("model_head_y", sample.model().headY());
        client.addProperty("model_head_z", sample.model().headZ());
        client.addProperty("model_right_arm_x", sample.model().rightArmX());
        client.addProperty("model_right_arm_y", sample.model().rightArmY());
        client.addProperty("model_right_arm_z", sample.model().rightArmZ());
        client.addProperty("model_left_arm_x", sample.model().leftArmX());
        client.addProperty("model_left_arm_y", sample.model().leftArmY());
        client.addProperty("model_left_arm_z", sample.model().leftArmZ());
        client.addProperty("model_right_leg_x", sample.model().rightLegX());
        client.addProperty("model_right_leg_y", sample.model().rightLegY());
        client.addProperty("model_right_leg_z", sample.model().rightLegZ());
        client.addProperty("model_left_leg_x", sample.model().leftLegX());
        client.addProperty("model_left_leg_y", sample.model().leftLegY());
        client.addProperty("model_left_leg_z", sample.model().leftLegZ());
        root.add("client", client);
        final JsonObject server = new JsonObject();
        final ServerSample remote = row.server();
        server.addProperty("x", remote.x());
        server.addProperty("y", remote.y());
        server.addProperty("z", remote.z());
        server.addProperty("vx", remote.vx());
        server.addProperty("vy", remote.vy());
        server.addProperty("vz", remote.vz());
        server.addProperty("yaw", remote.yaw());
        server.addProperty("pose", remote.pose());
        server.addProperty("eye_height", remote.eyeHeight());
        server.addProperty("eye_y", remote.eyeY());
        server.addProperty("bb_height", remote.bbHeight());
        server.addProperty("sprinting", remote.sprinting());
        server.addProperty("swimming", remote.swimming());
        server.addProperty("crawling", remote.crawling());
        server.addProperty("fall_flying", remote.fallFlying());
        server.addProperty("crouching", remote.crouching());
        server.addProperty("in_water", remote.inWater());
        server.addProperty("eye_in_water", remote.eyeInWater());
        server.addProperty("exhaustion", remote.exhaustion());
        server.addProperty("food_level", remote.foodLevel());
        server.addProperty("saturation", remote.saturation());
        root.add("server", server);
        trace.println(root);
    }

    private static boolean comparedState(final ClientSample sample) {
        return sample.inWater() || sample.swimming() || sample.crawling() || sample.fallFlying();
    }

    private static void compareScenarios(final Map<String, List<Row>> traces) {
        final List<Row> baseline = traces.get(Scenario.VANILLA.label());
        final double baselineMaxCameraStep = maxCameraStep(baseline);
        for (final Scenario scenario : Scenario.values()) {
            if (scenario == Scenario.VANILLA) {
                continue;
            }
            final List<Row> other = traces.get(scenario.label());
            if (baseline.size() != other.size()) {
                throw new AssertionError(
                        scenario.label()
                                + ": "
                                + other.size()
                                + " ticks, baseline has "
                                + baseline.size());
            }
            compareTransitions(scenario, "swimming", ClientSample::swimming, 1, baseline, other);
            compareTransitions(scenario, "glide", ClientSample::fallFlying, 0, baseline, other);
            checkCrouchShape(scenario, other);
            for (int i = 0; i < baseline.size(); i++) {
                final Row expected = baseline.get(i);
                final Row actual = other.get(i);
                if (scenario.mode() == 1 && crouchWalk(actual)) {
                    continue;
                }
                final boolean settled =
                        i > 0
                                && comparedState(baseline.get(i - 1).client())
                                && comparedState(other.get(i - 1).client());
                // The server ends a glide, so its pose may change a tick apart
                // (compareTransitions).
                final String difference =
                        expected.client().fallFlying() == actual.client().fallFlying()
                                ? compareRows(expected, actual, settled)
                                : compareMotion(expected.client(), actual.client());
                if (difference != null) {
                    throw new AssertionError(
                            scenario.label()
                                    + " differs first at tick "
                                    + actual.tick()
                                    + " ("
                                    + actual.stage()
                                    + "): "
                                    + difference
                                    + " baseline="
                                    + describe(expected)
                                    + " actual="
                                    + describe(actual));
                }
            }
            if (scenario.mode() == 1) {
                checkLegacyDryHandoff(scenario, baseline, other, baselineMaxCameraStep);
            }
        }
    }

    /** Crouching on land is slower in 1.7, so these walks reach the water at another tick. */
    private static boolean crouchWalk(final Row row) {
        return row.stage().equals("crouch_in") || row.stage().equals("crouch_out");
    }

    private static void checkCrouchShape(final Scenario scenario, final List<Row> rows) {
        int wet = 0;
        int dry = 0;
        int dryAgain = 0;
        ClientSample before = null;
        final double step =
                ((scenario.mode() == 1 ? LEGACY_SNEAK_EYE_HEIGHT : LEGACY_STAND_EYE_HEIGHT)
                                - VANILLA_SNEAK_EYE_HEIGHT)
                        / 2.0;
        for (final Row row : rows) {
            final ClientSample client = row.client();
            if (!crouchWalk(row) || before == null && !client.crouching()) {
                continue;
            }
            check(
                    client.crouching(),
                    scenario.label() + " tick " + row.tick() + ": lost its crouch with Shift held");
            if (before != null
                    && Math.abs(client.cameraHeight() - before.cameraHeight())
                            > step + CAMERA_TOLERANCE) {
                throw new AssertionError(
                        scenario.label()
                                + " tick "
                                + row.tick()
                                + " ("
                                + row.stage()
                                + "): the camera jumps from "
                                + before.cameraHeight()
                                + " to "
                                + client.cameraHeight());
            }
            before = client;
            final boolean legacy = scenario.mode() == 1 && !client.inWater();
            final float height = legacy ? LEGACY_SNEAK_HEIGHT : VANILLA_SNEAK_HEIGHT;
            final float eye = legacy ? LEGACY_SNEAK_EYE_HEIGHT : VANILLA_SNEAK_EYE_HEIGHT;
            if (Math.abs(client.bbHeight() - height) > EYE_TOLERANCE
                    || Math.abs(client.eyeHeight() - eye) > EYE_TOLERANCE) {
                throw new AssertionError(
                        scenario.label()
                                + " tick "
                                + row.tick()
                                + " ("
                                + row.stage()
                                + "): crouching "
                                + (client.inWater() ? "in water" : "on land")
                                + " with box "
                                + client.bbHeight()
                                + " and eye "
                                + client.eyeHeight()
                                + ", expected "
                                + height
                                + " and "
                                + eye);
            }
            if (client.inWater()) {
                wet++;
            } else if (wet == 0) {
                dry++;
            } else {
                dryAgain++;
            }
        }
        final Row last =
                rows.stream().filter(SwimParityClientGameTest::crouchWalk).toList().getLast();
        if (wet == 0 || dry == 0 || dryAgain == 0 || last.client().inWater()) {
            throw new AssertionError(
                    scenario.label()
                            + ": the crouched walk had "
                            + dry
                            + " dry, "
                            + wet
                            + " wet and "
                            + dryAgain
                            + " dry ticks again and ended "
                            + (last.client().inWater() ? "in water" : "on land"));
        }
    }

    private static void compareTransitions(
            final Scenario scenario,
            final String name,
            final Predicate<ClientSample> state,
            final int startTolerance,
            final List<Row> baseline,
            final List<Row> actual) {
        final List<Integer> expected = transitions(state, baseline);
        final List<Integer> observed = transitions(state, actual);
        if (expected.size() != observed.size()) {
            throw new AssertionError(
                    scenario.label()
                            + ": "
                            + name
                            + " transitions expected "
                            + expected
                            + " actual "
                            + observed);
        }
        for (int i = 0; i < expected.size(); i++) {
            final int tolerance = i % 2 == 0 ? startTolerance : 1;
            if (Math.abs(expected.get(i) - observed.get(i)) > tolerance) {
                throw new AssertionError(
                        scenario.label()
                                + ": "
                                + name
                                + " transition "
                                + i
                                + " expected tick "
                                + expected.get(i)
                                + " actual tick "
                                + observed.get(i));
            }
        }
    }

    private static List<Integer> transitions(
            final Predicate<ClientSample> state, final List<Row> rows) {
        final List<Integer> transitions = new ArrayList<>();
        boolean previous = false;
        for (final Row row : rows) {
            final boolean current = state.test(row.client());
            if (current != previous) {
                transitions.add(row.tick());
                previous = current;
            }
        }
        if (previous) {
            transitions.add(rows.get(rows.size() - 1).tick() + 1);
        }
        return transitions;
    }

    private static double maxCameraStep(final List<Row> rows) {
        double maximum = 0.0;
        for (int i = 1; i < rows.size(); i++) {
            maximum =
                    Math.max(
                            maximum,
                            Math.abs(
                                    rows.get(i).client().cameraHeight()
                                            - rows.get(i - 1).client().cameraHeight()));
        }
        return maximum;
    }

    private static void checkLegacyDryHandoff(
            final Scenario scenario,
            final List<Row> baseline,
            final List<Row> other,
            final double baselineMaxCameraStep) {
        boolean seenWater = false;
        for (int i = 0; i < other.size(); i++) {
            final Row row = other.get(i);
            final ClientSample client = row.client();
            if (comparedState(client)) {
                seenWater = true;
            }
            if (!seenWater) {
                continue;
            }
            final boolean dry =
                    client.onGround()
                            && !client.inWater()
                            && !client.swimming()
                            && !client.crawling()
                            && !client.fallFlying();
            if (!dry) {
                continue;
            }
            if (i > 0) {
                final ClientSample previous = other.get(i - 1).client();
                final double step = Math.abs(client.cameraHeight() - previous.cameraHeight());
                if (step > baselineMaxCameraStep + CAMERA_TOLERANCE) {
                    throw new AssertionError(
                            scenario.label()
                                    + " tick "
                                    + row.tick()
                                    + " ("
                                    + row.stage()
                                    + "): dry camera step "
                                    + step
                                    + " exceeds vanilla easing "
                                    + baselineMaxCameraStep);
                }
            }
            if (row.stage().equals("dry_stand")
                    && isLastStageTick(other, i)
                    && Math.abs(client.cameraHeight() - LEGACY_STAND_EYE_HEIGHT)
                            > CAMERA_TOLERANCE) {
                throw new AssertionError(
                        scenario.label()
                                + " tick "
                                + row.tick()
                                + " ("
                                + row.stage()
                                + "): settled standing camera "
                                + client.cameraHeight()
                                + ", expected "
                                + LEGACY_STAND_EYE_HEIGHT);
            }
            if (row.stage().equals("dry_sneak")
                    && isLastStageTick(other, i)
                    && Math.abs(client.cameraHeight() - LEGACY_SNEAK_EYE_HEIGHT)
                            > CAMERA_TOLERANCE) {
                throw new AssertionError(
                        scenario.label()
                                + " tick "
                                + row.tick()
                                + " ("
                                + row.stage()
                                + "): settled sneaking camera "
                                + client.cameraHeight()
                                + ", expected "
                                + LEGACY_SNEAK_EYE_HEIGHT);
            }
            if (row.stage().equals("respawn_sneak")
                    && Math.abs(client.cameraHeight() - LEGACY_SNEAK_EYE_HEIGHT)
                            > CAMERA_TOLERANCE) {
                throw new AssertionError(
                        scenario.label()
                                + " tick "
                                + row.tick()
                                + " ("
                                + row.stage()
                                + "): respawn sneak camera "
                                + client.cameraHeight()
                                + ", expected "
                                + LEGACY_SNEAK_EYE_HEIGHT);
            }
        }
    }

    private static boolean isLastStageTick(final List<Row> rows, final int index) {
        return index + 1 == rows.size()
                || !rows.get(index + 1).stage().equals(rows.get(index).stage());
    }

    private static String compareMotion(final ClientSample left, final ClientSample right) {
        String difference = compareNumber("client x", left.x(), right.x(), MOTION_TOLERANCE);
        if (difference == null) {
            difference = compareNumber("client y", left.y(), right.y(), MOTION_TOLERANCE);
        }
        if (difference == null) {
            difference = compareNumber("client z", left.z(), right.z(), MOTION_TOLERANCE);
        }
        if (difference == null) {
            difference = compareNumber("client vx", left.vx(), right.vx(), MOTION_TOLERANCE);
        }
        if (difference == null) {
            difference = compareNumber("client vy", left.vy(), right.vy(), MOTION_TOLERANCE);
        }
        if (difference == null) {
            difference = compareNumber("client vz", left.vz(), right.vz(), MOTION_TOLERANCE);
        }
        return difference;
    }

    private static String compareRows(final Row expected, final Row actual, final boolean settled) {
        final ClientSample left = expected.client();
        final ClientSample right = actual.client();
        if (!comparedState(left) && !comparedState(right)) {
            return null;
        }
        String difference = compareMotion(left, right);
        if (difference == null) {
            difference = compareNumber("client yaw", left.yaw(), right.yaw(), EYE_TOLERANCE);
        }
        if (difference == null) {
            difference = compareText("client pose", left.pose(), right.pose());
        }
        if (difference == null) {
            difference =
                    compareNumber(
                            "client eye height",
                            left.eyeHeight(),
                            right.eyeHeight(),
                            EYE_TOLERANCE);
        }
        if (difference == null) {
            difference = compareNumber("client eye y", left.eyeY(), right.eyeY(), EYE_TOLERANCE);
        }
        if (difference == null) {
            difference =
                    compareNumber(
                            "client box height", left.bbHeight(), right.bbHeight(), EYE_TOLERANCE);
        }
        if (difference == null) {
            difference = compareFlag("client sprinting", left.sprinting(), right.sprinting());
        }
        if (difference == null) {
            difference = compareFlag("client crawling", left.crawling(), right.crawling());
        }
        if (difference == null) {
            difference = compareFlag("client fall flying", left.fallFlying(), right.fallFlying());
        }
        if (difference == null) {
            difference = compareFlag("client using item", left.usingItem(), right.usingItem());
        }
        if (difference == null) {
            difference = compareFlag("client crouching", left.crouching(), right.crouching());
        }
        if (difference == null) {
            difference = compareFlag("client in water", left.inWater(), right.inWater());
        }
        if (difference == null) {
            difference = compareFlag("client eye in water", left.eyeInWater(), right.eyeInWater());
        }
        if (difference == null) {
            difference = compareFlag("client on ground", left.onGround(), right.onGround());
        }
        if (difference == null) {
            difference =
                    compareNumber(
                            "camera height",
                            left.cameraHeight(),
                            right.cameraHeight(),
                            CAMERA_TOLERANCE);
        }
        // The 1.7 view tilt from land fades out within the first tick in water.
        if (settled) {
            difference = compareBob(difference, left, right);
        }
        // Standing in water keeps the 1.7 body, so that a sword block stays visible.
        if (settled && (left.swimming() || left.crawling() || left.fallFlying())) {
            difference = compareModel(difference, left.model(), right.model());
        }
        return difference;
    }

    private static String compareBob(
            final String current, final ClientSample left, final ClientSample right) {
        String difference = current;
        final String[] names = {
            "bob m00", "bob m01", "bob m02",
            "bob m10", "bob m11", "bob m12",
            "bob m20", "bob m21", "bob m22"
        };
        final float[] leftValues = {
            left.bobM00(), left.bobM01(), left.bobM02(),
            left.bobM10(), left.bobM11(), left.bobM12(),
            left.bobM20(), left.bobM21(), left.bobM22()
        };
        final float[] rightValues = {
            right.bobM00(), right.bobM01(), right.bobM02(),
            right.bobM10(), right.bobM11(), right.bobM12(),
            right.bobM20(), right.bobM21(), right.bobM22()
        };
        for (int i = 0; i < names.length && difference == null; i++) {
            difference = compareNumber(names[i], leftValues[i], rightValues[i], BOB_TOLERANCE);
        }
        return difference;
    }

    private static String compareModel(
            final String current, final ModelPose left, final ModelPose right) {
        String difference = current;
        final String[] names = {
            "model head x", "model head y", "model head z",
            "model right arm x", "model right arm y", "model right arm z",
            "model left arm x", "model left arm y", "model left arm z",
            "model right leg x", "model right leg y", "model right leg z",
            "model left leg x", "model left leg y", "model left leg z"
        };
        final float[] leftValues = {
            left.headX(), left.headY(), left.headZ(),
            left.rightArmX(), left.rightArmY(), left.rightArmZ(),
            left.leftArmX(), left.leftArmY(), left.leftArmZ(),
            left.rightLegX(), left.rightLegY(), left.rightLegZ(),
            left.leftLegX(), left.leftLegY(), left.leftLegZ()
        };
        final float[] rightValues = {
            right.headX(), right.headY(), right.headZ(),
            right.rightArmX(), right.rightArmY(), right.rightArmZ(),
            right.leftArmX(), right.leftArmY(), right.leftArmZ(),
            right.rightLegX(), right.rightLegY(), right.rightLegZ(),
            right.leftLegX(), right.leftLegY(), right.leftLegZ()
        };
        for (int i = 0; i < names.length && difference == null; i++) {
            difference = compareNumber(names[i], leftValues[i], rightValues[i], EYE_TOLERANCE);
        }
        return difference;
    }

    private static String compareNumber(
            final String field,
            final double expected,
            final double actual,
            final double tolerance) {
        return Math.abs(expected - actual) > tolerance
                ? field
                        + " expected "
                        + expected
                        + " actual "
                        + actual
                        + " difference "
                        + Math.abs(expected - actual)
                : null;
    }

    private static String compareText(
            final String field, final String expected, final String actual) {
        return expected.equals(actual)
                ? null
                : field + " expected " + expected + " actual " + actual;
    }

    private static String compareFlag(
            final String field, final boolean expected, final boolean actual) {
        return expected == actual ? null : field + " expected " + expected + " actual " + actual;
    }

    private static String describe(final Row row) {
        final ClientSample client = row.client();
        final ServerSample server = row.server();
        return "client{pos="
                + client.x()
                + ","
                + client.y()
                + ","
                + client.z()
                + " vel="
                + client.vx()
                + ","
                + client.vy()
                + ","
                + client.vz()
                + " yaw="
                + client.yaw()
                + " pose="
                + client.pose()
                + " eye="
                + client.eyeHeight()
                + "/"
                + client.eyeY()
                + " box="
                + client.bbHeight()
                + " sprint="
                + client.sprinting()
                + " swim="
                + client.swimming()
                + " crawl="
                + client.crawling()
                + " glide="
                + client.fallFlying()
                + " use="
                + client.usingItem()
                + " crouch="
                + client.crouching()
                + " water="
                + client.inWater()
                + "/"
                + client.eyeInWater()
                + " ground="
                + client.onGround()
                + " camera="
                + client.cameraHeight()
                + " bob00="
                + client.bobM00()
                + " modelHeadX="
                + client.model().headX()
                + " modelArmZ="
                + client.model().rightArmZ()
                + "} server{pos="
                + server.x()
                + ","
                + server.y()
                + ","
                + server.z()
                + " vel="
                + server.vx()
                + ","
                + server.vy()
                + ","
                + server.vz()
                + " pose="
                + server.pose()
                + " eye="
                + server.eyeHeight()
                + "/"
                + server.eyeY()
                + " box="
                + server.bbHeight()
                + " sprint="
                + server.sprinting()
                + " swim="
                + server.swimming()
                + " crawl="
                + server.crawling()
                + " glide="
                + server.fallFlying()
                + " crouch="
                + server.crouching()
                + " exhaustion="
                + server.exhaustion()
                + "}";
    }

    private static Field exhaustionField() {
        try {
            final Field field = FoodData.class.getDeclaredField("exhaustionLevel");
            field.setAccessible(true);
            return field;
        } catch (final NoSuchFieldException failure) {
            throw new AssertionError(failure);
        }
    }

    private static float exhaustion(final FoodData food) {
        try {
            return ((Float) EXHAUSTION.get(food)).floatValue();
        } catch (final IllegalAccessException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void setExhaustion(final FoodData food, final float value) {
        try {
            EXHAUSTION.setFloat(food, value);
        } catch (final IllegalAccessException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void checkCoverage(final List<Row> rows) {
        boolean dryStart = false;
        boolean walkedIn = false;
        boolean swam = false;
        boolean sprintSwam = false;
        boolean underwater = false;
        boolean surfaced = false;
        boolean doveAgain = false;
        boolean usedItemWhileSwimming = false;
        boolean sneakedInWater = false;
        boolean crouchInShallow = false;
        boolean crouchBackOut = false;
        boolean crawled = false;
        int dryStandTicks = 0;
        int drySneakTicks = 0;
        boolean glided = false;
        boolean glideLanded = false;
        boolean respawnSneak = false;
        for (final Row row : rows) {
            final ClientSample client = row.client();
            if (row.stage().equals("start")
                    && client.onGround()
                    && !client.inWater()
                    && !client.swimming()) {
                dryStart = true;
            }
            if (dryStart && client.inWater()) {
                walkedIn = true;
            }
            swam |= client.swimming() && client.inWater();
            sprintSwam |= client.swimming() && client.sprinting() && client.inWater();
            underwater |= client.swimming() && client.eyeInWater();
            if (surfaced && client.swimming() && client.eyeInWater()) {
                doveAgain = true;
            }
            if (underwater && client.swimming() && client.inWater() && !client.eyeInWater()) {
                surfaced = true;
            }
            usedItemWhileSwimming |= client.usingItem() && client.swimming() && client.inWater();
            sneakedInWater |=
                    client.crouching()
                            && client.inWater()
                            && client.pose().equals(Pose.CROUCHING.name());
            if (row.stage().equals("crouch_in") || row.stage().equals("crouch_out")) {
                crouchInShallow |= client.crouching() && client.inWater();
                crouchBackOut |=
                        crouchInShallow
                                && client.crouching()
                                && !client.inWater()
                                && client.onGround();
            }
            crawled |=
                    client.crawling()
                            && !client.inWater()
                            && client.pose().equals(Pose.SWIMMING.name());
            if (row.stage().equals("dry_stand")
                    && client.onGround()
                    && !client.inWater()
                    && !client.swimming()
                    && !client.crouching()
                    && !client.crawling()) {
                dryStandTicks++;
            }
            if (row.stage().equals("dry_sneak")
                    && client.onGround()
                    && !client.inWater()
                    && client.crouching()
                    && !client.crawling()) {
                drySneakTicks++;
            }
            if (client.fallFlying()) {
                glided = true;
            }
            if (glided && !client.fallFlying() && client.onGround()) {
                glideLanded = true;
            }
            if (row.stage().equals("respawn_sneak") && client.crouching()) {
                respawnSneak = true;
            }
        }
        check(dryStart, "The vanilla baseline did not start on dry ground");
        check(walkedIn, "The vanilla baseline did not walk into the water");
        check(swam, "The vanilla baseline never swam");
        check(sprintSwam, "The vanilla baseline never sprint-swam");
        check(underwater, "The vanilla baseline never went underwater while swimming");
        check(surfaced, "The vanilla baseline never surfaced while swimming");
        check(doveAgain, "The vanilla baseline never dived again after surfacing");
        check(usedItemWhileSwimming, "The vanilla baseline never used an item while swimming");
        check(sneakedInWater, "The vanilla baseline never sneaked in water");
        check(crouchInShallow, "The vanilla baseline never crouch-walked into shallow water");
        check(crouchBackOut, "The vanilla baseline never crouch-walked back onto dry land");
        check(crawled, "The vanilla baseline never crawled through the one-block tunnel");
        check(dryStandTicks >= 20, "The vanilla baseline did not stand 20 ticks on dry land");
        check(drySneakTicks >= 20, "The vanilla baseline did not sneak 20 ticks on dry land");
        check(glided, "The vanilla baseline never glided with elytra");
        check(glideLanded, "The vanilla baseline never landed after gliding");
        check(respawnSneak, "The vanilla baseline did not sneak after respawning");
    }
}
