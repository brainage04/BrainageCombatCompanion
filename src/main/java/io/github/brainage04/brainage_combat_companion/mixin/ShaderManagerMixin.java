package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import io.github.brainage04.brainage_combat_companion.LegacyHurtShader;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Patches the loaded source of the vanilla entity shader. Cosmetic only, so a shader-manager change
 * logs a failed injection instead of taking the game down.
 */
@Mixin(targets = "net.minecraft.client.renderer.ShaderManager$Configs")
abstract class ShaderManagerMixin {
    @Unique private static final Identifier ENTITY = Identifier.withDefaultNamespace("core/entity");

    @Unique private static String companion$source;
    @Unique private static String companion$transformed;

    @Inject(method = "getShader", at = @At("RETURN"), cancellable = true, require = 0)
    private void companion$floatHurtWeight(
            Identifier id, ShaderType type, CallbackInfoReturnable<String> cir) {
        if (type == ShaderType.FRAGMENT && ENTITY.equals(id)) {
            String source = cir.getReturnValue();
            if (source != companion$source) {
                companion$source = source;
                companion$transformed = LegacyHurtShader.apply(source);
            }
            cir.setReturnValue(companion$transformed);
        }
    }
}
