package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyAttack;
import io.github.brainage04.brainage_combat_companion.LegacyMath;
import net.minecraft.client.Minecraft;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "cannotAttackWithItem", at = @At("HEAD"), cancellable = true)
    private void companion$serverChargePermission(
            ItemStack stack, int tolerance, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == Minecraft.getInstance().player
                && CombatCompanion.POLICY.noAttackCooldown()) cir.setReturnValue(false);
    }

    // 1.7 and 1.8 have no swimming. Every client-side player recomputes the flag from sprint and
    // water each tick, so remote players are held to the same rule as the local one.
    @Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
    private void companion$noLegacySwimming(CallbackInfo callback) {
        Player player = (Player) (Object) this;
        if (player.level().isClientSide() && CombatCompanion.POLICY.legacySwimming()) {
            player.setSwimming(false);
            callback.cancel();
        }
    }

    @Unique
    private boolean companion$localLegacy() {
        return (Object) this == Minecraft.getInstance().player && CombatCompanion.POLICY.legacy();
    }

    @Inject(method = "getAttackStrengthScale", at = @At("HEAD"), cancellable = true)
    private void companion$fullClientCharge(
            float partialTick, CallbackInfoReturnable<Float> callback) {
        if (companion$localLegacy() && CombatCompanion.POLICY.noAttackCooldown()) {
            callback.setReturnValue(1.0F);
        }
    }

    @Inject(method = "isSweepAttack", at = @At("HEAD"), cancellable = true)
    private void companion$noLegacySweep(
            boolean charged,
            boolean critical,
            boolean sprint,
            CallbackInfoReturnable<Boolean> callback) {
        if (companion$localLegacy()) callback.setReturnValue(false);
    }

    @ModifyExpressionValue(
            method = "canCriticalAttack",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Player;isSprinting()Z"))
    private boolean companion$sprintingCritical(boolean sprinting) {
        return sprinting && !companion$localLegacy();
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/player/Player;getEnchantedDamage(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;)F"))
    private float companion$heldDamageEnchantments(
            Player player,
            Entity target,
            float damage,
            DamageSource source,
            Operation<Float> original) {
        return companion$localLegacy()
                ? damage
                        + LegacyAttack.damageBonus(
                                player.getMainHandItem(),
                                target instanceof LivingEntity,
                                CombatCompanion.POLICY.mode().equals("1.7"))
                : original.call(player, target, damage, source);
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/player/Player;getKnockback(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)F"))
    private float companion$heldKnockbackEnchantments(
            Player player, Entity target, DamageSource source, Operation<Float> original) {
        return companion$localLegacy()
                ? LegacyAttack.knockbackBonus(
                        player.getMainHandItem(),
                        target instanceof LivingEntity,
                        CombatCompanion.POLICY.mode().equals("1.7"))
                : original.call(player, target, source);
    }

    @Inject(method = "causeExtraKnockback", at = @At("HEAD"), cancellable = true)
    private void companion$addPredictedKnockback(
            Entity target,
            float strength,
            Vec3 oldMovement,
            DamageSource source,
            float damage,
            boolean effect,
            CallbackInfo callback) {
        if (!companion$localLegacy()) return;
        Player player = (Player) (Object) this;
        if (strength > 0.0F) {
            float yaw = player.getYRot() * (float) Math.PI / 180.0F;
            target.push(-LegacyMath.sin(yaw) * strength, 0.1, LegacyMath.cos(yaw) * strength);
            player.setDeltaMovement(player.getDeltaMovement().multiply(0.6, 1.0, 0.6));
            player.setSprinting(false);
        }
        callback.cancel();
    }
}
