package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.LegacyHurtOverlay;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Cosmetic only, so a rendering change logs a failed injection instead of taking the game down. */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    @Unique private static final int brainage_combat_companion$PACKED_LIGHT_ARG = 4;
    @Unique private static final int brainage_combat_companion$PACKED_OVERLAY_ARG = 5;

    @SuppressWarnings("unchecked")
    @ModifyArgs(
            method =
                    "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"),
            require = 0)
    private void companion$hurtAfterEquipment(
            final Args args, @Local(argsOnly = true) final SubmitNodeCollector collector) {
        final Object state = args.get(1);
        if (LegacyHurtOverlay.applies(state)) {
            args.set(brainage_combat_companion$PACKED_OVERLAY_ARG, OverlayTexture.NO_OVERLAY);
            LegacyHurtOverlay.submit(
                    (Model<Object>) args.get(0),
                    state,
                    (PoseStack) args.get(2),
                    collector,
                    (Integer) args.get(brainage_combat_companion$PACKED_LIGHT_ARG));
        }
    }
}
