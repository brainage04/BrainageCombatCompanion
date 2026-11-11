package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        CompanionConfig config = new CompanionConfig(directory.resolve("client.properties"));
        CombatPolicy policy = new CombatPolicy();
        config.load();
        for (Cosmetic cosmetic : Cosmetic.values()) {
            assertFalse(policy.enabled(cosmetic, config));
            config.toggle(cosmetic);
            assertTrue(policy.enabled(cosmetic, config));
            assertFalse(policy.noAttackCooldown());
        }
        config.save();
        CompanionConfig loaded = new CompanionConfig(directory.resolve("client.properties"));
        loaded.load();
        for (Cosmetic cosmetic : Cosmetic.values()) assertTrue(loaded.enabled(cosmetic));
    }

    @Test
    void legacySoundDownloadsDefaultOffAndPersistTheOptIn() {
        // A server can make the legacy sounds part of an agreed match; only the player may start
        // the Mojang download, so the default is off and the choice survives a reload.
        CompanionConfig config = new CompanionConfig(directory.resolve("downloads.properties"));
        config.load();
        assertFalse(config.downloadLegacySounds());
        config.setDownloadLegacySounds(true);
        config.save();
        CompanionConfig loaded = new CompanionConfig(directory.resolve("downloads.properties"));
        loaded.load();
        assertTrue(loaded.downloadLegacySounds());
        loaded.reset();
        assertTrue(loaded.downloadLegacySounds());
    }

    @Test
    void anExistingConfigThatNeverNamedTheDownloadStaysOff() throws IOException {
        Path file = directory.resolve("downloads.properties");
        Files.writeString(file, "style=1.8\nSOUNDS=true\n", StandardCharsets.UTF_8);
        CompanionConfig loaded = new CompanionConfig(file);
        loaded.load();
        assertFalse(loaded.downloadLegacySounds());
        assertTrue(loaded.enabled(Cosmetic.SOUNDS));
    }

    @Test
    void modernModeOverridesEveryManualCosmetic() {
        CompanionConfig config = new CompanionConfig(directory.resolve("client.properties"));
        for (Cosmetic cosmetic : Cosmetic.values()) config.toggle(cosmetic);
        CombatPolicy policy = new CombatPolicy();
        policy.receive(new CombatStatePayload(1, "26.3", false, false));
        assertTrue(policy.agreed());
        for (Cosmetic cosmetic : Cosmetic.values()) assertFalse(policy.enabled(cosmetic, config));
    }

    @Test
    void legacyCapabilitiesAreExplicitAndConnectionScoped() {
        CompanionConfig config = new CompanionConfig(directory.resolve("client.properties"));
        CombatPolicy policy = new CombatPolicy();
        policy.receive(new CombatStatePayload(1, "1.8", false, false));
        assertTrue(policy.legacy());
        assertFalse(policy.noAttackCooldown());
        for (Cosmetic cosmetic : Cosmetic.values()) assertTrue(policy.enabled(cosmetic, config));
        policy.receive(new CombatStatePayload(1, "1.7", true, true));
        assertTrue(policy.style17(config));
        assertTrue(policy.noAttackCooldown());
        policy.reset();
        assertFalse(policy.agreed());
        assertFalse(policy.noAttackCooldown());
        assertEquals("unknown", policy.mode());
    }

    @Test
    void unsupportedOrInconsistentPayloadRevokesAuthority() {
        CombatPolicy policy = new CombatPolicy();
        for (CombatStatePayload invalid :
                new CombatStatePayload[] {
                    new CombatStatePayload(2, "1.8", true, true),
                    new CombatStatePayload(1, "1.9", true, true),
                    new CombatStatePayload(1, "26.3", true, false),
                    new CombatStatePayload(1, "26.3", false, true)
                }) {
            policy.receive(new CombatStatePayload(1, "1.7", true, true));
            policy.receive(invalid);
            assertFalse(policy.agreed());
            assertFalse(policy.noAttackCooldown());
        }
    }
}
