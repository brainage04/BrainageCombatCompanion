package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatSwimPayload;
import java.util.Set;

/** One policy boundary: render preferences cannot become gameplay permission. */
public final class CombatPolicy {
    /** The mode names that mean legacy rules; modern combat carries its own id, 26.3. */
    private static final Set<String> LEGACY_MODES = Set.of("1.8", "1.7");

    private CombatStatePayload server;
    private boolean modernSwimming;

    public void receive(final CombatStatePayload state) {
        this.server = state.supported() ? state : null;
        // The swim choice belongs to the state it followed; the server re-sends it after each one.
        this.modernSwimming = false;
    }

    /** The match's {@code legacy_modern_swimming} choice; only meaningful under a legacy state. */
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

    /** Whether {@code mode} names a legacy ruleset; a modern or unknown name is not legacy. */
    static boolean legacyMode(final String mode) {
        return LEGACY_MODES.contains(mode);
    }

    /** Whether this legacy match swims the modern way ({@code legacy_modern_swimming}). */
    public boolean modernSwimming() {
        return this.legacy() && this.modernSwimming;
    }

    /**
     * 1.7 and 1.8 have no swim pose: no swimming flag, the standing box and eye height in water,
     * 1.7/1.8 water movement. Off in 26.3 matches, outside agreed matches and when the match allows
     * modern swimming.
     */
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

    /**
     * An agreed 1.7 match: the client follows the 1.7 input rule (a use may start during block
     * damage, and the damage keeps accumulating during the use). The 1.8 client does neither, so
     * this never reads the local style preference of an unagreed connection.
     */
    public boolean legacy17() {
        return this.server != null && this.server.mode().equals("1.7");
    }
}
