package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import java.util.ArrayList;
import java.util.List;

/** Test-only counters, never packaged in the release client. */
public final class PacketAudit {
    public static int attacks;
    public static int swings;
    public static int uses;

    /** START_DESTROY_BLOCK actions: one per dig, so a dig restarted every tick counts each time. */
    public static int digStarts;

    /** Whether the local arm swing was already running when the attack packet was written. */
    public static boolean swingingWhenAttackSent;

    public static net.minecraft.resources.Identifier lastSound;
    public static final List<String> attackOrder = new ArrayList<>();
    public static final List<CombatTrackingPayload> tracking = new ArrayList<>();

    private PacketAudit() {}

    public static void reset() {
        attacks = 0;
        swings = 0;
        uses = 0;
        digStarts = 0;
        swingingWhenAttackSent = false;
        attackOrder.clear();
        tracking.clear();
    }
}
