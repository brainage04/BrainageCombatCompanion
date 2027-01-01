package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacySoundAssetsTest {
    @TempDir Path directory;

    @Test
    void cacheRequiresBothOfficialSizeAndDigest() throws IOException {
        final Path file = this.directory.resolve("sample.ogg");
        final String expected = "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d";
        assertFalse(LegacySoundAssets.matches(file, expected, 5));
        Files.writeString(file, "hello", StandardCharsets.UTF_8);
        assertTrue(LegacySoundAssets.matches(file, expected, 5));
        assertFalse(LegacySoundAssets.matches(file, expected, 4));
        Files.writeString(file, "jello", StandardCharsets.UTF_8);
        assertFalse(LegacySoundAssets.matches(file, expected, 5));
    }

    @Test
    void offlineIdentityDoesNotDownloadOrTrustACorruptIndex() throws IOException {
        assertFalse(LegacySoundAssets.prepare(this.directory, false));
        final Path index = this.directory.resolve("1.8.json");
        Files.write(index, new byte[78494]);
        assertFalse(LegacySoundAssets.prepare(this.directory, false));
        assertEquals(78494, Files.size(index));
        assertEquals(1, this.directory.toFile().list().length);
    }
}
