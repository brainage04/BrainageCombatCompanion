package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Historical first-person transformations. No player, inventory, timer or packet state is written.
 */
public final class LegacyHandPose {
    private static final ThreadLocal<Quaternionf> ROTATION =
            ThreadLocal.withInitial(Quaternionf::new);

    private LegacyHandPose() {}

    /**
     * The player state the historical animation reads. The held-use key fakes a block pose only for
     * the local player's own hand: another player's sword must not follow this client's input.
     */
    public record UseState(
            boolean using,
            InteractionHand usedHand,
            boolean scoping,
            boolean localPlayer,
            boolean screenOpen,
            boolean useKeyDown) {
        /** The state of the local player's own first-person hands in a render-state pass. */
        public static UseState local(boolean using, InteractionHand usedHand, boolean scoping) {
            Minecraft client = Minecraft.getInstance();
            return new UseState(
                    using,
                    usedHand,
                    scoping,
                    true,
                    client.gui.screen() != null,
                    client.options.keyUse.isDown());
        }

        public static UseState of(AbstractClientPlayer player) {
            Minecraft client = Minecraft.getInstance();
            return new UseState(
                    player.isUsingItem(),
                    player.getUsedItemHand(),
                    player.isScoping(),
                    player == client.player,
                    client.gui.screen() != null,
                    client.options.keyUse.isDown());
        }
    }

