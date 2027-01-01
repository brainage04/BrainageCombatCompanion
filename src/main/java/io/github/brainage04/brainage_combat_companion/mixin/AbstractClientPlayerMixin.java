package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCameraMotionExtension;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin implements LegacyCameraMotionExtension {
    @Unique private static final float brainage_combat_companion$CAMERA_PITCH_DAMPING = 0.8F;
    @Unique private float brainage_combat_companion$cameraPitch;
    @Unique private float brainage_combat_companion$previousCameraPitch;

    @Inject(method = "updateBob", at = @At("TAIL"))
    private void companion$airbornePitch(final CallbackInfo ci) {
        if (!CombatCompanion.enabled(EnumCosmetic.HURT_TILT)) {
            this.brainage_combat_companion$cameraPitch = 0;
            this.brainage_combat_companion$previousCameraPitch = 0;
            return;
        }
        final AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
        this.brainage_combat_companion$previousCameraPitch =
                this.brainage_combat_companion$cameraPitch;
        if (LegacyMovement.vanillaSwim(player)) {
            this.brainage_combat_companion$cameraPitch = 0;
            return;
        }
        final float target =
                player.onGround() || player.getHealth() <= 0
                        ? 0
                        : (float)
                                (Math.atan(-player.getDeltaMovement().y * 0.20000000298023224D)
                                        * 15.0D);
        this.brainage_combat_companion$cameraPitch +=
                (target - this.brainage_combat_companion$cameraPitch)
                        * brainage_combat_companion$CAMERA_PITCH_DAMPING;
    }

    @Override
    public float brainage_combat_companion$cameraPitch(final float partialTick) {
        return Mth.lerp(
                partialTick,
                this.brainage_combat_companion$previousCameraPitch,
                this.brainage_combat_companion$cameraPitch);
    }
}
