package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.LegacyHurtOverlay;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentLayerRendererMixin {
    @Unique private boolean companion$hurtQueued;

    @Inject(
            method =
                    "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
                            + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
                            + "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
                            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At("HEAD"))
    private void companion$beginEquipment(CallbackInfo ci) {
        companion$hurtQueued = false;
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
                                            + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;I"
                                            + "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void companion$armourHurt(
            Args args, @Local(argsOnly = true) SubmitNodeCollector collector) {
        Object state = args.get(1);
        if (LegacyHurtOverlay.applies(state) && args.get(3) != RenderTypes.armorEntityGlint()) {
            args.set(5, OverlayTexture.NO_OVERLAY);
            if (!companion$hurtQueued) {
                LegacyHurtOverlay.submit(
                        (Model<Object>) args.get(0),
                        state,
                        (PoseStack) args.get(2),
                        collector,
                        (Integer) args.get(4));
                companion$hurtQueued = true;
            }
        }
    }
}
