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
    private LegacyAttack() {}

    public static float damageBonus(ItemStack stack, boolean living, boolean style17) {
        return style17 && !living ? 0.0F : level(stack, Enchantments.SHARPNESS) * 1.25F;
    }

    public static float knockbackBonus(ItemStack stack, boolean living, boolean style17) {
        return style17 && !living ? 0.0F : level(stack, Enchantments.KNOCKBACK) * 0.5F;
    }

    private static int level(ItemStack stack, ResourceKey<Enchantment> key) {
        var enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.is(key)) return enchantments.getLevel(enchantment);
        }
        return 0;
    }
}
