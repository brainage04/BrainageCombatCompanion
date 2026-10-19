package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Adjusts the existing motion locals without allocating a replacement vector. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyVariable(method = "aiStep", at = @At("STORE"), ordinal = 0)
    private double companion$legacyMotionX(double component) {
        return companion$cutoff(component);
    }

    @ModifyVariable(method = "aiStep", at = @At("STORE"), ordinal = 1)
    private double companion$legacyMotionY(double component) {
        return companion$cutoff(component);
    }

    @ModifyVariable(method = "aiStep", at = @At("STORE"), ordinal = 2)
    private double companion$legacyMotionZ(double component) {
        return companion$cutoff(component);
    }

    private double companion$cutoff(double component) {
        return (Object) this instanceof LocalPlayer && CombatCompanion.POLICY.legacy()
                ? LegacyMovement.cutoff(component)
                : component;
    }
}
