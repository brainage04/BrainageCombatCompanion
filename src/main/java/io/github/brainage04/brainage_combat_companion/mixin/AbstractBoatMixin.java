package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.BoatDropSpeed;
import io.github.brainage04.brainage_combat_companion.RaceBoatCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractBoat.class)
abstract class AbstractBoatMixin {
    @Shadow private AbstractBoat.Status status;

    @Inject(method = "controlBoat", at = @At("TAIL"))
    private void companion$holdTheSpeedInTheAir(final CallbackInfo ci) {
        BoatDropSpeed.tick((AbstractBoat) (Object) this, this.status);
    }

    @Inject(method = "canCollideWith", at = @At("HEAD"), cancellable = true)
    private void companion$passThroughRace(
            final Entity other, final CallbackInfoReturnable<Boolean> cir) {
        if (RaceBoatCollision.passesThrough((Entity) (Object) this, other)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "push", at = @At("HEAD"), cancellable = true)
    private void companion$doNotPushRace(final Entity other, final CallbackInfo ci) {
        if (RaceBoatCollision.passesThrough((Entity) (Object) this, other)) {
            ci.cancel();
        }
    }
}
