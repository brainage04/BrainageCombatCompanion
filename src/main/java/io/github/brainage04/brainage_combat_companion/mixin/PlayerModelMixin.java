package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;
    @Shadow @Final public ModelPart jacket;

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
            at = @At("TAIL"))
    private void companion$historicalSkinLayers(
            final AvatarRenderState state, final CallbackInfo ci) {
        if (!CombatCompanion.style17() || !CombatCompanion.legacyModelAnimations()) {
            return;
        }
        this.leftSleeve.visible = this.rightSleeve.visible = false;
        this.leftPants.visible = this.rightPants.visible = false;
        this.jacket.visible = false;
    }
}
