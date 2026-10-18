package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentLayerRendererMixin {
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
    private void companion$armourHurt(Args args) {
        if (CombatCompanion.enabled(Cosmetic.ARMOUR_TINT)
                && args.get(1) instanceof LivingEntityRenderState state
                && state.hasRedOverlay) {
            args.set(5, OverlayTexture.pack(0, true));
            int tint = CombatCompanion.style17() ? 0xFFFF6666 : 0xFFFF8080;
            args.set(6, ARGB.multiply(args.get(6), tint));
        }
    }
}
