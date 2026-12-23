package io.github.brainage04.brainage_combat_companion;

import static io.github.brainage04.brainage_combat_companion.GameTestUtil.check;

import com.google.gson.JsonObject;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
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
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings({"UnstableApiUsage", "unchecked"})
public final class SwimParityClientGameTest implements FabricClientGameTest {
    private static final double START_X = 103.5;
    private static final double START_Y = 62.0;
    private static final double START_Z = 100.5;
    private static final int BASE_X = 100;
    private static final int BASE_Y = 64;
    private static final int BASE_Z = 100;
    private static final int POOL_FIRST = 2;
    private static final int POOL_LAST = 24;
    private static final int TUNNEL_FIRST = POOL_LAST;
    private static final int TUNNEL_LAST = 44;
    private static final int COURSE_MIN_X = -4;
    private static final int COURSE_MAX_X = 48;
    private static final int COURSE_HALF_Z = 11;
    private static final float STRAIGHT_YAW = -90.0F;
    private static final float TURNED_YAW = -60.0F;
    private static final double CAMERA_TOLERANCE = 1.0E-3;
    private static final double MOTION_TOLERANCE = 1.0E-5;
    private static final double EYE_TOLERANCE = 1.0E-4;
    private static final Field EXHAUSTION = exhaustionField();

    private enum Scenario {
        VANILLA("vanilla 26.3", 0, true, false, false),
        MODERN_OFF("26.3, sneak off", 0, false, false, false),
        MODERN_ON("26.3, sneak on", 0, true, true, true),
        LEGACY("1.7, sneak on", 1, false, false, true);

        private final String label;
        private final int mode;
        private final boolean resetPolicy;
        private final boolean sneakCosmetic;
        private final boolean sneakEnabled;

        Scenario(
                final String label,
                final int mode,
                final boolean resetPolicy,
                final boolean sneakCosmetic,
                final boolean sneakEnabled) {
            this.label = label;
            this.mode = mode;
            this.resetPolicy = resetPolicy;
            this.sneakCosmetic = sneakCosmetic;
            this.sneakEnabled = sneakEnabled;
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

        private boolean sneakCosmetic() {
            return this.sneakCosmetic;
        }

        private boolean sneakEnabled() {
            return this.sneakEnabled;
        }
    }

