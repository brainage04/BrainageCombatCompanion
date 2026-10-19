package io.github.brainage04.brainage_combat_companion.mixin;

import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mth.class)
public interface MthAccess {
    @Accessor("SIN")
    static float[] companion$sineTable() {
        throw new AssertionError();
    }
}
