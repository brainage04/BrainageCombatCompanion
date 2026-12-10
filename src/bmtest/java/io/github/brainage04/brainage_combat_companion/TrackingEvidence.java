package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import java.io.PrintWriter;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.entity.SteppedInterpolationHandler;
import net.minecraft.world.phys.Vec3;

/** Exercises the actual remote-player mixin and packet receiver on the client thread. */
final class TrackingEvidence {
    private TrackingEvidence() {}

    static int check(
            final ClientGameTestContext context,
            final PrintWriter trace,
            final int id,
            final boolean legacy) {
        return context.computeOnClient(
                client -> {
                    final RemotePlayer player = (RemotePlayer) client.level.getEntity(id);
                    final Vec3 original = player.position();
                    final int mode = CombatCompanion.POLICY.mode().equals("1.7") ? 2 : 1;
                    if (!legacy) {
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.INITIAL,
                                0,
                                0,
                                0);
                        return observe(
                                trace, mode, "unagreed-rejected", player.position(), original);
                    }
                    final Vec3 velocity = player.getDeltaMovement();
                    final float yaw = player.getYRot(), pitch = player.getXRot();
                    final float head = player.getYHeadRot(), body = player.yBodyRot;
                    final int x = Mth.floor(original.x * 32.0);
                    final int y = Mth.floor(original.y * 32.0);
                    final int z = Mth.floor(original.z * 32.0);
                    int failures = 0;
                    try {
                        receive(
                                CombatProtocol.VERSION + 1,
                                id,
                                mode,
                                CombatTrackingPayload.INITIAL,
                                0,
                                0,
                                0);
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "unknown-version-rejected",
                                        player.position(),
                                        original);
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                0,
                                CombatTrackingPayload.INITIAL,
                                0,
                                0,
                                0);
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "unknown-mode-rejected",
                                        player.position(),
                                        original);
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode == 1 ? 2 : 1,
                                CombatTrackingPayload.INITIAL,
                                0,
                                0,
                                0);
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "inactive-legacy-mode-rejected",
                                        player.position(),
                                        original);
                        player.setPos(original);
                        receive(CombatProtocol.VERSION, id, mode, 99, 0, 0, 0);
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "unknown-kind-rejected",
                                        player.position(),
                                        original);
                        receive(
                                CombatProtocol.VERSION,
                                Integer.MAX_VALUE,
                                mode,
                                CombatTrackingPayload.INITIAL,
                                0,
                                0,
                                0);
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "absent-entity-rejected",
                                        player.position(),
                                        original);
                        final Vec3 local = client.player.position();
                        receive(
                                CombatProtocol.VERSION,
                                client.player.getId(),
                                mode,
                                CombatTrackingPayload.INITIAL,
                                0,
                                0,
                                0);
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "local-player-rejected",
                                        client.player.position(),
                                        local);

                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.INITIAL,
                                x,
                                y,
                                z);
                        final Vec3 base = new Vec3(x / 32.0, y / 32.0, z / 32.0);
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.POSITION,
                                4,
                                0,
                                0);
                        for (int step = 1; step <= 3; step++) {
                            player.aiStep();
                            failures +=
                                    observe(
                                            trace,
                                            mode,
                                            "relative-step-" + step,
                                            player.position(),
                                            base.add(0.125 * step / 3.0, 0, 0));
                        }
                        LegacyRemoteTracking.receive(
                                new CombatTrackingPayload(
                                        CombatProtocol.VERSION,
                                        id,
                                        mode,
                                        CombatTrackingPayload.HEAD,
                                        0,
                                        0,
                                        0,
                                        (byte) 64,
                                        (byte) 0,
                                        false));
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "immediate-head",
                                        new Vec3(player.getYHeadRot(), 0, 0),
                                        new Vec3(90, 0, 0));

                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.INITIAL,
                                x,
                                y,
                                z);
                        player.setPos(base.add(0.01, 0.01, 0.01));
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.TELEPORT,
                                x,
                                y,
                                z);
                        for (int step = 0; step < 3; step++) {
                            player.aiStep();
                        }
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "near-teleport",
                                        player.position(),
                                        mode == 2
                                                ? base.add(0, 0.015625, 0)
                                                : base.add(0.01, 0.01, 0.01));
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.TELEPORT,
                                x + 128,
                                y,
                                z);
                        for (int step = 0; step < 3; step++) {
                            player.aiStep();
                        }
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "far-teleport",
                                        player.position(),
                                        base.add(4, mode == 2 ? 0.015625 : 0, 0));
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.VELOCITY,
                                3200,
                                3200,
                                -4000);
                        player.aiStep();
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "immediate-velocity",
                                        player.getDeltaMovement(),
                                        new Vec3(0.4, 0.4, -0.5));
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.INITIAL,
                                x,
                                y,
                                z);
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.POSITION,
                                96,
                                0,
                                0);
                        // 26.3 ticks the entity's interpolation from Entity.commonTick (the level
                        // tick), so the live client may already be part-way through one. Finish it
                        // and put the entity back at the case origin, so the single step below is
                        // the first of three.
                        player.getInterpolation().cancel();
                        player.setPos(base);
                        client.player.connection.handleEntityPositionSync(
                                new ClientboundEntityPositionSyncPacket(
                                        id, PositionPath.of(base.add(6, 0, 0)), yaw, pitch, true));
                        // 26.3 advances a native interpolation in Entity.commonTick (from the
                        // level's tick), not in aiStep, which only drives the legacy tracker.
                        player.commonTick();
                        final Vec3 observedResume = player.position();
                        failures +=
                                observe(
                                        trace,
                                        mode,
                                        "native-resume-during-interpolation",
                                        observedResume,
                                        vanillaNativeResume(player, base, yaw, pitch));
                        client.player.connection.handleEntityPositionSync(
                                new ClientboundEntityPositionSyncPacket(
                                        id, PositionPath.of(original), yaw, pitch, true));
                        for (int step = 0; step < 3; step++) {
                            player.commonTick();
                        }
                        return failures;
                    } finally {
                        receive(
                                CombatProtocol.VERSION,
                                id,
                                mode,
                                CombatTrackingPayload.INITIAL,
                                x,
                                y,
                                z);
                        player.setPos(original);
                        player.setYRot(yaw);
                        player.setXRot(pitch);
                        player.setYHeadRot(head);
                        player.yBodyRot = body;
                        player.setDeltaMovement(velocity);
                    }
                });
    }

    private static void receive(
            final int version,
            final int id,
            final int mode,
            final int kind,
            final int x,
            final int y,
            final int z) {
        LegacyRemoteTracking.receive(
                new CombatTrackingPayload(
                        version, id, mode, kind, x, y, z, (byte) 0, (byte) 0, false));
    }

    private static int observe(
            final PrintWriter trace,
            final int mode,
            final String name,
            final Vec3 observed,
            final Vec3 expected) {
        final boolean matches = observed.distanceToSqr(expected) < 1.0E-20;
        final var row = new JsonObject();
        row.addProperty("kind", "tracking-application");
        row.addProperty("mode", mode);
        row.addProperty("case", name);
        row.add("observed", vector(observed));
        row.add("expected", vector(expected));
        row.addProperty("matches", matches);
        trace.println(row);
        trace.flush();
        return matches ? 0 : 1;
    }

    /**
     * The position one tick of a fresh vanilla interpolation for the same path produces. This
     * drives only vanilla's SteppedInterpolationHandler on the entity and reads the result: no
     * Companion class, tracker or policy participates in the derivation, so the expected value
     * follows the game rather than a constant. The scratch handler is cancelled and the entity is
     * put back afterwards.
     */
    private static Vec3 vanillaNativeResume(
            final RemotePlayer player, final Vec3 base, final float yaw, final float pitch) {
        player.setPos(base);
        final InterpolationHandler reference = SteppedInterpolationHandler.create(player);
        reference.interpolateTo(PositionPath.of(base.add(6, 0, 0)), yaw, pitch, true);
        reference.interpolate();
        final Vec3 expected = player.position();
        reference.cancel();
        player.setPos(base);
        return expected;
    }

    private static JsonArray vector(final Vec3 value) {
        final var array = new JsonArray();
        array.add(value.x);
        array.add(value.y);
        array.add(value.z);
        return array;
    }
}
