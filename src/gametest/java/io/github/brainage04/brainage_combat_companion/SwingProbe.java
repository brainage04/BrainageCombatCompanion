package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat_companion.testmixin.SwingFields;
import io.github.brainage04.brainage_combat_companion.testmixin.SwingStateAccessor;
import net.minecraft.world.entity.LivingEntity;

/**
 * The 26.3 swing state read the way the removed {@code swinging}/{@code attackAnim} fields were:
 * whether a swing is running, and its current progress.
 */
final class SwingProbe {
    private SwingProbe() {}

    static boolean swinging(LivingEntity entity) {
        return ((SwingStateAccessor) entity).companion$swingState().isSwinging();
    }

    static float progress(LivingEntity entity) {
        return ((SwingFields) ((SwingStateAccessor) entity).companion$swingState())
                .companion$current();
    }
}
