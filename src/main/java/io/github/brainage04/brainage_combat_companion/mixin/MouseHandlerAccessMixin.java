package io.github.brainage04.brainage_combat_companion.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessMixin {
    @Accessor("xpos")
    void companion$setXpos(double xpos);

    @Accessor("ypos")
    void companion$setYpos(double ypos);
}
