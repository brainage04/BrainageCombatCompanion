package io.github.brainage04.brainage_combat_companion.testmixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Test-only access to the swing state, which has no public setter for a fixed progress. */
@Mixin(LivingEntity.class)
public interface SwingStateAccessMixin {
    @Accessor("swingState")
    LivingEntity.SwingState companion$swingState();
}
