package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class LegacyAudioPolicyTest {
    private static final UUID MSA_PROFILE = UUID.fromString("5f1a2b3c-4d5e-4f60-8a7b-9c0d1e2f3a4b");
    private static final UUID OFFLINE_PROFILE =
            UUID.nameUUIDFromBytes("OfflinePlayer:Steve".getBytes(StandardCharsets.UTF_8));

    @Test
    void noticeIsClaimedOncePerLaunch() {
        final LegacyAudioPolicy.Notice notice = new LegacyAudioPolicy.Notice();
        assertTrue(notice.claim());
        assertFalse(notice.claim());
        assertFalse(notice.claim());
    }

    @Test
    void prismMsaAccountWithoutXuidMayDownload() {
        assertTrue(
                LegacyAudioPolicy.canDownload(true, false, false, Optional.empty(), MSA_PROFILE));
    }

    @Test
    void launcherSuppliedXuidMayDownload() {
        assertTrue(
                LegacyAudioPolicy.canDownload(
                        true, false, false, Optional.of("2535400000000000"), OFFLINE_PROFILE));
    }

    @Test
    void offlineDemoAndDisabledAreRefused() {
        assertFalse(
                LegacyAudioPolicy.canDownload(
                        true, false, false, Optional.empty(), OFFLINE_PROFILE));
        assertFalse(
                LegacyAudioPolicy.canDownload(true, true, false, Optional.of("1"), MSA_PROFILE));
        assertFalse(
                LegacyAudioPolicy.canDownload(true, false, true, Optional.of("1"), MSA_PROFILE));
        assertFalse(
                LegacyAudioPolicy.canDownload(false, false, false, Optional.of("1"), MSA_PROFILE));
        assertFalse(LegacyAudioPolicy.canDownload(true, false, false, Optional.empty(), null));
    }
}
