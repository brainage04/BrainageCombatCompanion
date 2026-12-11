package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import java.util.ArrayList;
import java.util.List;

public final class PacketAudit {
    public static int attacks;
    public static int swings;
    public static int uses;

    public static int digStarts;

    public static boolean swingingWhenAttackSent;

    public static net.minecraft.resources.Identifier lastSound;
    public static final List<String> ATTACK_ORDER = new ArrayList<>();
    public static final List<CombatTrackingPayload> TRACKING = new ArrayList<>();

    private PacketAudit() {}

    public static void reset() {
        attacks = 0;
        swings = 0;
        uses = 0;
        digStarts = 0;
        swingingWhenAttackSent = false;
        ATTACK_ORDER.clear();
        TRACKING.clear();
    }
}
