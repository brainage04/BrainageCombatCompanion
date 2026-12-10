package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class LegacyPickingTest {
    @Test
    void includesTheSegmentEndpointAndBoxEdges() {
        final var box = new AABB(0, 0, 3, 1, 2, 4);
        assertEquals(
                new Vec3(0.5, 1, 3),
                LegacyPicking.clip(box, new Vec3(0.5, 1, 0), new Vec3(0.5, 1, 3)));
        assertEquals(
                new Vec3(0, 0, 3), LegacyPicking.clip(box, new Vec3(0, 0, 0), new Vec3(0, 0, 4)));
    }

    @Test
    void rejectsIntersectionsPastTheSegment() {
        assertNull(
                LegacyPicking.clip(
                        new AABB(0, 0, 3, 1, 2, 4), new Vec3(0.5, 1, 0), new Vec3(0.5, 1, 2.9)));
    }

    @Test
    void retainsTheHistoricalNearParallelEpsilon() {
        final var box = new AABB(0.0001, -1, -1, 0.00015, 1, 1);
        assertNull(LegacyPicking.clip(box, Vec3.ZERO, new Vec3(0.0002, 0, 0)));
        assertEquals(
                new Vec3(0.0001, 0, 0), LegacyPicking.clip(box, Vec3.ZERO, new Vec3(0.0004, 0, 0)));
    }

    @Test
    void roundsDistanceThroughTheHistoricalFloatResult() {
        assertEquals(3.0, LegacyPicking.distance(Vec3.ZERO, new Vec3(0, 0, 3.00000005)));
        assertTrue(LegacyPicking.distance(Vec3.ZERO, new Vec3(0, 0, 3.0000002)) > 3.0);
    }

    @Test
    void requiresStrictlyInteriorOriginCoordinates() {
        final var box = new AABB(0, 0, 0, 1, 1, 1);
        assertTrue(LegacyPicking.inside(box, new Vec3(0.5, 0.5, 0.5)));
        assertFalse(LegacyPicking.inside(box, new Vec3(0, 0.5, 0.5)));
        assertFalse(LegacyPicking.inside(box, new Vec3(1, 0.5, 0.5)));
    }
}
