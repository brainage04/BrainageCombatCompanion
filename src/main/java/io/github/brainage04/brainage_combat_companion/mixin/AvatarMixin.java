package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat.protocol.LegacyPlayerShape;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacySneakShape;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Avatar.class)
abstract class AvatarMixin {
    @ModifyReturnValue(method = "getDefaultDimensions", at = @At("RETURN"))
    private EntityDimensions companion$legacyShape(
            final EntityDimensions original, final Pose pose) {
        final Entity entity = (Entity) (Object) this;
        // The standing box under the swimming key also stops updatePlayerPose's crawl fallback.
        if (pose == Pose.SWIMMING
                && entity.level().isClientSide()
                && CombatCompanion.POLICY.legacySwimming()) {
            return LegacyPlayerShape.SWIMMING;
        }
        return pose == Pose.CROUCHING && LegacySneakShape.enabled(entity)
                ? LegacyPlayerShape.CROUCHING
                : original;
    }
}
