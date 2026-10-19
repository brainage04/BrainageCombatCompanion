package io.github.brainage04.brainage_combat_companion;

/** These switches never grant network or input capabilities. */
public enum Cosmetic {
    BLOCK_HIT("Block-hit and sword blocking pose"),
    COOLDOWN_HUD("Hide attack indicator and empty-bar flash"),
    ITEM_POSITIONS("Item positions and swing"),
    ARMOUR_TINT("Armour hurt colour"),
    BOW_ROD_EAT("Bow, rod and eating animations"),
    SNEAK("Snappy sneak camera and body"),
    HURT_TILT("Legacy camera tilt and bob"),
    SOUNDS("Legacy attack and rod sounds"),
    PARTICLES("Legacy critical and enchantment-hit particles");

    public final String label;

    Cosmetic(String label) {
        this.label = label;
    }
}
