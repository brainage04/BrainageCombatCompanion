package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyBipedPose;
import io.github.brainage04.brainage_combat_companion.LegacyHandPose;
import io.github.brainage04.brainage_combat_companion.LegacyHeldItemPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    @Inject(
            method = "submitArmWithItem",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/model/ArmedModel;translateToHand("
                                            + "Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
                                            + "Lnet/minecraft/world/entity/HumanoidArm;"
                                            + "Lcom/mojang/blaze3d/vertex/PoseStack;)V",
                            shift = At.Shift.AFTER))
    private void companion$historicalSwordAttachment(
            final ArmedEntityRenderState state,
            final ItemStackRenderState item,
            final ItemStack stack,
            final HumanoidArm arm,
            final PoseStack poses,
            final SubmitNodeCollector collector,
            final int light,
            final CallbackInfo ci) {
        if (!(state instanceof AvatarRenderState avatar)
                || !CombatCompanion.legacyModelAnimations()
                || arm != avatar.mainArm
                || !LegacyHandPose.supported(stack)
                || !stack.is(ItemTags.SWORDS)) {
            return;
        }
        LegacyHeldItemPose.apply(
                poses,
                arm == HumanoidArm.LEFT,
                LegacyBipedPose.isMainHandBlocking(avatar)
                        && CombatCompanion.enabled(EnumCosmetic.BLOCK_HIT));
    }
}
