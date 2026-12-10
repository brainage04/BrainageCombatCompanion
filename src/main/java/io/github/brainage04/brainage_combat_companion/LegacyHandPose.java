package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * Historical first-person transformations. No player, inventory, timer or packet state is written.
 */
public final class LegacyHandPose {
    private static final float EAT_BOB_PERIOD = 4.0F;
    private static final float EAT_BOB_AMPLITUDE = 0.1F;
    private static final double EAT_BOB_CUTOFF_17 = 0.2D;
    private static final float EAT_BOB_CUTOFF_18 = 0.8F;
    private static final double EAT_EASE_EXPONENT = 27.0D;
    private static final float EAT_TRANSLATE_X = 0.6F;
    private static final float EAT_TRANSLATE_Y = -0.5F;
    private static final int EAT_ROTATE_Y_DEGREES = 90;
    private static final int EAT_ROTATE_X_DEGREES = 10;
    private static final int EAT_ROTATE_Z_DEGREES = 30;
    private static final float BASE_HAND_X = 0.56F;
    private static final float BASE_HAND_Y = -0.52F;
    private static final float EQUIP_DROP_Y = 0.6F;
    private static final float BASE_HAND_Z = -0.71999997F;
    private static final int BASE_HAND_YAW_DEGREES = 45;
    private static final float BASE_HAND_SCALE = 0.4F;
    private static final float BLOCK_TRANSLATE_X = -0.5F;
    private static final float BLOCK_TRANSLATE_Y = 0.2F;
    private static final int BLOCK_ROTATE_Y_INITIAL_DEGREES = 30;
    private static final int BLOCK_ROTATE_X_DEGREES = -80;
    private static final int BLOCK_ROTATE_Y_FINAL_DEGREES = 60;
    private static final int BOW_ROTATE_Z_DEGREES = -18;
    private static final int BOW_ROTATE_Y_DEGREES = -12;
    private static final int BOW_ROTATE_X_DEGREES = -8;
    private static final float BOW_TRANSLATE_X = -0.9F;
    private static final float BOW_TRANSLATE_Y = 0.2F;
    private static final int BOW_DRAW_CURVE_DIVISOR = 3;
    private static final float BOW_SHAKE_THRESHOLD = 0.1F;
    private static final float BOW_SHAKE_FREQUENCY = 1.3F;
    private static final float BOW_SHAKE_AMPLITUDE = 0.01F;
    private static final float BOW_PULLBACK_Z = 0.1F;
    private static final int BOW_17_UNROTATE_Z_DEGREES = 335;
    private static final int BOW_17_UNROTATE_Y_DEGREES = 50;
    private static final float BOW_17_PIVOT_Y = 0.5F;
    private static final float BOW_STRETCH_Z = 0.2F;
    private static final float SWING_TRANSLATE_X = -0.4F;
    private static final float SWING_TRANSLATE_Y = 0.2F;
    private static final float SWING_TRANSLATE_Z = -0.2F;
    private static final int ATTACK_ROTATE_Y_DEGREES = -20;
    private static final int ATTACK_ROTATE_Z_DEGREES = -20;
    private static final int ATTACK_ROTATE_X_DEGREES = -80;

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
        public static UseState local(
                final boolean using, final InteractionHand usedHand, final boolean scoping) {
            final Minecraft client = Minecraft.getInstance();
            return new UseState(
                    using,
                    usedHand,
                    scoping,
                    true,
                    client.gui.screen() != null,
                    client.options.keyUse.isDown());
        }

