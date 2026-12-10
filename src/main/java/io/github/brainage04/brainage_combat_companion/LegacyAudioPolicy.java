package io.github.brainage04.brainage_combat_companion;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Pure decisions for the optional historical audio download, kept free of Minecraft types. */
final class LegacyAudioPolicy {
    private static final int RANDOM_UUID_VERSION = 4;

    private LegacyAudioPolicy() {}

    /**
     * Whether this session may download the historical audio. Only a real, non-demo Microsoft
     * account qualifies; the decision uses no tokens or credentials.
     *
     * <p>Launchers that pass {@code --xuid} (the vanilla launcher) are recognised by it. Prism
     * never passes an XUID, so a real Prism account is recognised by its Mojang profile id, which
     * is a random (version 4) UUID. Offline accounts use the name-based version 3 "OfflinePlayer:"
     * UUID and are refused, as are demo and offline-developer sessions.
     */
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
        return profileId != null && profileId.version() == RANDOM_UUID_VERSION;
    }

    /** Lets a message be claimed once per game launch. */
    static final class Notice {
        private final AtomicBoolean shown = new AtomicBoolean();

        /** Returns true for the first caller only. */
        boolean claim() {
            return this.shown.compareAndSet(false, true);
        }
    }
}
