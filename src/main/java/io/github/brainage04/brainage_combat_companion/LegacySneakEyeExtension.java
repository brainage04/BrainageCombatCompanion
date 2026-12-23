package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

public interface LegacySneakEyeExtension {
    double brainage_combat_companion$eyeHeight(float partialTick);

    static boolean brainage_combat_companion$enabled(Entity entity) {
        return entity instanceof LocalPlayer player
                && LegacySneakShape.enabled(player)
                && CombatCompanion.POLICY.legacy()
                && !player.isPassenger()
                && !player.isSleeping()
                && !LegacyMovement.vanillaSwim(player);
    }
}
