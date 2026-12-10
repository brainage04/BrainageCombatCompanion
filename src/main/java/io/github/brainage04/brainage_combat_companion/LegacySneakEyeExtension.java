package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

/** The 1.7 local position offset, separate from synchronized physical dimensions. */
public interface LegacySneakEyeExtension {
    double brainage_combat_companion$eyeHeight(float partialTick);

    static boolean brainage_combat_companion$enabled(final Entity entity) {
        return entity instanceof LocalPlayer player
                && LegacySneakShape.enabled(player)
                && CombatCompanion.POLICY.mode().equals("1.7")
                && !player.isPassenger()
                && !player.isSleeping();
    }
}