        public static UseState of(final AbstractClientPlayer player) {
            final Minecraft client = Minecraft.getInstance();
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
    public static boolean supported(final ItemStack stack) {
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
            final AbstractClientPlayer player, final InteractionHand hand, final ItemStack item) {
        return action(UseState.of(player), hand, item) != null;
    }

    /** The historical animation this hand's item gets, or {@code null} for the modern one. */
    static @Nullable ItemUseAnimation action(
            final UseState use, final InteractionHand hand, final ItemStack item) {
        if (item.isEmpty()
                || hand != InteractionHand.MAIN_HAND
                || !supported(item)
                || use.scoping()) {
            return null;
        }
        final boolean using = use.using() && use.usedHand() == hand;
        final ItemUseAnimation animation = using ? item.getUseAnimation() : ItemUseAnimation.NONE;
        if (item.is(ItemTags.SWORDS) && CombatCompanion.enabled(EnumCosmetic.BLOCK_HIT)) {
            if (animation == ItemUseAnimation.BLOCK || fakeBlock(use, using)) {
                return ItemUseAnimation.BLOCK;
            }
        }
        if (using) {
            return CombatCompanion.enabled(EnumCosmetic.BOW_ROD_EAT)
                            && (animation == ItemUseAnimation.BOW
                                    || animation == ItemUseAnimation.EAT
                                    || animation == ItemUseAnimation.DRINK)
                    ? animation
                    : null;
        }
        return CombatCompanion.enabled(EnumCosmetic.ITEM_POSITIONS) ? ItemUseAnimation.NONE : null;
    }

    /**
     * Whether the held use key stands in for a block pose. Only the local player's own hand may do
     * this: another player's sword must not follow this client's input.
     */
    static boolean fakeBlock(final UseState use, final boolean using) {
        return !using && use.localPlayer() && !use.screenOpen() && use.useKeyDown();
    }

    /**
     * Applies the historical transform for one first-person hand and reports whether it did, so the
     * caller skips the modern submission.
     */
    public static boolean apply(
            final PoseStack pose,
            final int sign,
            final boolean style17,
            final UseState use,
            final InteractionHand hand,
            final ItemStack item,
            final float partial,
            final float swing,
            final float equip,
            final float duration,
            final float remainingTicks) {
        final ItemUseAnimation animation = action(use, hand, item);
        if (animation == null) {
            return false;
        }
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
            final PoseStack pose,
            final int sign,
            final boolean old,
            final float equip,
            final float swing,
            final ItemUseAnimation use,
            final float remaining,
            final float duration) {
        if (use == ItemUseAnimation.NONE) {
            swingTranslation(pose, sign, swing);
        }
        if (use == ItemUseAnimation.EAT || use == ItemUseAnimation.DRINK) {
            final float ratio = remaining / duration;
            float bob =
                    Math.abs(
                            Mth.cos(remaining / EAT_BOB_PERIOD * (float) Math.PI)
                                    * EAT_BOB_AMPLITUDE);
            if (old ? 1.0F - ratio <= EAT_BOB_CUTOFF_17 : ratio >= EAT_BOB_CUTOFF_18) {
                bob = 0;
            }
            pose.translate(0, bob, 0);
            float power;
            if (old) {
                power = ratio * ratio * ratio;
                power = power * power * power;
                power = power * power * power;
            } else {
                power = (float) Math.pow(ratio, EAT_EASE_EXPONENT);
            }
            final float amount = 1.0F - power;
            pose.translate(sign * amount * EAT_TRANSLATE_X, amount * EAT_TRANSLATE_Y, 0);
            rotateY(pose, sign * amount * EAT_ROTATE_Y_DEGREES);
            rotateX(pose, amount * EAT_ROTATE_X_DEGREES);
            rotateZ(pose, sign * amount * EAT_ROTATE_Z_DEGREES);
        }
        pose.translate(sign * BASE_HAND_X, BASE_HAND_Y - equip * EQUIP_DROP_Y, BASE_HAND_Z);
        rotateY(pose, sign * BASE_HAND_YAW_DEGREES);
        attackRotation(pose, sign, old || use == ItemUseAnimation.NONE ? swing : 0);
        pose.scale(BASE_HAND_SCALE, BASE_HAND_SCALE, BASE_HAND_SCALE);
        if (use == ItemUseAnimation.BLOCK) {
            pose.translate(sign * BLOCK_TRANSLATE_X, BLOCK_TRANSLATE_Y, 0);
            rotateY(pose, sign * BLOCK_ROTATE_Y_INITIAL_DEGREES);
            rotateX(pose, BLOCK_ROTATE_X_DEGREES);
            rotateY(pose, sign * BLOCK_ROTATE_Y_FINAL_DEGREES);
        } else if (use == ItemUseAnimation.BOW) {
            rotateZ(pose, sign * BOW_ROTATE_Z_DEGREES);
            rotateY(pose, sign * BOW_ROTATE_Y_DEGREES);
            rotateX(pose, BOW_ROTATE_X_DEGREES);
            pose.translate(sign * BOW_TRANSLATE_X, BOW_TRANSLATE_Y, 0);
            final float ticks = duration - remaining;
            float draw = ticks / BowItem.MAX_DRAW_DURATION;
            draw = Math.min(1, (draw * draw + draw * 2) / BOW_DRAW_CURVE_DIVISOR);
            if (draw > BOW_SHAKE_THRESHOLD) {
                pose.translate(
                        0,
                        Mth.sin((ticks - BOW_SHAKE_THRESHOLD) * BOW_SHAKE_FREQUENCY)
                                * BOW_SHAKE_AMPLITUDE
                                * (draw - BOW_SHAKE_THRESHOLD),
                        0);
            }
            pose.translate(0, 0, draw * BOW_PULLBACK_Z);
            if (old) {
                rotateZ(pose, sign * -BOW_17_UNROTATE_Z_DEGREES);
                rotateY(pose, sign * -BOW_17_UNROTATE_Y_DEGREES);
                pose.translate(0, BOW_17_PIVOT_Y, 0);
            }
            pose.scale(1, 1, 1 + draw * BOW_STRETCH_Z);
            if (old) {
                pose.translate(0, -BOW_17_PIVOT_Y, 0);
                rotateY(pose, sign * BOW_17_UNROTATE_Y_DEGREES);
                rotateZ(pose, sign * BOW_17_UNROTATE_Z_DEGREES);
            }
        }
    }

    private static void swingTranslation(final PoseStack pose, final int sign, final float swing) {
        final float rootPhase = Mth.sqrt(swing) * (float) Math.PI;
        pose.translate(
                sign * SWING_TRANSLATE_X * Mth.sin(rootPhase),
                SWING_TRANSLATE_Y * Mth.sin(rootPhase * 2),
                SWING_TRANSLATE_Z * Mth.sin(swing * (float) Math.PI));
    }

    private static void attackRotation(final PoseStack pose, final int sign, final float swing) {
        final float root = Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
        rotateY(pose, sign * ATTACK_ROTATE_Y_DEGREES * Mth.sin(swing * swing * (float) Math.PI));
        rotateZ(pose, sign * ATTACK_ROTATE_Z_DEGREES * root);
        rotateX(pose, ATTACK_ROTATE_X_DEGREES * root);
    }

    private static void rotateX(final PoseStack pose, final float degrees) {
        pose.rotate(ROTATION.get().rotationX(degrees * Mth.DEG_TO_RAD));
    }

    private static void rotateY(final PoseStack pose, final float degrees) {
        pose.rotate(ROTATION.get().rotationY(degrees * Mth.DEG_TO_RAD));
    }

    private static void rotateZ(final PoseStack pose, final float degrees) {
        pose.rotate(ROTATION.get().rotationZ(degrees * Mth.DEG_TO_RAD));
    }
}
