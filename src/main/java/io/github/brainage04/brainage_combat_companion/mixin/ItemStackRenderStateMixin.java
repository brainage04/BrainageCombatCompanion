package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.LegacyItemDisplay;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ItemStackRenderState.class)
abstract class ItemStackRenderStateMixin implements LegacyItemDisplay.StateExtension {
    @Shadow private int activeLayerCount;
    @Shadow private ItemStackRenderState.LayerRenderState[] layers;

    @Override
    public void brainage_combat_companion$display(
            final ItemTransform transform, final @Nullable Matrix4fc localTransform) {
        for (int i = 0; i < this.activeLayerCount; i++) {
            this.layers[i].setItemTransform(transform);
            if (localTransform != null) {
                this.layers[i].setLocalTransform(localTransform);
            }
        }
    }
}
