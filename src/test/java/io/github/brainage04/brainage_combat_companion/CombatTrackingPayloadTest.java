package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import org.junit.jupiter.api.Test;

class CombatTrackingPayloadTest {
    @Test
    void absoluteUpdatesPreserveIntegerCoordinatesAndSignedAngles() {
        assertEquals(2, CombatProtocol.VERSION);
        for (int kind : new int[] {CombatTrackingPayload.INITIAL, CombatTrackingPayload.TELEPORT}) {
            roundTrip(
                    new CombatTrackingPayload(
                            CombatProtocol.VERSION,
                            300,
                            kind,
                            -960000000,
                            3199,
                            959999999,
                            (byte) -128,
                            (byte) -90,
                            true));
        }
    }

    @Test
    void relativeUpdatesPreserveHistoricalSignedByteBoundaries() {
        for (int kind :
                new int[] {
                    CombatTrackingPayload.POSITION, CombatTrackingPayload.POSITION_ROTATION
                }) {
            roundTrip(
                    new CombatTrackingPayload(
                            CombatProtocol.VERSION,
                            300,
                            kind,
                            -128,
                            0,
                            127,
                            (byte) -127,
                            (byte) 126,
                            false));
        }
    }

    @Test
    void rotationAndHeadUpdatesHaveNoCoordinateComponents() {
        roundTrip(
                new CombatTrackingPayload(
                        CombatProtocol.VERSION,
                        300,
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
                        CombatTrackingPayload.VELOCITY,
                        -31200,
                        3200,
                        31200,
                        (byte) 0,
                        (byte) 0,
                        false));
    }

    @Test
    void unknownProtocolVersionsAndKindsDoNotGrantTracking() {
        assertFalse(payload(0, CombatTrackingPayload.INITIAL).valid());
        assertFalse(payload(1, CombatTrackingPayload.INITIAL).valid());
        assertFalse(payload(CombatProtocol.VERSION, -1).valid());
        assertFalse(payload(CombatProtocol.VERSION, CombatTrackingPayload.VELOCITY + 1).valid());
        assertTrue(payload(CombatProtocol.VERSION, CombatTrackingPayload.INITIAL).valid());
        assertTrue(payload(CombatProtocol.VERSION, CombatTrackingPayload.VELOCITY).valid());
    }

    private static CombatTrackingPayload payload(final int version, final int kind) {
        return new CombatTrackingPayload(version, 300, kind, 0, 0, 0, (byte) 0, (byte) 0, false);
    }

    private static void roundTrip(final CombatTrackingPayload payload) {
        assertEquals(payload, PayloadTestUtil.roundTrip(CombatTrackingPayload.CODEC, payload));
    }
}
