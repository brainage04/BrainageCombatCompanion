package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.LegacySneakEye;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class SneakEyeMixin {
    @Inject(
            method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"),
            cancellable = true)
    private void companion$interpolatedEye(
            float partialTick, CallbackInfoReturnable<Vec3> callback) {
        Entity entity = (Entity) (Object) this;
        if (LegacySneakEye.enabled(entity)) {
            callback.setReturnValue(
                    new Vec3(
                            entity.xo + (entity.getX() - entity.xo) * partialTick,
                            entity.yo
                                    + (entity.getY() - entity.yo) * partialTick
                                    + ((LegacySneakEye) entity).companion$eyeHeight(partialTick),
                            entity.zo + (entity.getZ() - entity.zo) * partialTick));
        }
    }

    @ModifyReturnValue(method = "getEyeY", at = @At("RETURN"))
    private double companion$currentEye(double original) {
        Entity entity = (Entity) (Object) this;
        return LegacySneakEye.enabled(entity)
                ? entity.getY() + ((LegacySneakEye) entity).companion$eyeHeight(1)
                : original;
    }
}
