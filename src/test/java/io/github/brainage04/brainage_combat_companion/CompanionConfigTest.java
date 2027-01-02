package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class CompanionConfigTest {
    @TempDir private Path directory;

    @Test
    void anUnreadableFileTurnsEverythingOffAndIsNeverOverwritten() throws IOException {
        final Path file = this.directory.resolve("companion.properties");
        final byte[] broken =
                "SNEAK=true\ndownloadLegacySounds=true\nname=\\u00zz\n"
                        .getBytes(StandardCharsets.UTF_8);
        Files.write(file, broken);
        final CompanionConfig config = new CompanionConfig(file);

        config.load();
        config.toggle(EnumCosmetic.BLOCK_HIT);
        config.save();

        assertFalse(config.readable());
        assertFalse(config.enabled(EnumCosmetic.SNEAK));
        assertFalse(config.downloadLegacySounds());
        assertArrayEquals(broken, Files.readAllBytes(file));
    }

    @Test
    void aSavedCosmeticIsOnAfterLoading() {
        final Path file = this.directory.resolve("companion.properties");
        final CompanionConfig config = new CompanionConfig(file);
        config.load();
        config.toggle(EnumCosmetic.SNEAK);
        config.save();

        final CompanionConfig later = new CompanionConfig(file);
        later.load();

        assertTrue(later.readable());
        assertTrue(later.enabled(EnumCosmetic.SNEAK));
    }

    @Test
    void loadingDefaultsBooleansAndSettingsMissingFromTheFile() throws IOException {
        final Path file = this.directory.resolve("companion.properties");
        Files.writeString(file, "SOUNDS=TRUE\ndownloadLegacySounds=true\n", StandardCharsets.UTF_8);
        final CompanionConfig config = new CompanionConfig(file);
        config.load();

        assertTrue(config.enabled(EnumCosmetic.SOUNDS));
        assertTrue(config.downloadLegacySounds());

        Files.writeString(file, "SNEAK=not-a-boolean\n", StandardCharsets.UTF_8);
        config.load();

        assertTrue(config.readable());
        assertFalse(config.enabled(EnumCosmetic.SOUNDS));
        assertFalse(config.downloadLegacySounds());
        assertFalse(config.enabled(EnumCosmetic.SNEAK));
    }

    @Test
    void unreadableOrMissingReloadCannotKeepDownloadConsent() throws IOException {
        final Path file = this.directory.resolve("settings.properties");
        final CompanionConfig config = new CompanionConfig(file);
        config.setDownloadLegacySounds(true);
        config.load();
        assertFalse(config.downloadLegacySounds());
        assertTrue(config.readable());

        config.setDownloadLegacySounds(true);
        final byte[] malformedUtf8 = {(byte) 0xc3, (byte) 0x28};
        Files.write(file, malformedUtf8);
        config.load();
        assertFalse(config.downloadLegacySounds());
        assertFalse(config.readable());
        config.save();
        assertArrayEquals(malformedUtf8, Files.readAllBytes(file));
    }

    @Test
    void aDirectoryIsNotAMissingConfig() {
        final CompanionConfig config = new CompanionConfig(this.directory);
        config.load();
        assertFalse(config.readable());
    }

    @Test
    void aRepairedFileLoadsReadableAgain() throws IOException {
        final Path file = this.directory.resolve("companion.properties");
        Files.writeString(file, "SNEAK=true\nname=\\u00zz\n", StandardCharsets.UTF_8);
        final CompanionConfig config = new CompanionConfig(file);
        config.load();
        assertFalse(config.readable());
        assertFalse(config.enabled(EnumCosmetic.SNEAK));

        Files.writeString(file, "SNEAK=true\n", StandardCharsets.UTF_8);
        config.load();

        assertTrue(config.readable());
        assertTrue(config.enabled(EnumCosmetic.SNEAK));
    }
}
