package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

final class CompanionKeys {
    static final String SETTINGS_MAPPING = "key.brainage_combat_companion.settings";

    static final Identifier SETTINGS_CATEGORY =
            Identifier.fromNamespaceAndPath("brainage_combat_companion", "settings");

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(SETTINGS_CATEGORY);

    private CompanionKeys() {}

    static KeyMapping settingsMapping() {
        return new KeyMapping(SETTINGS_MAPPING, InputConstants.UNKNOWN.getValue(), CATEGORY);
    }

    static List<KeyMapping> mappings() {
        return List.of(settingsMapping());
    }
}
