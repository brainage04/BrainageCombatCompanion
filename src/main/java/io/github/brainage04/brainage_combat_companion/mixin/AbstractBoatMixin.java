package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.RaceBoatCollision;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The boat a player drives moves on their own client, so a BM race boat's pass-through (see {@link
 * RaceBoatCollision}) has to be predicted here too: otherwise the client stops the boat against the
 * racer ahead even though the server lets it through.
 */
@Mixin(AbstractBoat.class)
abstract class AbstractBoatMixin {
    @Inject(method = "canCollideWith", at = @At("HEAD"), cancellable = true)
    private void companion$passThroughRace(Entity other, CallbackInfoReturnable<Boolean> cir) {
        if (RaceBoatCollision.passesThrough((Entity) (Object) this, other)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "push", at = @At("HEAD"), cancellable = true)
    private void companion$doNotPushRace(Entity other, CallbackInfo ci) {
        if (RaceBoatCollision.passesThrough((Entity) (Object) this, other)) {
            ci.cancel();
        }
    }
}
