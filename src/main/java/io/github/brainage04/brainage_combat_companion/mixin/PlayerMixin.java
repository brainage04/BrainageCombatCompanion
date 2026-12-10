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
    @Unique private static final double brainage_combat_companion$LEGACY_KNOCKBACK_LIFT = 0.1;
    @Unique private static final double brainage_combat_companion$ATTACKER_KNOCKBACK_SLOWDOWN = 0.6;

    @Inject(method = "cannotAttackWithItem", at = @At("HEAD"), cancellable = true)
    private void companion$serverChargePermission(
            final ItemStack stack, final int tolerance, final CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == Minecraft.getInstance().player
                && CombatCompanion.POLICY.noAttackCooldown()) {
            cir.setReturnValue(false);
        }
    }

    // 1.7 and 1.8 have no swimming. Every client-side player recomputes the flag from sprint and
    // water each tick, so remote players are held to the same rule as the local one.
    @Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
    private void companion$noLegacySwimming(final CallbackInfo callback) {
        final Player player = (Player) (Object) this;
        if (player.level().isClientSide() && CombatCompanion.POLICY.legacySwimming()) {
            player.setSwimming(false);
            callback.cancel();
        }
    }

    @Unique
    private boolean brainage_combat_companion$localLegacy() {
        return (Object) this == Minecraft.getInstance().player && CombatCompanion.POLICY.legacy();
    }

    @Inject(method = "getAttackStrengthScale", at = @At("HEAD"), cancellable = true)
    private void companion$fullClientCharge(
            final float partialTick, final CallbackInfoReturnable<Float> callback) {
        if (this.brainage_combat_companion$localLegacy()
                && CombatCompanion.POLICY.noAttackCooldown()) {
            callback.setReturnValue(1.0F);
        }
    }

    @Inject(method = "isSweepAttack", at = @At("HEAD"), cancellable = true)
    private void companion$noLegacySweep(
            final boolean charged,
            final boolean critical,
            final boolean sprint,
            final CallbackInfoReturnable<Boolean> callback) {
        if (this.brainage_combat_companion$localLegacy()) {
            callback.setReturnValue(false);
        }
    }

    @ModifyExpressionValue(
            method = "canCriticalAttack",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/player/Player;isSprinting()Z"))
    private boolean companion$sprintingCritical(final boolean sprinting) {
        return sprinting && !this.brainage_combat_companion$localLegacy();
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/player/Player;getEnchantedDamage(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;)F"))
    private float companion$heldDamageEnchantments(
            final Player player,
            final Entity target,
            final float damage,
            final DamageSource source,
            final Operation<Float> original) {
        return this.brainage_combat_companion$localLegacy()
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
            final Player player,
            final Entity target,
            final DamageSource source,
            final Operation<Float> original) {
        return this.brainage_combat_companion$localLegacy()
                ? LegacyAttack.knockbackBonus(
                        player.getMainHandItem(),
                        target instanceof LivingEntity,
                        CombatCompanion.POLICY.mode().equals("1.7"))
                : original.call(player, target, source);
    }

    @Inject(method = "causeExtraKnockback", at = @At("HEAD"), cancellable = true)
    private void companion$addPredictedKnockback(
            final Entity target,
            final float strength,
            final Vec3 oldMovement,
            final DamageSource source,
            final float damage,
            final boolean effect,
            final CallbackInfo callback) {
        if (!this.brainage_combat_companion$localLegacy()) {
            return;
        }
        final Player player = (Player) (Object) this;
        if (strength > 0.0F) {
            final float yaw = player.getYRot() * (float) Math.PI / 180.0F;
            target.push(
                    -LegacyMath.sin(yaw) * strength,
                    brainage_combat_companion$LEGACY_KNOCKBACK_LIFT,
                    LegacyMath.cos(yaw) * strength);
            player.setDeltaMovement(
                    player.getDeltaMovement()
                            .multiply(
                                    brainage_combat_companion$ATTACKER_KNOCKBACK_SLOWDOWN,
                                    1.0,
                                    brainage_combat_companion$ATTACKER_KNOCKBACK_SLOWDOWN));
            player.setSprinting(false);
        }
        callback.cancel();
    }
}
