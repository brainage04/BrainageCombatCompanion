package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatSwimPayload;
import java.util.Set;

public final class CombatPolicy {
    private static final Set<String> LEGACY_MODES = Set.of("1.8", "1.7");

    private CombatStatePayload server;
    private boolean modernSwimming;

    public void receive(final CombatStatePayload state) {
        this.server = state.supported() ? state : null;
        this.modernSwimming = false;
    }

    public void receive(final CombatSwimPayload swim) {
        this.modernSwimming =
                swim.version() == CombatProtocol.VERSION && this.legacy() && swim.modernSwimming();
    }

    public void reset() {
        this.server = null;
        this.modernSwimming = false;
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
        return LEGACY_MODES.contains(mode);
    }

    public boolean modernSwimming() {
        return this.legacy() && this.modernSwimming;
    }

    public boolean legacySwimming() {
        return this.legacy() && !this.modernSwimming;
    }

    public boolean noAttackCooldown() {
        return this.legacy() && this.server.noAttackCooldown();
    }

    public boolean enabled(final EnumCosmetic feature, final CompanionConfig config) {
        return this.agreed() ? this.legacy() : config.enabled(feature);
    }

    public boolean style17(final CompanionConfig config) {
        return this.agreed() ? this.server.mode().equals("1.7") : config.style17();
    }

    public boolean legacy17() {
        return this.server != null && this.server.mode().equals("1.7");
    }
}
