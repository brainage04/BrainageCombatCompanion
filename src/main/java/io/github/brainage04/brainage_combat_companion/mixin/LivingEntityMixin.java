package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Redirect(
            method = "handleRelativeFrictionAndCalculateMovement",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;getFrictionInfluencedSpeed(F)F"))
    private float companion$legacyGroundSpeed(final LivingEntity entity, final float friction) {
        return entity instanceof LocalPlayer player
                        && CombatCompanion.POLICY.legacy()
                        && player.onGround()
                        && !LegacyMovement.vanillaSwim(player)
                ? LegacyMovement.groundSpeed(player, friction)
                : ((LivingMovementAccessMixin) entity).companion$nativeFrictionSpeed(friction);
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void companion$legacyJump(final CallbackInfo callback) {
        if ((Object) this instanceof LocalPlayer player
                && CombatCompanion.POLICY.legacy()
                && !LegacyMovement.vanillaSwim(player)) {
            LegacyMovement.jump(player);
            callback.cancel();
        }
    }

    // First three double stores in this slice are dx, dy, dz (LivingEntity.java:3046-3070).
    @ModifyVariable(
            method = "aiStep",
            at = @At("STORE"),
            ordinal = 0,
            slice =
                    @Slice(
                            from =
                                    @At(
                                            value = "INVOKE",
                                            target =
                                                    "Lnet/minecraft/world/entity/LivingEntity;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;"),
                            to =
                                    @At(
                                            value = "INVOKE",
                                            target =
                                                    "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V")))
    private double companion$legacyMotionX(final double component) {
        return this.brainage_combat_companion$cutoff(component);
    }

    @ModifyVariable(
            method = "aiStep",
            at = @At("STORE"),
            ordinal = 1,
            slice =
                    @Slice(
                            from =
                                    @At(
                                            value = "INVOKE",
                                            target =
                                                    "Lnet/minecraft/world/entity/LivingEntity;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;"),
                            to =
                                    @At(
                                            value = "INVOKE",
                                            target =
                                                    "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V")))
    private double companion$legacyMotionY(final double component) {
        return this.brainage_combat_companion$cutoff(component);
    }

    @ModifyVariable(
            method = "aiStep",
            at = @At("STORE"),
            ordinal = 2,
            slice =
                    @Slice(
                            from =
                                    @At(
                                            value = "INVOKE",
                                            target =
                                                    "Lnet/minecraft/world/entity/LivingEntity;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;"),
                            to =
                                    @At(
                                            value = "INVOKE",
                                            target =
                                                    "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V")))
    private double companion$legacyMotionZ(final double component) {
        return this.brainage_combat_companion$cutoff(component);
    }

    @Unique
    private double brainage_combat_companion$cutoff(final double component) {
        return (Object) this instanceof LocalPlayer player
                        && CombatCompanion.POLICY.legacy()
                        && !LegacyMovement.vanillaSwim(player)
                ? LegacyMovement.cutoff(component)
                : component;
    }
}
