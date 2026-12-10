package io.github.brainage04.brainage_combat_companion;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Client prediction uses the historical held-item enchantment contributions, not server damage. */
public final class LegacyAttack {
    private static final float SHARPNESS_BONUS_PER_LEVEL = 1.25F;
    private static final float KNOCKBACK_BONUS_PER_LEVEL = 0.5F;

    private LegacyAttack() {}

    public static float damageBonus(
            final ItemStack stack, final boolean living, final boolean style17) {
        return style17 && !living
                ? 0.0F
                : level(stack, Enchantments.SHARPNESS) * SHARPNESS_BONUS_PER_LEVEL;
    }

    public static float knockbackBonus(
            final ItemStack stack, final boolean living, final boolean style17) {
        return style17 && !living
                ? 0.0F
                : level(stack, Enchantments.KNOCKBACK) * KNOCKBACK_BONUS_PER_LEVEL;
    }

    private static int level(final ItemStack stack, final ResourceKey<Enchantment> key) {
        final var enchantments =
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.is(key)) {
                return enchantments.getLevel(enchantment);
            }
        }
        return 0;
    }
}
