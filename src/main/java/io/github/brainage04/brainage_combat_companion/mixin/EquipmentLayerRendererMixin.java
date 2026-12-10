package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.LegacyHurtOverlay;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Queues the historical red pass once per equipped model, after its material layers. Cosmetic only,
 * so a rendering change logs a failed injection instead of taking the game down.
 */
@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentLayerRendererMixin {
    @Unique private static final int brainage_combat_companion$PACKED_LIGHT_ARG = 4;
    @Unique private boolean brainage_combat_companion$hurtQueued;

    @Inject(
            method =
                    "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
                            + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
                            + "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
                            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At("HEAD"),
            require = 0)
    private void companion$beginEquipment(final CallbackInfo ci) {
        this.brainage_combat_companion$hurtQueued = false;
    }

    @SuppressWarnings("unchecked")
    @ModifyArgs(
            method =
                    "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
                            + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
                            + "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
                            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel("
                                            + "Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
                                            + "Lcom/mojang/blaze3d/vertex/PoseStack;"
                                            + "Lnet/minecraft/client/renderer/rendertype/RenderType;III"
                                            + "Lnet/minecraft/client/renderer/texture/UvMapping;I)V"),
            require = 0)
    private void companion$armourHurt(
            final Args args, @Local(argsOnly = true) final SubmitNodeCollector collector) {
        final Object state = args.get(1);
        if (LegacyHurtOverlay.applies(state) && !this.brainage_combat_companion$hurtQueued) {
            LegacyHurtOverlay.submit(
                    (Model<Object>) args.get(0),
                    state,
                    (PoseStack) args.get(2),
                    collector,
                    (Integer) args.get(brainage_combat_companion$PACKED_LIGHT_ARG));
            this.brainage_combat_companion$hurtQueued = true;
        }
    }
}
