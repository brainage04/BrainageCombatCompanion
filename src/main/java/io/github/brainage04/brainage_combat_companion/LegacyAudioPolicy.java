package io.github.brainage04.brainage_combat_companion;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

final class LegacyAudioPolicy {
    private static final int RANDOM_UUID_VERSION = 4;

    private LegacyAudioPolicy() {}

    static boolean canDownload(
            final boolean enabled,
            final boolean demo,
            final boolean offlineDeveloperMode,
            final Optional<String> xuid,
            final UUID profileId) {
        if (!enabled || demo || offlineDeveloperMode) {
            return false;
        }
        if (xuid.isPresent() && !xuid.get().isBlank()) {
            return true;
        }
        // Prism omits --xuid, so a v4 Mojang UUID distinguishes MSA from v3 offline UUIDs.
        return profileId != null && profileId.version() == RANDOM_UUID_VERSION;
    }

    static final class Notice {
        private final AtomicBoolean shown = new AtomicBoolean();

        boolean claim() {
            return this.shown.compareAndSet(false, true);
        }
    }
}
