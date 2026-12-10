package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.VelocityMotionCapture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class VelocityMotionMixin {
    @Inject(method = "lerpMotion", at = @At("RETURN"))
    private void companionTest$motion(final Vec3 movement, final CallbackInfo callback) {
        VelocityMotionCapture.received((Entity) (Object) this, movement);
    }
}
