package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatSwimPayload;
import io.github.brainage04.brainage_combat.protocol.LegacyPlayerShape;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LegacySwimPolicyTest {
    private static CombatStatePayload state(final String mode) {
        final boolean legacy = CombatPolicy.legacyMode(mode);
        return new CombatStatePayload(CombatProtocol.VERSION, mode, legacy, legacy);
    }

    @Test
    void legacyMatchesHaveNoSwimPoseUnlessTheMatchAllowsIt() {
        final CombatPolicy policy = new CombatPolicy();
        assertFalse(policy.legacySwimming(), "no agreement: native swimming");
        policy.receive(state("26.3"));
        assertFalse(policy.legacySwimming(), "26.3 swims the modern way");
        for (String mode : new String[] {"1.8", "1.7"}) {
            policy.receive(state(mode));
            assertTrue(policy.legacySwimming(), mode + " default: no swim pose");
            assertFalse(policy.modernSwimming());
            policy.receive(new CombatSwimPayload(true));
            assertFalse(policy.legacySwimming(), mode + " with legacy_modern_swimming");
            assertTrue(policy.modernSwimming());
            policy.receive(new CombatSwimPayload(false));
            assertTrue(policy.legacySwimming());
        }
    }

    @Test
    void theSwimChoiceBelongsToTheStateItFollowed() {
        final CombatPolicy policy = new CombatPolicy();
        policy.receive(state("1.8"));
        policy.receive(new CombatSwimPayload(true));
        policy.receive(state("1.8"));
        assertTrue(policy.legacySwimming(), "a new state forgets the previous swim choice");
        policy.receive(new CombatSwimPayload(true));
        policy.receive(state("26.3"));
        policy.receive(state("1.7"));
        assertTrue(policy.legacySwimming(), "26.3 in between forgets it too");
        policy.receive(new CombatSwimPayload(true));
        policy.reset();
        assertFalse(policy.modernSwimming());
        policy.receive(state("1.8"));
        assertTrue(policy.legacySwimming(), "a reconnect starts from the ban");
    }

    @Test
    void aSwimChoiceWithoutALegacyStateOrFromAnotherProtocolChangesNothing() {
        final CombatPolicy policy = new CombatPolicy();
        policy.receive(new CombatSwimPayload(true));
        policy.receive(state("1.8"));
        assertTrue(policy.legacySwimming(), "a swim packet before any state is ignored");
        policy.receive(new CombatSwimPayload(CombatProtocol.VERSION + 1, true));
        assertTrue(policy.legacySwimming(), "another protocol never lifts the ban");
        policy.receive(state("26.3"));
        policy.receive(new CombatSwimPayload(true));
        assertFalse(policy.modernSwimming(), "26.3 has no legacy swim choice");
    }

    @Test
    void waterSinksByTheFixedLegacyStepAfterTheVerticalDrag() {
        final Vec3 sunk = LegacyWater.sink(new Vec3(0.1, -0.04, -0.2));
        assertEquals(0.1, sunk.x);
        assertEquals(-0.06, sunk.y, 1.0E-12);
        assertEquals(-0.2, sunk.z);
    }

    @Test
    void theSwimmingKeyKeepsTheStandingBoxAndEyeHeight() {
        assertEquals(0.6F, LegacyPlayerShape.SWIMMING.width());
        assertEquals(1.8F, LegacyPlayerShape.SWIMMING.height());
        assertEquals(1.62F, LegacyPlayerShape.SWIMMING.eyeHeight());
    }
}
