package io.github.brainage04.brainage_combat_companion.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingMovementAccessMixin {
    @Invoker("getFrictionInfluencedSpeed")
    float companion$nativeFrictionSpeed(float friction);

    @Accessor("lerpYHeadRot")
    void companion$setLerpYHeadRot(double yHeadRot);

    @Accessor("lerpHeadSteps")
    void companion$setLerpHeadSteps(int steps);
}
