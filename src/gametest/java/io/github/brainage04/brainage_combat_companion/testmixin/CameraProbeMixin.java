package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.CameraProbe;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraProbeMixin {
    @Shadow private Entity entity;
    @Shadow private Vec3 position;
    @Shadow private float eyeHeight;
    @Shadow private float eyeHeightOld;
    @Unique private static float companion$partial;
    @Unique private static long companion$sequence;

    @Inject(method = "alignWithEntity", at = @At("HEAD"))
    private void companion$recordPartial(final float partialTicks, final CallbackInfo ci) {
        companion$partial = partialTicks;
    }

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void companion$recordCamera(final CallbackInfo ci) {
        if (this.entity == null) {
            return;
        }
        final double feet = Mth.lerp(companion$partial, this.entity.yo, this.entity.getY());
        CameraProbe.capture(
                this.position.y - feet,
                this.eyeHeight,
                this.eyeHeightOld,
                companion$partial,
                ++companion$sequence);
    }
}
