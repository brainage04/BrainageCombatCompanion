package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;

public final class CombatPolicy {
    private static final String LEGACY_MODE = "1.7";

    private CombatStatePayload server;

    public void receive(final CombatStatePayload state) {
        this.server = state.supported() ? state : null;
    }

    public void reset() {
        this.server = null;
    }

    public boolean agreed() {
        return this.server != null;
    }

    public String mode() {
        return this.server == null ? "unknown" : this.server.mode();
    }

    public boolean legacy() {
        return this.server != null && legacyMode(this.server.mode());
    }

    static boolean legacyMode(final String mode) {
        return LEGACY_MODE.equals(mode);
    }

    public boolean noAttackCooldown() {
        return this.legacy() && this.server.noAttackCooldown();
    }

    public boolean enabled(final EnumCosmetic feature, final CompanionConfig config) {
        return this.agreed() ? this.legacy() : config.enabled(feature);
    }
}
