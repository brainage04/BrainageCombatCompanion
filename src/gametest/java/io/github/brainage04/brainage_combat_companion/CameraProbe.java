package io.github.brainage04.brainage_combat_companion;

public final class CameraProbe {
    private static Snapshot latest = new Snapshot(Double.NaN, Float.NaN, Float.NaN, Float.NaN, 0L);

    private CameraProbe() {}

    public static void capture(
            final double height,
            final float eyeHeight,
            final float eyeHeightOld,
            final float partial,
            final long sequence) {
        latest = new Snapshot(height, eyeHeight, eyeHeightOld, partial, sequence);
    }

    public static Snapshot latest() {
        return latest;
    }

    public record Snapshot(
            double height, float eyeHeight, float eyeHeightOld, float partial, long sequence) {}
}
