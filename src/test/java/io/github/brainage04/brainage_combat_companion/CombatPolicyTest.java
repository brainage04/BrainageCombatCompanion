package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CombatPolicyTest {
    @TempDir Path directory;

    @Test
    void allCosmeticsDefaultOffAndNeverGrantInputPermission() {
        final CompanionConfig config =
                new CompanionConfig(this.directory.resolve("client.properties"));
        final CombatPolicy policy = new CombatPolicy();
        config.load();
        for (EnumCosmetic cosmetic : EnumCosmetic.values()) {
            assertFalse(policy.enabled(cosmetic, config));
            config.toggle(cosmetic);
            assertTrue(policy.enabled(cosmetic, config));
            assertFalse(policy.noAttackCooldown());
        }
        config.save();
        final CompanionConfig loaded =
                new CompanionConfig(this.directory.resolve("client.properties"));
        loaded.load();
        for (EnumCosmetic cosmetic : EnumCosmetic.values()) {
            assertTrue(loaded.enabled(cosmetic));
        }
    }

    @Test
    void legacySoundDownloadsDefaultOffAndPersistTheOptIn() {
        final CompanionConfig config =
                new CompanionConfig(this.directory.resolve("downloads.properties"));
        config.load();
        assertFalse(config.downloadLegacySounds());
        config.setDownloadLegacySounds(true);
        config.save();
        final CompanionConfig loaded =
                new CompanionConfig(this.directory.resolve("downloads.properties"));
        loaded.load();
        assertTrue(loaded.downloadLegacySounds());
        loaded.reset();
        assertTrue(loaded.downloadLegacySounds());
    }

    @Test
    void anExistingConfigThatNeverNamedTheDownloadStaysOff() throws IOException {
        final Path file = this.directory.resolve("downloads.properties");
        Files.writeString(file, "SOUNDS=true\n", StandardCharsets.UTF_8);
        final CompanionConfig loaded = new CompanionConfig(file);
        loaded.load();
        assertFalse(loaded.downloadLegacySounds());
        assertTrue(loaded.enabled(EnumCosmetic.SOUNDS));
    }

    @Test
    void modernModeOverridesEveryManualCosmetic() {
        final CompanionConfig config =
                new CompanionConfig(this.directory.resolve("client.properties"));
        for (EnumCosmetic cosmetic : EnumCosmetic.values()) {
            config.toggle(cosmetic);
        }
        final CombatPolicy policy = new CombatPolicy();
        policy.receive(new CombatStatePayload(CombatProtocol.VERSION, "26.3", false, false));
        assertTrue(policy.agreed());
        for (EnumCosmetic cosmetic : EnumCosmetic.values()) {
            assertFalse(policy.enabled(cosmetic, config));
        }
    }

    @Test
    void legacyCapabilitiesAreExplicitAndConnectionScoped() {
        final CompanionConfig config =
                new CompanionConfig(this.directory.resolve("client.properties"));
        final CombatPolicy policy = new CombatPolicy();
        policy.receive(new CombatStatePayload(CombatProtocol.VERSION, "1.7", false, false));
        assertTrue(policy.legacy());
        assertFalse(policy.noAttackCooldown());
        for (EnumCosmetic cosmetic : EnumCosmetic.values()) {
            assertTrue(policy.enabled(cosmetic, config));
        }
        policy.receive(new CombatStatePayload(CombatProtocol.VERSION, "1.7", true, true));
        assertTrue(policy.legacy());
        assertTrue(policy.noAttackCooldown());
        policy.reset();
        assertFalse(policy.agreed());
        assertFalse(policy.noAttackCooldown());
        assertEquals("unknown", policy.mode());
    }

    @Test
    void unsupportedOrInconsistentPayloadRevokesAuthority() {
        final CombatPolicy policy = new CombatPolicy();
        for (CombatStatePayload invalid :
                new CombatStatePayload[] {
                    null,
                    new CombatStatePayload(CombatProtocol.VERSION, null, true, true),
                    new CombatStatePayload(1, "1.7", true, true),
                    new CombatStatePayload(CombatProtocol.VERSION + 1, "1.7", true, true),
                    new CombatStatePayload(CombatProtocol.VERSION, "1.8", true, true),
                    new CombatStatePayload(CombatProtocol.VERSION, "1.9", true, true),
                    new CombatStatePayload(CombatProtocol.VERSION, "26.3", true, false),
                    new CombatStatePayload(CombatProtocol.VERSION, "26.3", false, true)
                }) {
            policy.receive(new CombatStatePayload(CombatProtocol.VERSION, "1.7", true, true));
            policy.receive(invalid);
            assertFalse(policy.agreed());
            assertFalse(policy.noAttackCooldown());
        }
    }
}
