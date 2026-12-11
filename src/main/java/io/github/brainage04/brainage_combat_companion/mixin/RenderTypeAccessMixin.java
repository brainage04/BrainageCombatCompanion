package io.github.brainage04.brainage_combat_companion.mixin;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderType.class)
public interface RenderTypeAccessMixin {
    @Invoker("create")
    static RenderType companion$create(String name, RenderSetup setup) {
        throw new AssertionError("RenderType invoker was not transformed");
    }
}
