package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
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
            assertFalse(policy.attackWhileUsing());
        }
        config.save();
        CompanionConfig loaded = new CompanionConfig(directory.resolve("client.properties"));
        loaded.load();
        for (Cosmetic cosmetic : Cosmetic.values()) assertTrue(loaded.enabled(cosmetic));
    }

    @Test
    void modernModeOverridesEveryManualCosmetic() {
        CompanionConfig config = new CompanionConfig(directory.resolve("client.properties"));
        for (Cosmetic cosmetic : Cosmetic.values()) config.toggle(cosmetic);
        CombatPolicy policy = new CombatPolicy();
        policy.receive(new CombatStatePayload(1, "26.2", false, false));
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
        assertFalse(policy.attackWhileUsing());
        for (Cosmetic cosmetic : Cosmetic.values()) assertTrue(policy.enabled(cosmetic, config));
        policy.receive(new CombatStatePayload(1, "1.7", true, true));
        assertTrue(policy.style17(config));
        assertTrue(policy.noAttackCooldown());
        assertTrue(policy.attackWhileUsing());
        policy.reset();
        assertFalse(policy.agreed());
        assertFalse(policy.noAttackCooldown());
        assertFalse(policy.attackWhileUsing());
        assertEquals("unknown", policy.mode());
    }

    @Test
    void unsupportedOrInconsistentPayloadRevokesAuthority() {
        CombatPolicy policy = new CombatPolicy();
        for (CombatStatePayload invalid :
                new CombatStatePayload[] {
                    new CombatStatePayload(2, "1.8", true, true),
                    new CombatStatePayload(1, "1.9", true, true),
                    new CombatStatePayload(1, "26.2", true, false),
                    new CombatStatePayload(1, "26.2", false, true)
                }) {
            policy.receive(new CombatStatePayload(1, "1.7", true, true));
            policy.receive(invalid);
            assertFalse(policy.agreed());
            assertFalse(policy.noAttackCooldown());
            assertFalse(policy.attackWhileUsing());
        }
    }

    @Test
    void cosmeticSwingNeverNeedsAnEntity() {
        VisualSwing swing = new VisualSwing();
        assertEquals(0, swing.progress(1));
        swing.click();
        swing.tick();
        assertTrue(swing.progress(1) > 0);
        for (int i = 0; i < 6; i++) swing.tick();
        assertEquals(0, swing.progress(1));
    }
}
