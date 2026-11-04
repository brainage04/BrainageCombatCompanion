package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * The key mappings the companion adds to Controls.
 *
 * <p>They live outside {@link CombatCompanion} so a unit test can build the real mappings without a
 * client. Vanilla renders a mapping with {@code Component.translatable(mapping.getName())} and its
 * category with {@code category.label()}, which in 26.3 asks for {@code
 * key.category.<namespace>.<path>}; both strings are translation keys that need an entry in every
 * language file the mod ships.
 */
final class CompanionKeys {
    static final String SETTINGS_MAPPING = "key.brainage_combat_companion.settings";

    static final Identifier SETTINGS_CATEGORY =
            Identifier.fromNamespaceAndPath("brainage_combat_companion", "settings");

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(SETTINGS_CATEGORY);

    private CompanionKeys() {}

    /** The mapping that opens the companion's settings screen, unbound until the player sets it. */
    static KeyMapping settingsMapping() {
        return new KeyMapping(SETTINGS_MAPPING, InputConstants.UNKNOWN.getValue(), CATEGORY);
    }

    /** Every mapping the companion registers, for the translation coverage test. */
    static List<KeyMapping> mappings() {
        return List.of(settingsMapping());
    }
}
