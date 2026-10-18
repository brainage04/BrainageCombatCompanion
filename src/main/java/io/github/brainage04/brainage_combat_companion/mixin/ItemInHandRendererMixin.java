package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyHandPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
    @Shadow
    public abstract void renderItem(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack poses,
            SubmitNodeCollector collector,
            int light);

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void companion$legacyHands(
            AbstractClientPlayer player,
            float partial,
            float pitch,
            InteractionHand hand,
            float attack,
            ItemStack stack,
            float equip,
            PoseStack poses,
            SubmitNodeCollector collector,
            int light,
            CallbackInfo ci) {
        if (!CombatCompanion.enabled(Cosmetic.ITEM_POSITIONS)
                && !CombatCompanion.enabled(Cosmetic.BLOCK_HIT)
                && !CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)) return;
        poses.pushPose();
        boolean rendered = LegacyHandPose.apply(player, partial, hand, attack, stack, equip, poses);
        if (rendered) {
            renderItem(
                    player,
                    stack,
                    player.getMainArm() == HumanoidArm.RIGHT
                            ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                            : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    poses,
                    collector,
                    light);
            ci.cancel();
        }
        poses.popPose();
    }

    @ModifyExpressionValue(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
    private float companion$renderCharge(float original) {
        return CombatCompanion.enabled(Cosmetic.ITEM_POSITIONS) ? 1 : original;
    }

    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void companion$useEquip(InteractionHand hand, CallbackInfo ci) {
        LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        if (hand == InteractionHand.MAIN_HAND
                && player != null
                && CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)
                && LegacyHandPose.supported(player.getMainHandItem())) ci.cancel();
    }
}
