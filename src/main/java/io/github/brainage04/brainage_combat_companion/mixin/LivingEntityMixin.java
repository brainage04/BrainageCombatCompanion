package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import io.github.brainage04.brainage_combat_companion.LegacyWater;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Negotiated local-player cutoff, ground acceleration, jump and water rules. */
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
                ? LegacyMovement.groundSpeed(player, friction)
                : ((LivingMovementAccessMixin) entity).companion$nativeFrictionSpeed(friction);
    }

    // 1.7 and 1.8 never read the sprint flag in water: drag 0.8 whether sprinting or not.
    @ModifyExpressionValue(
            method = "travelInWater",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;isSprinting()Z"))
    private boolean companion$legacyWaterSprint(final boolean sprinting) {
        return sprinting && !LegacyWater.applies((LivingEntity) (Object) this);
    }

    // 1.7 and 1.8 sink by 0.02 per tick after the 0.8 vertical drag, sprinting or not.
    @Inject(method = "getFluidFallingAdjustedMovement", at = @At("HEAD"), cancellable = true)
    private void companion$legacySink(
            final double baseGravity,
            final boolean isFalling,
            final Vec3 movement,
            final CallbackInfoReturnable<Vec3> callback) {
        final LivingEntity entity = (LivingEntity) (Object) this;
        if (baseGravity != 0.0 && entity.isInWater() && LegacyWater.applies(entity)) {
            callback.setReturnValue(LegacyWater.sink(movement));
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void companion$legacyJump(final CallbackInfo callback) {
        if ((Object) this instanceof LocalPlayer player && CombatCompanion.POLICY.legacy()) {
            LegacyMovement.jump(player);
            callback.cancel();
        }
    }

    // The three movement components are the first double stores between reading the current motion
    // and writing it back; the slices keep the ordinals from shifting with any other double local.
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
        return (Object) this instanceof LocalPlayer && CombatCompanion.POLICY.legacy()
                ? LegacyMovement.cutoff(component)
                : component;
    }
}
