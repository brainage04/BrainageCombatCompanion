package io.github.brainage04.brainage_combat_companion;

public final class CameraProbe {
    private static Snapshot latest =
            new Snapshot(Double.NaN, Double.NaN, Float.NaN, Float.NaN, Float.NaN, -1, 0L);

    private CameraProbe() {}

    public static void capture(
            final double height,
            final double rendered,
            final float eyeHeight,
            final float eyeHeightOld,
            final float partial,
            final int entityId,
            final long sequence) {
        latest =
                new Snapshot(
                        height, rendered, eyeHeight, eyeHeightOld, partial, entityId, sequence);
    }

    public static Snapshot latest() {
        return latest;
    }

    public record Snapshot(
            double height,
            double rendered,
            float eyeHeight,
            float eyeHeightOld,
            float partial,
            int entityId,
            long sequence) {}
}
