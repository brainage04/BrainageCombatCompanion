package io.github.brainage04.brainage_combat_companion.testmixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingPushAccessMixin {
    @Invoker("pushEntities")
    void companion$pushEntities();
}
