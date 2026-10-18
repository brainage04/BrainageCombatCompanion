package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingHookRenderer.class)
abstract class FishingHookRendererMixin {
    @ModifyReturnValue(method = "getPlayerHandPos", at = @At("RETURN"))
    private Vec3 companion$renderLineOnly(Vec3 original, Player owner, float swing, float partial) {
        Minecraft client = Minecraft.getInstance();
        if (owner != client.player
                || !client.options.getCameraType().isFirstPerson()
                || !CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)) return original;
        double offset = CombatCompanion.style17() ? 0.08 : 0.03;
        int sign = FishingHookRenderer.getHoldingArm(owner) == HumanoidArm.RIGHT ? 1 : -1;
        double yaw = Math.toRadians(owner.getYRot());
        return original.add(sign * offset * Math.cos(yaw), offset, sign * offset * Math.sin(yaw));
    }
}
