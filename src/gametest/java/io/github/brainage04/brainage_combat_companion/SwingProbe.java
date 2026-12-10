package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat_companion.testmixin.SwingFieldsAccessMixin;
import io.github.brainage04.brainage_combat_companion.testmixin.SwingStateAccessMixin;
import net.minecraft.world.entity.LivingEntity;

/**
 * The 26.3 swing state read the way the removed {@code swinging}/{@code attackAnim} fields were:
 * whether a swing is running, and its current progress.
 */
public final class SwingProbe {
    private SwingProbe() {}

    public static boolean swinging(final LivingEntity entity) {
        return ((SwingStateAccessMixin) entity).companion$swingState().isSwinging();
    }

    public static float progress(final LivingEntity entity) {
        return ((SwingFieldsAccessMixin) ((SwingStateAccessMixin) entity).companion$swingState())
                .companion$current();
    }
}
