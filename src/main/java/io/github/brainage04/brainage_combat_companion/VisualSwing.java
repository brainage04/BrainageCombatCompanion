package io.github.brainage04.brainage_combat_companion;

/** Render-only clock. It never touches an entity's swing/attack timers or sends a packet. */
public final class VisualSwing {
    private int tick = 6;
    private int previousTick = 6;

    public void click() {
        if (tick >= 3) tick = 0;
    }

    public void tick() {
        previousTick = tick;
        if (tick < 6) tick++;
    }

    public void reset() {
        tick = 6;
        previousTick = 6;
    }

    public float progress(float partialTick) {
        if (tick >= 6) return 0;
        return (previousTick + (tick - previousTick) * partialTick) / 6.0F;
    }
}
