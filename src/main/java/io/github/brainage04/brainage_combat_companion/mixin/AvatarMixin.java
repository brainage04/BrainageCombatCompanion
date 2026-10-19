package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat.protocol.LegacyPlayerShape;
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
    private EntityDimensions companion$legacySneakShape(EntityDimensions original, Pose pose) {
        return pose == Pose.CROUCHING && LegacySneakShape.enabled((Entity) (Object) this)
                ? LegacyPlayerShape.CROUCHING
                : original;
    }
}