    /**
     * Items that take the historical first-person transform. Weapons added after 1.8 (copper and
     * netherite tools, the mace and spears) take it as well, so a 1.7 or 1.8 match holds them the
     * way it holds an iron sword. The trident's in-hand model is a 3D special model with no flat
     * 1.7 counterpart, so it keeps the modern pose.
     */
    public static boolean supported(ItemStack stack) {
        return stack.is(ItemTags.SWORDS)
                || stack.is(ItemTags.AXES)
                || stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES)
                || stack.is(ItemTags.SPEARS)
                || stack.is(Items.MACE)
                || stack.is(Items.BOW)
                || stack.is(Items.FISHING_ROD)
                || stack.has(DataComponents.CONSUMABLE)
                || stack.getItem() instanceof BlockItem;
    }

    public static boolean applies(
            AbstractClientPlayer player, InteractionHand hand, ItemStack item) {
        return action(UseState.of(player), hand, item) != null;
    }

    /** The historical animation this hand's item gets, or {@code null} for the modern one. */
    static @Nullable ItemUseAnimation action(UseState use, InteractionHand hand, ItemStack item) {
        if (item.isEmpty()
                || hand != InteractionHand.MAIN_HAND
                || !supported(item)
                || use.scoping()) return null;
        boolean using = use.using() && use.usedHand() == hand;
        ItemUseAnimation animation = using ? item.getUseAnimation() : ItemUseAnimation.NONE;
        if (item.is(ItemTags.SWORDS) && CombatCompanion.enabled(Cosmetic.BLOCK_HIT)) {
            if (animation == ItemUseAnimation.BLOCK || fakeBlock(use, using))
                return ItemUseAnimation.BLOCK;
        }
        if (using) {
            return CombatCompanion.enabled(Cosmetic.BOW_ROD_EAT)
                            && (animation == ItemUseAnimation.BOW
                                    || animation == ItemUseAnimation.EAT
                                    || animation == ItemUseAnimation.DRINK)
                    ? animation
                    : null;
        }
        return CombatCompanion.enabled(Cosmetic.ITEM_POSITIONS) ? ItemUseAnimation.NONE : null;
    }

    /**
     * Whether the held use key stands in for a block pose. Only the local player's own hand may do
     * this: another player's sword must not follow this client's input.
     */
    static boolean fakeBlock(UseState use, boolean using) {
        return !using && use.localPlayer() && !use.screenOpen() && use.useKeyDown();
    }

    /**
     * Applies the historical transform for one first-person hand and reports whether it did, so the
     * caller skips the modern submission.
     */
    public static boolean apply(
            PoseStack pose,
            int sign,
            boolean style17,
            UseState use,
            InteractionHand hand,
            ItemStack item,
            float partial,
            float swing,
            float equip,
            float duration,
            float remainingTicks) {
        ItemUseAnimation animation = action(use, hand, item);
        if (animation == null) return false;
        transform(
                pose,
                sign,
                style17,
                equip,
                swing,
                animation,
                remainingTicks - partial + 1.0F,
                duration);
        return true;
    }

    static void transform(
            PoseStack pose,
            int sign,
            boolean old,
            float equip,
            float swing,
            ItemUseAnimation use,
            float remaining,
            float duration) {
        if (use == ItemUseAnimation.NONE) swingTranslation(pose, sign, swing);
        if (use == ItemUseAnimation.EAT || use == ItemUseAnimation.DRINK) {
            float ratio = remaining / duration;
            float bob = Math.abs(Mth.cos(remaining / 4.0F * (float) Math.PI) * 0.1F);
            if (old ? 1.0F - ratio <= 0.2D : ratio >= 0.8F) bob = 0;
            pose.translate(0, bob, 0);
            float power;
            if (old) {
                power = ratio * ratio * ratio;
                power = power * power * power;
                power = power * power * power;
            } else {
                power = (float) Math.pow(ratio, 27.0D);
            }
            float amount = 1.0F - power;
            pose.translate(sign * amount * 0.6F, amount * -0.5F, 0);
            rotateY(pose, sign * amount * 90);
            rotateX(pose, amount * 10);
            rotateZ(pose, sign * amount * 30);
        }
        pose.translate(sign * 0.56F, -0.52F - equip * 0.6F, -0.71999997F);
        rotateY(pose, sign * 45);
        attackRotation(pose, sign, old || use == ItemUseAnimation.NONE ? swing : 0);
        pose.scale(0.4F, 0.4F, 0.4F);
        if (use == ItemUseAnimation.BLOCK) {
            pose.translate(sign * -0.5F, 0.2F, 0);
            rotateY(pose, sign * 30);
            rotateX(pose, -80);
            rotateY(pose, sign * 60);
        } else if (use == ItemUseAnimation.BOW) {
            rotateZ(pose, sign * -18);
            rotateY(pose, sign * -12);
            rotateX(pose, -8);
            pose.translate(sign * -0.9F, 0.2F, 0);
            float ticks = duration - remaining;
            float draw = ticks / 20;
            draw = Math.min(1, (draw * draw + draw * 2) / 3);
            if (draw > 0.1F) {
                pose.translate(0, Mth.sin((ticks - 0.1F) * 1.3F) * 0.01F * (draw - 0.1F), 0);
            }
            pose.translate(0, 0, draw * 0.1F);
            if (old) {
                rotateZ(pose, sign * -335);
                rotateY(pose, sign * -50);
                pose.translate(0, 0.5F, 0);
            }
            pose.scale(1, 1, 1 + draw * 0.2F);
            if (old) {
                pose.translate(0, -0.5F, 0);
                rotateY(pose, sign * 50);
                rotateZ(pose, sign * 335);
            }
        }
    }

    private static void swingTranslation(PoseStack pose, int sign, float swing) {
        float rootPhase = Mth.sqrt(swing) * (float) Math.PI;
        pose.translate(
                sign * -0.4F * Mth.sin(rootPhase),
                0.2F * Mth.sin(rootPhase * 2),
                -0.2F * Mth.sin(swing * (float) Math.PI));
    }

    private static void attackRotation(PoseStack pose, int sign, float swing) {
        float root = Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
        rotateY(pose, sign * -20 * Mth.sin(swing * swing * (float) Math.PI));
        rotateZ(pose, sign * -20 * root);
        rotateX(pose, -80 * root);
    }

    private static void rotateX(PoseStack pose, float degrees) {
        pose.rotate(ROTATION.get().rotationX(degrees * Mth.DEG_TO_RAD));
    }

    private static void rotateY(PoseStack pose, float degrees) {
        pose.rotate(ROTATION.get().rotationY(degrees * Mth.DEG_TO_RAD));
    }

    private static void rotateZ(PoseStack pose, float degrees) {
        pose.rotate(ROTATION.get().rotationZ(degrees * Mth.DEG_TO_RAD));
    }
}
