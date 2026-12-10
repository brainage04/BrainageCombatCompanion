package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.LegacySneakEyeExtension;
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
            final float partialTick, final CallbackInfoReturnable<Vec3> callback) {
        final Entity entity = (Entity) (Object) this;
        if (LegacySneakEyeExtension.brainage_combat_companion$enabled(entity)) {
            callback.setReturnValue(
                    new Vec3(
                            entity.xo + (entity.getX() - entity.xo) * partialTick,
                            entity.yo
                                    + (entity.getY() - entity.yo) * partialTick
                                    + ((LegacySneakEyeExtension) entity)
                                            .brainage_combat_companion$eyeHeight(partialTick),
                            entity.zo + (entity.getZ() - entity.zo) * partialTick));
        }
    }

    @ModifyReturnValue(method = "getEyeY", at = @At("RETURN"))
    private double companion$currentEye(final double original) {
        final Entity entity = (Entity) (Object) this;
        return LegacySneakEyeExtension.brainage_combat_companion$enabled(entity)
                ? entity.getY()
                        + ((LegacySneakEyeExtension) entity).brainage_combat_companion$eyeHeight(1)
                : original;
    }
}