    private record ClientSample(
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
            boolean usingItem,
            boolean crouching,
            boolean inWater,
            boolean eyeInWater,
            boolean onGround,
            double cameraHeight,
            float cameraEyeHeight,
            float cameraEyeHeightOld,
            float cameraPartial,
            long cameraSequence) {}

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
        prepareScenario(context, server, fixture, scenario);
        final List<Row> rows = new ArrayList<>();
        int tick = 0;
        releaseAll(context);
        context.getInput().lookAt(STRAIGHT_YAW, 0.0F);
        tick = record(context, server, trace, scenario, rows, tick, "start", 1);
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keySprint);
        tick = record(context, server, trace, scenario, rows, tick, "enter", 25);
        tick = record(context, server, trace, scenario, rows, tick, "level", 15);
        context.getInput().holdKey(options -> options.keyJump);
        tick = record(context, server, trace, scenario, rows, tick, "up", 14);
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
        tick = record(context, server, trace, scenario, rows, tick, "surface", 25);
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().holdKey(options -> options.keyShift);
        tick = record(context, server, trace, scenario, rows, tick, "dive", 15);
        context.getInput().releaseKey(options -> options.keyShift);
        context.getInput().holdKey(options -> options.keyJump);
        tick = record(context, server, trace, scenario, rows, tick, "exit", 45);
        context.getInput().releaseKey(options -> options.keyJump);
        record(context, server, trace, scenario, rows, tick, "tunnel", 30);
        releaseAll(context);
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
            rows.add(row);
            writeRow(trace, scenario, row);
            validateCamera(scenario, row);
            tick++;
        }
        return tick;
    }

    private static void prepareScenario(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final BmClientGameTest fixture,
            final Scenario scenario) {
        server.runOnServer(mc -> fixture.reopenForMode(mc, scenario.mode()));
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
                        if (scenario.sneakCosmetic()) {
                            CombatCompanion.CONFIG.toggle(EnumCosmetic.SNEAK);
                        }
                    });
            context.waitTicks(2);
            context.runOnClient(
                    client -> {
                        check(
                                !CombatCompanion.POLICY.agreed(),
                                scenario.label() + ": combat agreement was reset");
                        check(
                                CombatCompanion.enabled(EnumCosmetic.SNEAK)
                                        == scenario.sneakEnabled(),
                                scenario.label() + ": sneak cosmetic state");
                    });
        } else {
            context.runOnClient(
                    client -> {
                        CombatCompanion.CONFIG.reset();
                        if (scenario.sneakCosmetic()) {
                            CombatCompanion.CONFIG.toggle(EnumCosmetic.SNEAK);
                        }
                        check(
                                CombatCompanion.enabled(EnumCosmetic.SNEAK)
                                        == scenario.sneakEnabled(),
                                scenario.label() + ": sneak cosmetic state");
                    });
        }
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
        context.runOnClient(client -> resetClientPlayer(client));
        context.waitTicks(25);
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
                final boolean pool = x >= POOL_FIRST && x <= POOL_LAST && Math.abs(z) <= 10;
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y - 3, BASE_Z + z), stone, 3);
                level.setBlock(
                        new BlockPos(BASE_X + x, BASE_Y - 2, BASE_Z + z), pool ? water : stone, 3);
                level.setBlock(
                        new BlockPos(BASE_X + x, BASE_Y - 1, BASE_Z + z), pool ? water : stone, 3);
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y, BASE_Z + z), air, 3);
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y + 1, BASE_Z + z), air, 3);
            }
        }
        for (int x = TUNNEL_FIRST; x <= TUNNEL_LAST; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(new BlockPos(BASE_X + x, BASE_Y + 1, BASE_Z + z), stone, 3);
            }
            for (int y = BASE_Y; y <= BASE_Y + 1; y++) {
                level.setBlock(new BlockPos(BASE_X + x, y, BASE_Z - 3), stone, 3);
                level.setBlock(new BlockPos(BASE_X + x, y, BASE_Z + 3), stone, 3);
            }
        }
    }

    private static void resetPlayer(final MinecraftServer server) {
        final ServerPlayer player = local(server);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKED_BEEF, 64));
        player.getInventory().setSelectedSlot(0);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(8);
        player.getFoodData().setSaturation(5.0F);
        setExhaustion(player.getFoodData(), 0.0F);
        player.removeAllEffects();
        player.setGameMode(GameType.SURVIVAL);
        player.setDeltaMovement(Vec3.ZERO);
        player.setSwimming(false);
        player.setSprinting(false);
        player.setPose(Pose.STANDING);
        player.resetFallDistance();
        player.connection.teleport(START_X, START_Y, START_Z, STRAIGHT_YAW, 0.0F);
    }

    private static void resetClientPlayer(final Minecraft client) {
        final LocalPlayer player = client.player;
        player.setDeltaMovement(Vec3.ZERO);
        player.setSwimming(false);
        player.setSprinting(false);
        player.setPose(Pose.STANDING);
        player.resetFallDistance();
        player.setYRot(STRAIGHT_YAW);
        player.setXRot(0.0F);
        player.yRotO = STRAIGHT_YAW;
        player.xRotO = 0.0F;
        player.xo = player.getX();
        player.yo = player.getY();
        player.zo = player.getZ();
        player.getInventory().setSelectedSlot(0);
    }

    private static void releaseAll(final ClientGameTestContext context) {
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().releaseKey(options -> options.keyUse);
        context.getInput().releaseKey(options -> options.keyShift);
    }

    private static ClientSample clientSample(final net.minecraft.client.Minecraft client) {
        final LocalPlayer player = client.player;
        final Vec3 movement = player.getDeltaMovement();
        final CameraProbe.Snapshot camera = CameraProbe.latest();
        return new ClientSample(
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
                player.isUsingItem(),
                player.isCrouching(),
                player.isInWater(),
                player.isEyeInFluid(FluidTags.WATER),
                player.onGround(),
                camera.height(),
                camera.eyeHeight(),
                camera.eyeHeightOld(),
                camera.partial(),
                camera.sequence());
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

    private static void writeRow(final PrintWriter trace, final Scenario scenario, final Row row) {
        final JsonObject root = new JsonObject();
        root.addProperty("scenario", scenario.label());
        root.addProperty("tick", row.tick());
        root.addProperty("stage", row.stage());
        final JsonObject client = new JsonObject();
        final ClientSample sample = row.client();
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
        client.addProperty("using_item", sample.usingItem());
        client.addProperty("crouching", sample.crouching());
        client.addProperty("in_water", sample.inWater());
        client.addProperty("eye_in_water", sample.eyeInWater());
        client.addProperty("on_ground", sample.onGround());
        client.addProperty("camera_height", sample.cameraHeight());
        client.addProperty("camera_eye_height", sample.cameraEyeHeight());
        client.addProperty("camera_eye_height_old", sample.cameraEyeHeightOld());
        client.addProperty("camera_partial", sample.cameraPartial());
        client.addProperty("camera_sequence", sample.cameraSequence());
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
        server.addProperty("crouching", remote.crouching());
        server.addProperty("in_water", remote.inWater());
        server.addProperty("eye_in_water", remote.eyeInWater());
        server.addProperty("exhaustion", remote.exhaustion());
        server.addProperty("food_level", remote.foodLevel());
        server.addProperty("saturation", remote.saturation());
        root.add("server", server);
        trace.println(root);
    }

    private static void validateCamera(final Scenario scenario, final Row row) {
        final ClientSample client = row.client();
        final double expected =
                client.cameraEyeHeightOld()
                        + (client.cameraEyeHeight() - client.cameraEyeHeightOld())
                                * client.cameraPartial();
        final double difference = Math.abs(client.cameraHeight() - expected);
        if (difference > CAMERA_TOLERANCE) {
            throw new AssertionError(
                    scenario.label()
                            + " tick "
                            + row.tick()
                            + " ("
                            + row.stage()
                            + "): camera height "
                            + client.cameraHeight()
                            + " does not follow the vanilla eye interpolation "
                            + expected
                            + " (difference "
                            + difference
                            + ")");
        }
    }

    private static void compareScenarios(final Map<String, List<Row>> traces) {
        final List<Row> baseline = traces.get(Scenario.VANILLA.label());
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
            for (int i = 0; i < baseline.size(); i++) {
                final Row expected = baseline.get(i);
                final Row actual = other.get(i);
                final String difference = compareRow(expected, actual);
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
            final ServerSample expectedEnd = baseline.getLast().server();
            final ServerSample actualEnd = other.getLast().server();
            final String endDifference = compareServerEnd(expectedEnd, actualEnd);
            if (endDifference != null) {
                throw new AssertionError(scenario.label() + " final server state: " + endDifference);
            }
        }
    }

    private static String compareRow(final Row expected, final Row actual) {
        final ClientSample left = expected.client();
        final ClientSample right = actual.client();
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
        final boolean swimState =
                left.swimming()
                        || left.inWater()
                        || left.crawling()
                        || right.swimming()
                        || right.inWater()
                        || right.crawling();
        if (swimState && difference == null) {
            difference =
                    compareNumber(
                            "camera eye height",
                            left.cameraEyeHeight(),
                            right.cameraEyeHeight(),
                            EYE_TOLERANCE);
        }
        if (swimState && difference == null) {
            difference =
                    compareNumber(
                            "camera eye height old",
                            left.cameraEyeHeightOld(),
                            right.cameraEyeHeightOld(),
                            EYE_TOLERANCE);
        }
        return difference;
    }

    private static String compareServerEnd(
            final ServerSample expected, final ServerSample actual) {
        String difference = compareText("pose", expected.pose(), actual.pose());
        if (difference == null) {
            difference =
                    compareNumber(
                            "eye height", expected.eyeHeight(), actual.eyeHeight(), EYE_TOLERANCE);
        }
        if (difference == null) {
            difference =
                    compareNumber("eye y", expected.eyeY(), actual.eyeY(), EYE_TOLERANCE);
        }
        if (difference == null) {
            difference =
                    compareNumber(
                            "box height", expected.bbHeight(), actual.bbHeight(), EYE_TOLERANCE);
        }
        if (difference == null) {
            difference =
                    compareNumber(
                            "exhaustion", expected.exhaustion(), actual.exhaustion(), EYE_TOLERANCE);
        }
        if (difference == null && expected.foodLevel() != actual.foodLevel()) {
            difference =
                    "food level expected " + expected.foodLevel() + " actual " + actual.foodLevel();
        }
        if (difference == null) {
            difference =
                    compareNumber(
                            "saturation", expected.saturation(), actual.saturation(), EYE_TOLERANCE);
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
                + " partial="
                + client.cameraPartial()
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
        boolean swam = false;
        boolean sprintSwam = false;
        boolean underwater = false;
        boolean surfaced = false;
        boolean doveAgain = false;
        boolean usedItemWhileSwimming = false;
        boolean sneakedInWater = false;
        boolean crawled = false;
        for (final Row row : rows) {
            final ClientSample client = row.client();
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
            crawled |=
                    client.crawling()
                            && !client.inWater()
                            && client.pose().equals(Pose.SWIMMING.name());
        }
        check(swam, "The vanilla baseline never swam");
        check(sprintSwam, "The vanilla baseline never sprint-swam");
        check(underwater, "The vanilla baseline never went underwater while swimming");
        check(surfaced, "The vanilla baseline never surfaced while swimming");
        check(doveAgain, "The vanilla baseline never dived again after surfacing");
        check(usedItemWhileSwimming, "The vanilla baseline never used an item while swimming");
        check(sneakedInWater, "The vanilla baseline never sneaked in water");
        check(crawled, "The vanilla baseline never crawled through the one-block tunnel");
    }
}
