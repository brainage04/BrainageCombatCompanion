package io.github.brainage04.brainage_combat_companion;

public final class PacketAudit {
    public static int attacks;
    public static int swings;
    public static int uses;
    public static net.minecraft.resources.Identifier lastSound;

    private PacketAudit() {}

    public static void reset() {
        attacks = 0;
        swings = 0;
        uses = 0;
    }
}
