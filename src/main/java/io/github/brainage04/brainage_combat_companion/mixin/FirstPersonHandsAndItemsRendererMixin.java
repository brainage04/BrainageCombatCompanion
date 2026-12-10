package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.EnumCosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyHandPose;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the modern first-person item transform with the historical one, per hand. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void companion$legacyHands(
            final PlayerRenderState playerState,
            final FirstPersonHandsAndItemsRenderState state,
            final float partialTicks,
            final float xRot,
            final InteractionHand hand,
            final float attack,
            final ItemStack itemStack,
            final float inverseArmHeight,
            final PoseStack poses,
            final SubmitNodeCollector collector,
            final int lightCoords,
            final CallbackInfo ci) {
        if (!CombatCompanion.enabled(EnumCosmetic.ITEM_POSITIONS)
                && !CombatCompanion.enabled(EnumCosmetic.BLOCK_HIT)
                && !CombatCompanion.enabled(EnumCosmetic.BOW_ROD_EAT)) {
            return;
        }
        final AvatarRenderState avatar = playerState.avatarRenderState;
        if (avatar == null) {
            return;
        }
        final boolean mainHand = hand == InteractionHand.MAIN_HAND;
        poses.pushPose();
        final boolean rendered =
                LegacyHandPose.apply(
                        poses,
                        avatar.mainArm == HumanoidArm.RIGHT ? 1 : -1,
                        CombatCompanion.style17(),
                        LegacyHandPose.UseState.local(
                                avatar.isUsingItem, avatar.useItemHand, state.isScoping),
                        hand,
                        itemStack,
                        partialTicks,
                        attack,
                        inverseArmHeight,
                        mainHand ? state.mainHandUseDuration : state.offHandUseDuration,
                        state.useItemRemainingTicks);
        if (rendered) {
            (mainHand ? state.mainHandRenderState : state.offHandRenderState)
                    .submit(poses, collector, lightCoords, OverlayTexture.NO_OVERLAY, 0);
            ci.cancel();
        }
        poses.popPose();
    }
}
