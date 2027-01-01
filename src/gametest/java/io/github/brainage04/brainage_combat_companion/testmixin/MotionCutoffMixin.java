package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.MotionCutoffCapture;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class MotionCutoffMixin {
    @Inject(
            method = "aiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V",
                            shift = At.Shift.AFTER))
    private void companion$observeCutoff(final CallbackInfo callback) {
        MotionCutoffCapture.capture((LivingEntity) (Object) this);
    }

    @Inject(
            method = "aiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;applyInput()V",
                            shift = At.Shift.AFTER))
    private void companion$observeInput(final CallbackInfo callback) {
        MotionCutoffCapture.captureInput((LivingEntity) (Object) this);
    }
}
