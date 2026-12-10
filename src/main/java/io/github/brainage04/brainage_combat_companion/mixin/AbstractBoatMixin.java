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

/**
 * The boat a player drives moves on their own client, so a BM race boat's pass-through (see {@link
 * RaceBoatCollision}) has to be predicted here too: otherwise the client stops the boat against the
 * racer ahead even though the server lets it through.
 *
 * <p>For the same reason the ice boat race's air drag setting ({@code boat_air_drag}) is applied
 * here, after vanilla's own drag and before the boat moves: the server cannot change a fall, only
 * the speed the boat lands with, so a client that keeps the speed in the air has to do it itself
 * (see {@link BoatDropSpeed}, and the race's landing refund is then not sent to this match).
 */
@Mixin(AbstractBoat.class)
abstract class AbstractBoatMixin {
    /** This tick's own status, read after vanilla has updated it: {@code IN_AIR} is a fall. */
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
