package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyMovement;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityMovementMixin {
    @Inject(
            method = "push(Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void companion$legacyClientCollision(final Entity other, final CallbackInfo callback) {
        final Entity entity = (Entity) (Object) this;
        if (CombatCompanion.POLICY.legacy()
                && (entity instanceof LocalPlayer || other instanceof LocalPlayer)
                && !LegacyMovement.vanillaSwim(entity)
                && !LegacyMovement.vanillaSwim(other)) {
            callback.cancel();
        }
    }

    @Inject(method = "moveRelative", at = @At("HEAD"), cancellable = true)
    private void companion$legacyRelative(
            final float speed, final Vec3 input, final CallbackInfo callback) {
        if ((Object) this instanceof LocalPlayer player
                && CombatCompanion.POLICY.legacy()
                && !LegacyMovement.vanillaSwim(player)
                && input.y == 0.0) {
            LegacyMovement.moveRelative(player, speed, input);
            callback.cancel();
        }
    }
}
