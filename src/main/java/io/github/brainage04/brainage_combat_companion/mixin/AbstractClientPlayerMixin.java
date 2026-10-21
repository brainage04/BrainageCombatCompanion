package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCameraMotion;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin implements LegacyCameraMotion {
    @Unique private float companion$cameraPitch;
    @Unique private float companion$previousCameraPitch;

    @Inject(method = "updateBob", at = @At("TAIL"))
    private void companion$airbornePitch(CallbackInfo ci) {
        if (!CombatCompanion.enabled(Cosmetic.HURT_TILT)) {
            companion$cameraPitch = 0;
            companion$previousCameraPitch = 0;
            return;
        }
        AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
        companion$previousCameraPitch = companion$cameraPitch;
        float target =
                player.onGround() || player.getHealth() <= 0
                        ? 0
                        : (float)
                                (Math.atan(-player.getDeltaMovement().y * 0.20000000298023224D)
                                        * 15.0D);
        companion$cameraPitch += (target - companion$cameraPitch) * 0.8F;
    }

    @Override
    public float companion$cameraPitch(float partialTick) {
        return Mth.lerp(partialTick, companion$previousCameraPitch, companion$cameraPitch);
    }
}
