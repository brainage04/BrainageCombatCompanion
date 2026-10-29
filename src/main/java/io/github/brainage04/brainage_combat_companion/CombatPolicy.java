package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;

/** One policy boundary: render preferences cannot become gameplay permission. */
public final class CombatPolicy {
    private CombatStatePayload server;

    public void receive(CombatStatePayload state) {
        server = state.supported() ? state : null;
    }

    public void reset() {
        server = null;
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
