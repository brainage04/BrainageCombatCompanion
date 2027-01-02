package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;

public final class CombatPolicy {
    private static final String LEGACY_MODE = "1.7";

    // Each decision must use the same immutable agreement even if a disconnect resets it.
    private volatile CombatStatePayload server;

    public void receive(final CombatStatePayload state) {
        this.server = state != null && state.mode() != null && state.supported() ? state : null;
    }

    public void reset() {
        this.server = null;
    }

    public boolean agreed() {
        return this.server != null;
    }

    public String mode() {
        final CombatStatePayload state = this.server;
        return state == null ? "unknown" : state.mode();
    }

    public boolean legacy() {
        return legacyMode(this.mode());
    }

    static boolean legacyMode(final String mode) {
        return LEGACY_MODE.equals(mode);
    }

    public boolean noAttackCooldown() {
        final CombatStatePayload state = this.server;
        return state != null && legacyMode(state.mode()) && state.noAttackCooldown();
    }

    public boolean enabled(final EnumCosmetic feature, final CompanionConfig config) {
        final CombatStatePayload state = this.server;
        return state == null ? config.enabled(feature) : legacyMode(state.mode());
    }
}
