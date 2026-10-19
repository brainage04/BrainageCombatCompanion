package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.LegacyItemDisplay;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ItemStackRenderState.class)
abstract class ItemStackRenderStateMixin implements LegacyItemDisplay.StateAccess {
    @Shadow private int activeLayerCount;
    @Shadow private ItemStackRenderState.LayerRenderState[] layers;

    @Override
    public void companion$display(ItemTransform transform, @Nullable Matrix4fc localTransform) {
        for (int i = 0; i < activeLayerCount; i++) {
            layers[i].setItemTransform(transform);
            if (localTransform != null) layers[i].setLocalTransform(localTransform);
        }
    }
}
