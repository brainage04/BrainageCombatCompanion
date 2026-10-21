package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Negotiated local-player cutoff, ground acceleration and jump rules. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Redirect(
            method = "handleRelativeFrictionAndCalculateMovement",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;getFrictionInfluencedSpeed(F)F"))
    private float companion$legacyGroundSpeed(LivingEntity entity, float friction) {
        return entity instanceof LocalPlayer player
                        && CombatCompanion.POLICY.legacy()
                        && player.onGround()
                ? LegacyMovement.groundSpeed(player, friction)
                : ((LivingMovementAccess) entity).companion$nativeFrictionSpeed(friction);
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void companion$legacyJump(CallbackInfo callback) {
        if ((Object) this instanceof LocalPlayer player && CombatCompanion.POLICY.legacy()) {
            LegacyMovement.jump(player);
            callback.cancel();
        }
    }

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
