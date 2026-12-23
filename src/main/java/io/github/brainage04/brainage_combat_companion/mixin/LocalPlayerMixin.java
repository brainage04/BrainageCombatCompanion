package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import io.github.brainage04.brainage_combat_companion.LegacyPicking;
import io.github.brainage04.brainage_combat_companion.LegacySneakEyeExtension;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin implements LegacySneakEyeExtension {
    @Unique private static final float brainage_combat_companion$SNEAK_EYE_OFFSET = 0.2F;
    @Unique private static final float brainage_combat_companion$SNEAK_EYE_DECAY = 0.4F;
    @Unique private float brainage_combat_companion$sneakOffset;
    @Unique private float brainage_combat_companion$previousSneakOffset;

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void companion$advanceSneakEye(final CallbackInfo callback) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        this.brainage_combat_companion$previousSneakOffset =
                this.brainage_combat_companion$sneakOffset;
        if (!LegacySneakEyeExtension.brainage_combat_companion$enabled(player)) {
            this.brainage_combat_companion$sneakOffset = 0;
            this.brainage_combat_companion$previousSneakOffset = 0;
            return;
        }
        if (player.input.keyPresses.shift()
                && this.brainage_combat_companion$sneakOffset
                        < brainage_combat_companion$SNEAK_EYE_OFFSET) {
            this.brainage_combat_companion$sneakOffset = brainage_combat_companion$SNEAK_EYE_OFFSET;
        }
        this.brainage_combat_companion$sneakOffset *= brainage_combat_companion$SNEAK_EYE_DECAY;
    }

    @Override
    public double brainage_combat_companion$eyeHeight(final float partialTick) {
        return (double) Avatar.DEFAULT_EYE_HEIGHT
                - (this.brainage_combat_companion$previousSneakOffset
                        + ((double) this.brainage_combat_companion$sneakOffset
                                        - this.brainage_combat_companion$previousSneakOffset)
                                * partialTick);
    }

    @ModifyReturnValue(method = "shouldStopRunSprinting", at = @At("RETURN"))
    private boolean companion$legacyUseStopsSprint(final boolean original) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        return original
                || CombatCompanion.POLICY.legacy()
                        && !LegacyMovement.vanillaSwim(player)
                        && player.isUsingItem();
    }

    @Inject(method = "modifyInput", at = @At("HEAD"), cancellable = true)
    private void companion$legacyInput(
            final Vec2 input, final CallbackInfoReturnable<Vec2> callback) {
        final LocalPlayer player = (LocalPlayer) (Object) this;
        if (CombatCompanion.POLICY.legacy() && !LegacyMovement.vanillaSwim(player)) {
            callback.setReturnValue(LegacyMovement.input(player));
        }
    }

    @Inject(method = "raycastHitResult", at = @At("HEAD"), cancellable = true)
    private void companion$legacyPicking(
            final float partial,
            final Entity camera,
            final CallbackInfoReturnable<HitResult> callback) {
        if (CombatCompanion.POLICY.legacy()) {
            callback.setReturnValue(
                    LegacyPicking.pick((LocalPlayer) (Object) this, camera, partial));
        }
    }
}
