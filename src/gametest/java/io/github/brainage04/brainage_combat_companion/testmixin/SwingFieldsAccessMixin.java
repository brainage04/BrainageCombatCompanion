package io.github.brainage04.brainage_combat_companion.testmixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.SwingState.class)
public interface SwingFieldsAccessMixin {
    @Accessor("animation")
    void companion$animation(float animation);

    @Accessor("oldAnimation")
    void companion$oldAnimation(float oldAnimation);

    @Accessor("animation")
    float companion$current();
}
