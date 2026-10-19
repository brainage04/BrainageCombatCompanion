package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;

/** Original render-only legacy presets. No player, inventory, timer or packet state is written. */
public final class LegacyHandPose {
    private LegacyHandPose() {}

    public static boolean supported(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (path.startsWith("netherite_") || path.startsWith("copper_") || path.endsWith("_spear"))
            return false;
        return stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES)
                || stack.is(Items.BOW)
                || stack.is(Items.FISHING_ROD)
                || stack.has(DataComponents.CONSUMABLE)
                || stack.getItem() instanceof BlockItem;
    }

    public static boolean apply(
            AbstractClientPlayer player,
            float partial,
            InteractionHand hand,
            float swing,
            ItemStack item,
            float equip,
            PoseStack pose) {
        if (item.isEmpty()
                || hand != InteractionHand.MAIN_HAND
                || !supported(item)
                || player.isScoping()) return false;
        boolean positions = CombatCompanion.enabled(Cosmetic.ITEM_POSITIONS);
        boolean usePoses = CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT);
        boolean sword = item.is(ItemTags.SWORDS);
        boolean blockFeature = sword && CombatCompanion.enabled(Cosmetic.BLOCK_HIT);
        boolean using = player.isUsingItem() && player.getUsedItemHand() == hand;
        boolean fakeBlock =
                blockFeature
                        && !using
                        && Minecraft.getInstance().gui.screen() == null
                        && Minecraft.getInstance().options.keyUse.isDown();
        ItemUseAnimation use = using ? item.getUseAnimation() : ItemUseAnimation.NONE;
        boolean blocking = sword && (use == ItemUseAnimation.BLOCK || fakeBlock) && blockFeature;
        boolean animatedUse =
                using
                        && usePoses
                        && (use == ItemUseAnimation.BOW
                                || use == ItemUseAnimation.EAT
                                || use == ItemUseAnimation.DRINK);
        if (!positions && !blocking && !animatedUse) return false;
        if (using && !blocking && !animatedUse) return false;
        boolean old = CombatCompanion.style17();
        int sign = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(sign * 0.56F, (old ? -0.50F : -0.52F) - equip * 0.6F, -0.72F);
        if (positions && old) {
            pose.translate(sign * -0.04F, 0.02F, 0.04F);
            pose.scale(1.08F, 1.08F, 1.08F);
        }
        float visualSwing = Math.max(swing, CombatCompanion.SWING.progress(partial));
        if (blocking) {
            // The blocking transform remains active throughout a separate visual swing.
            arc(pose, sign, visualSwing, old ? 0.65F : 0.35F);
            pose.translate(sign * -0.14F, 0.08F, 0.14F);
            pose.mulPose(Axis.XP.rotationDegrees(-102.25F));
            pose.mulPose(Axis.YP.rotationDegrees(sign * (old ? 8 : 13.365F)));
            pose.mulPose(Axis.ZP.rotationDegrees(sign * (old ? 72 : 78.05F)));
        } else if (animatedUse && use == ItemUseAnimation.BOW) {
            float ticks = item.getUseDuration(player) - player.getUseItemRemainingTicks() + partial;
            float draw = Mth.clamp(ticks / 20.0F, 0, 1);
            pose.translate(sign * (old ? -0.32F : -0.28F), 0.18F, 0.16F + draw * 0.04F);
            pose.mulPose(Axis.XP.rotationDegrees(old ? -16 : -14));
            pose.mulPose(Axis.YP.rotationDegrees(sign * (old ? -12 : -10)));
            pose.mulPose(Axis.ZP.rotationDegrees(sign * (old ? -16 : -10)));
            pose.scale(1, 1, 1 + 0.2F * draw);
            arc(pose, sign, visualSwing, 0.3F);
        } else if (animatedUse) {
            float left = player.getUseItemRemainingTicks() - partial;
            float amount =
                    1 - (float) Math.pow(Mth.clamp(left / item.getUseDuration(player), 0, 1), 27);
            pose.translate(
                    sign * amount * 0.6F,
                    -amount * 0.5F + Math.abs(Math.sin(left * Math.PI / 4)) * 0.08F,
                    0);
            pose.mulPose(Axis.YP.rotationDegrees(sign * amount * (old ? 85 : 90)));
            pose.mulPose(Axis.XP.rotationDegrees(amount * 10));
            pose.mulPose(Axis.ZP.rotationDegrees(sign * amount * (old ? 25 : 30)));
            arc(pose, sign, visualSwing, 0.25F);
        } else {
            if (item.is(Items.FISHING_ROD) && usePoses) {
                pose.translate(sign * (old ? 0.08F : 0.03F), old ? 0.08F : 0.02F, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(sign * (old ? -18 : -5)));
            } else if (sword && old) {
                pose.mulPose(Axis.ZP.rotationDegrees(sign * -8));
            }
            arc(pose, sign, visualSwing, 1);
        }
        return true;
    }

    private static void arc(PoseStack pose, int sign, float progress, float strength) {
        float bounded = Mth.clamp(progress, 0, 1);
        float rootPhase = Mth.sqrt(bounded) * (float) Math.PI;
        float peak = Mth.sin(rootPhase);
        pose.translate(
                sign * -0.4F * peak * strength,
                0.2F * Mth.sin(rootPhase * 2.0F) * strength,
                -0.2F * Mth.sin(bounded * (float) Math.PI) * strength);
        pose.mulPose(
                Axis.YP.rotationDegrees(
                        sign * -20 * Mth.sin(bounded * bounded * (float) Math.PI) * strength));
        pose.mulPose(Axis.ZP.rotationDegrees(sign * -20 * peak * strength));
        pose.mulPose(Axis.XP.rotationDegrees(-80 * peak * strength));
    }
}
