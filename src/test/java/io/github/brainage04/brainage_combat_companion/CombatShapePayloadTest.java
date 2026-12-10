package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatShapePayload;
import io.github.brainage04.brainage_combat.protocol.LegacyPlayerShape;
import org.junit.jupiter.api.Test;

class CombatShapePayloadTest {
    @Test
    void crouchingRetainsTheStandingBoxWithHistoricalEyeHeight() {
        assertEquals(0.6F, LegacyPlayerShape.CROUCHING.width());
        assertEquals(1.8F, LegacyPlayerShape.CROUCHING.height());
        assertEquals(1.54F, LegacyPlayerShape.CROUCHING.eyeHeight());
    }

    @Test
    void rosterWireRoundTripPreservesEveryEntityIdentity() {
        roundTrip(new int[] {1, 300, 65537});
    }

    @Test
    void emptySnapshotExplicitlyRevokesEveryPreviousShape() {
        roundTrip(new int[0]);
    }

    private static void roundTrip(final int[] ids) {
        final CombatShapePayload payload = new CombatShapePayload(CombatProtocol.VERSION, ids);
        final CombatShapePayload decoded =
                PayloadTestUtil.roundTrip(CombatShapePayload.CODEC, payload);
        assertEquals(payload.version(), decoded.version());
        assertArrayEquals(ids, decoded.entityIds());
    }
}
