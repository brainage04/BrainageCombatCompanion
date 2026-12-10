package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatVelocityPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CombatVelocityPayloadTest {
    @Test
    void historicalMotionIsNotRequantizedByNativeLpVector() {
        final var payload = CombatVelocityPayload.fromMovement(7, new Vec3(0.0, 0.4, 0.5));
        assertEquals(CombatProtocol.VERSION, payload.version());
        assertEquals(7, payload.entityId());
        assertEquals(new Vec3(0.0, 0.4, 0.5), payload.movement());
    }

    @Test
    void signedShortUsesTruncationTowardZero() {
        final var payload =
                CombatVelocityPayload.fromMovement(1, new Vec3(-0.0001249, 0.000125, -0.000125));
        assertEquals((short) 0, payload.x());
        assertEquals((short) 1, payload.y());
        assertEquals((short) -1, payload.z());
        assertEquals(new Vec3(0.0, 0.000125, -0.000125), payload.movement());
    }

    @Test
    void historicalClampPrecedesShortConversion() {
        final var payload = CombatVelocityPayload.fromMovement(1, new Vec3(-4.0, 4.0, 3.900125));
        assertEquals((short) -31200, payload.x());
        assertEquals((short) 31200, payload.y());
        assertEquals((short) 31200, payload.z());
        assertEquals(new Vec3(-3.9, 3.9, 3.9), payload.movement());
    }

    @Test
    void wireRoundTripPreservesSignedComponentsAndEntityIdentity() {
        final var payload =
                CombatVelocityPayload.fromMovement(
                        300, new Vec3(0.123456789, -0.987654321, 0.999999999));
        final var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            CombatVelocityPayload.CODEC.encode(buffer, payload);
            assertEquals(payload, CombatVelocityPayload.CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
            assertEquals(new Vec3(0.123375, -0.987625, 0.999875), payload.movement());
        } finally {
            buffer.release();
        }
    }
}
