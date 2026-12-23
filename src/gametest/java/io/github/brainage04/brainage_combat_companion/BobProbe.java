package io.github.brainage04.brainage_combat_companion;

public final class BobProbe {
    private static Snapshot latest =
            new Snapshot(
                    -1, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN,
                    Float.NaN, Float.NaN, 0L);

    private BobProbe() {}

    public static void capture(
            final int entityId,
            final float m00,
            final float m01,
            final float m02,
            final float m10,
            final float m11,
            final float m12,
            final float m20,
            final float m21,
            final float m22,
            final long sequence) {
        latest = new Snapshot(entityId, m00, m01, m02, m10, m11, m12, m20, m21, m22, sequence);
    }

    public static Snapshot latest() {
        return latest;
    }

    public record Snapshot(
            int entityId,
            float m00,
            float m01,
            float m02,
            float m10,
            float m11,
            float m12,
            float m20,
            float m21,
            float m22,
            long sequence) {}
}
