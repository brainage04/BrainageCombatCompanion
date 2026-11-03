package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatSwimPayload;

/** One policy boundary: render preferences cannot become gameplay permission. */
public final class CombatPolicy {
    private CombatStatePayload server;
    private boolean modernSwimming;

    public void receive(CombatStatePayload state) {
        server = state.supported() ? state : null;
        // The swim choice belongs to the state it followed; the server re-sends it after each one.
        modernSwimming = false;
    }

    /** The match's {@code legacy_modern_swimming} choice; only meaningful under a legacy state. */
    public void receive(CombatSwimPayload swim) {
        modernSwimming =
                swim.version() == CombatProtocol.VERSION && legacy() && swim.modernSwimming();
    }

    public void reset() {
        server = null;
        modernSwimming = false;
    }

    public boolean agreed() {
        return server != null;
    }

    public String mode() {
        return server == null ? "unknown" : server.mode();
    }

    public boolean legacy() {
        return server != null && !server.mode().equals("26.2");
    }

    /** Whether this legacy match swims the 26.2 way ({@code legacy_modern_swimming}). */
    public boolean modernSwimming() {
        return legacy() && modernSwimming;
    }

    /**
     * 1.7 and 1.8 have no swim pose: no swimming flag, the standing box and eye height in water,
     * 1.7/1.8 water movement. Off in 26.2 matches, outside agreed matches and when the match allows
     * modern swimming.
     */
    public boolean legacySwimming() {
        return legacy() && !modernSwimming;
    }

    public boolean noAttackCooldown() {
        return legacy() && server.noAttackCooldown();
    }

    public boolean enabled(Cosmetic feature, CompanionConfig config) {
        return agreed() ? legacy() : config.enabled(feature);
    }

    public boolean style17(CompanionConfig config) {
        return agreed() ? server.mode().equals("1.7") : config.style17();
    }

    /**
     * An agreed 1.7 match: the client follows the 1.7 input rule (a use may start during block
     * damage, and the damage keeps accumulating during the use). The 1.8 client does neither, so
     * this never reads the local style preference of an unagreed connection.
     */
    public boolean legacy17() {
        return server != null && server.mode().equals("1.7");
    }
}
