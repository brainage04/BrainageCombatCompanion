package io.github.brainage04.brainage_combat_companion;

public enum EnumCosmetic {
    BLOCK_HIT("Block-Hit and Sword Blocking Pose"),
    COOLDOWN_HUD("Hide Attack Indicator and Empty-Bar Flash"),
    ITEM_POSITIONS("Item Positions and Swing"),
    ARMOUR_TINT("Armour Hurt Colour"),
    BOW_ROD_EAT("Bow, Rod and Eating Animations"),
    SNEAK("Snappy Sneak Camera and Body"),
    HURT_TILT("Legacy Camera Tilt and Bob"),
    SOUNDS("Legacy Attack and Rod Sounds"),
    PARTICLES("Legacy Critical and Enchantment-Hit Particles");

    public final String label;

    EnumCosmetic(final String label) {
        this.label = label;
    }
}
