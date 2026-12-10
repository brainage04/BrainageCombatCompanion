package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/**
 * Vanilla renders a key mapping with {@code Component.translatable(mapping.getName())} and its
 * category with {@code category.label()}, which in 26.3 asks the language file for {@code
 * key.category.<namespace>.<path>}. A key without an entry is shown to the player as the raw key
 * string, which is what the Controls screen did for the companion's category.
 */
final class TranslationKeysTest {
    @Test
    void everyRegisteredAndRenderedKeyHasAnEnglishEntry() throws IOException {
        final Map<String, String> english = englishEntries();
        final Map<String, String> missing = new TreeMap<>();
        usedKeys()
                .forEach(
                        (key, source) -> {
                            final String value = english.get(key);
                            if (value == null) {
                                missing.put(key, source + ": no entry");
                            } else if (value.isBlank()) {
                                missing.put(key, source + ": blank entry");
                            }
                        });
        assertTrue(missing.isEmpty(), "en_us.json is missing: " + missing);
    }

    @Test
    void englishFileHasNoKeysTheCompanionNeverAsksFor() throws IOException {
        final Map<String, String> used = usedKeys();
        final Map<String, String> unused = new TreeMap<>();
        englishEntries()
                .keySet()
                .forEach(
                        key -> {
                            if (!used.containsKey(key)) {
                                unused.put(key, "stale or misspelled");
                            }
                        });
        assertTrue(unused.isEmpty(), "en_us.json carries: " + unused);
    }

    /** Every translation key the companion registers or renders, with where it comes from. */
    private static Map<String, String> usedKeys() {
        final Map<String, String> used = new TreeMap<>();
        for (KeyMapping mapping : CompanionKeys.mappings()) {
            used.put(mapping.getName(), "key mapping");
            used.put(translationKey(mapping.getCategory().label()), "key category");
        }
        for (Component text : CompanionScreen.renderedText()) {
            final String key = translationKey(text);
            if (key != null) {
                used.putIfAbsent(key, "screen text");
            }
        }
        return used;
    }

    private static Map<String, String> englishEntries() throws IOException {
        final String resource = "/assets/brainage_combat_companion/lang/en_us.json";
        final InputStream stream = TranslationKeysTest.class.getResourceAsStream(resource);
        assertNotNull(stream, "Missing " + resource);
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            final Map<String, String> entries =
                    new Gson()
                            .fromJson(
                                    reader,
                                    new TypeToken<LinkedHashMap<String, String>>() {}.getType());
            assertNotNull(entries, "Empty " + resource);
            return entries;
        }
    }

    /** The key a component asks the language file for, or {@code null} for literal text. */
    private static String translationKey(final Component component) {
        if (!(component.getContents() instanceof TranslatableContents contents)) {
            return null;
        }
        try {
            final Field key = TranslatableContents.class.getDeclaredField("key");
            key.setAccessible(true);
            return (String) key.get(contents);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot read the translation key of " + component, exception);
        }
    }
}
