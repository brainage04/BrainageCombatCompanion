package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

class CombatTrackingPayloadTest {
    @Test
    void absoluteUpdatesPreserveIntegerCoordinatesAndSignedAngles() {
        for (int mode : new int[] {1, 2}) {
            for (int kind :
                    new int[] {CombatTrackingPayload.INITIAL, CombatTrackingPayload.TELEPORT}) {
                roundTrip(
                        new CombatTrackingPayload(
                                CombatProtocol.VERSION,
                                300,
                                mode,
                                kind,
                                -960000000,
                                3199,
                                959999999,
                                (byte) -128,
                                (byte) -90,
                                true));
            }
        }
    }

    @Test
    void relativeUpdatesPreserveHistoricalSignedByteBoundaries() {
        for (int mode : new int[] {1, 2}) {
            for (int kind :
                    new int[] {
                        CombatTrackingPayload.POSITION, CombatTrackingPayload.POSITION_ROTATION
                    }) {
                roundTrip(
                        new CombatTrackingPayload(
                                CombatProtocol.VERSION,
                                300,
                                mode,
                                kind,
                                -128,
                                0,
                                127,
                                (byte) -127,
                                (byte) 126,
                                false));
            }
        }
    }

    @Test
    void rotationAndHeadUpdatesHaveNoCoordinateComponents() {
        roundTrip(
                new CombatTrackingPayload(
                        CombatProtocol.VERSION,
                        300,
                        1,
                        CombatTrackingPayload.ROTATION,
                        0,
                        0,
                        0,
                        (byte) -128,
                        (byte) 127,
                        true));
        roundTrip(
                new CombatTrackingPayload(
                        CombatProtocol.VERSION,
                        300,
                        2,
                        CombatTrackingPayload.HEAD,
                        0,
                        0,
                        0,
                        (byte) 127,
                        (byte) 0,
                        false));
    }

    @Test
    void velocityRetainsHistoricalSignedShortsWithoutNativeLpQuantization() {
        roundTrip(
                new CombatTrackingPayload(
                        CombatProtocol.VERSION,
                        300,
                        2,
                        CombatTrackingPayload.VELOCITY,
                        -31200,
                        3200,
                        31200,
                        (byte) 0,
                        (byte) 0,
                        false));
    }

    @Test
    void unknownProtocolModesAndKindsDoNotGrantTracking() {
        assertFalse(payload(0, 1, CombatTrackingPayload.INITIAL).valid());
        assertFalse(payload(CombatProtocol.VERSION, 0, CombatTrackingPayload.INITIAL).valid());
        assertFalse(payload(CombatProtocol.VERSION, 3, CombatTrackingPayload.INITIAL).valid());
        assertFalse(payload(CombatProtocol.VERSION, 1, -1).valid());
        assertFalse(payload(CombatProtocol.VERSION, 2, CombatTrackingPayload.VELOCITY + 1).valid());
        assertTrue(payload(CombatProtocol.VERSION, 1, CombatTrackingPayload.INITIAL).valid());
        assertTrue(payload(CombatProtocol.VERSION, 2, CombatTrackingPayload.VELOCITY).valid());
    }

    private static CombatTrackingPayload payload(
            final int version, final int mode, final int kind) {
        return new CombatTrackingPayload(
                version, 300, mode, kind, 0, 0, 0, (byte) 0, (byte) 0, false);
    }

    private static void roundTrip(final CombatTrackingPayload payload) {
        final var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            CombatTrackingPayload.CODEC.encode(buffer, payload);
            assertEquals(payload, CombatTrackingPayload.CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
