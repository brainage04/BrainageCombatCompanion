package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatShapePayload;
import io.github.brainage04.brainage_combat.protocol.LegacyPlayerShape;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
        final var payload = new CombatShapePayload(CombatProtocol.VERSION, ids);
        final var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            CombatShapePayload.CODEC.encode(buffer, payload);
            final var decoded = CombatShapePayload.CODEC.decode(buffer);
            assertEquals(payload.version(), decoded.version());
            assertArrayEquals(ids, decoded.entityIds());
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
