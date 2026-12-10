package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import io.github.brainage04.brainage_combat_companion.LegacyHurtShader;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.ShaderManager$Configs")
abstract class ShaderManagerMixin {
    @Unique
    private static final Identifier brainage_combat_companion$ENTITY =
            Identifier.withDefaultNamespace("core/entity");

    @Inject(method = "getShader", at = @At("RETURN"), cancellable = true, require = 0)
    private void companion$floatHurtWeight(
            final Identifier id, final ShaderType type, final CallbackInfoReturnable<String> cir) {
        if (type == ShaderType.FRAGMENT && brainage_combat_companion$ENTITY.equals(id)) {
            cir.setReturnValue(LegacyHurtShader.apply(cir.getReturnValue()));
        }
    }
}
