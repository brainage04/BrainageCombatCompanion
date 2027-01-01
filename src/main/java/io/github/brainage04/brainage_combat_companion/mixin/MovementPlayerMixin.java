package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import io.github.brainage04.brainage_combat_companion.LegacySneakShape;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class MovementPlayerMixin {
    @Unique private static final float brainage_combat_companion$BASE_AIR_SPEED = 0.02F;
    @Unique private static final double brainage_combat_companion$SPRINT_AIR_SPEED_BONUS = 0.3;

    @Unique
    private float brainage_combat_companion$airSpeed = brainage_combat_companion$BASE_AIR_SPEED;

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void companion$rememberAirSpeed(final CallbackInfo callback) {
        if ((Object) this instanceof LocalPlayer player) {
            this.brainage_combat_companion$airSpeed =
                    player.isSprinting()
                            ? (float)
                                    ((double) brainage_combat_companion$BASE_AIR_SPEED
                                            + (double) brainage_combat_companion$BASE_AIR_SPEED
                                                    * brainage_combat_companion$SPRINT_AIR_SPEED_BONUS)
                            : brainage_combat_companion$BASE_AIR_SPEED;
        }
    }

    @ModifyReturnValue(method = "getFlyingSpeed", at = @At("RETURN"))
    private float companion$legacyAirSpeed(final float original) {
        return (Object) this instanceof LocalPlayer player
                        && CombatCompanion.POLICY.legacy()
                        && !player.getAbilities().flying
                        && !LegacyMovement.vanillaSwim(player)
                ? this.brainage_combat_companion$airSpeed
                : original;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void companion$refreshCrouchInWater(final CallbackInfo callback) {
        final Player player = (Player) (Object) this;
        if (player.isCrouching()
                && LegacySneakShape.enabled(player)
                && player.getDimensions(Pose.CROUCHING).height() != player.getBbHeight()) {
            player.refreshDimensions();
        }
    }
}
