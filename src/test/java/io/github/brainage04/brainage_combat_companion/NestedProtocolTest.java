package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class NestedProtocolTest {
    @TempDir Path directory;

    @Test
    void fourthVersionComponentAffectsBothBounds() throws Exception {
        final Path jar = this.archive("2.1.0.1", ">=2.1.0 <2.1.0.2", false);
        NestedProtocol.verify(jar, "2.1.0.1");
        final Path tooOld = this.archive("2.1.0.1", ">=2.1.0.2 <3", false);
        final var failure =
                assertThrows(
                        IllegalStateException.class,
                        () -> NestedProtocol.verify(tooOld, "2.1.0.1"));
        assertTrue(failure.getMessage().contains(">=2.1.0.2"));
    }

    @Test
    void compatibleButUnexpectedArtifactStillFails() throws IOException {
        final Path jar = this.archive("2.1.1", ">=2.1.0 <3", false);
        assertThrows(IllegalStateException.class, () -> NestedProtocol.verify(jar, "2.1.0"));
    }

    @Test
    void duplicateProtocolIsNotHiddenByACompatibleVersion() throws IOException {
        final Path jar = this.archive("2.1.0", ">=2.1.0 <3", true);
        assertThrows(IllegalStateException.class, () -> NestedProtocol.verify(jar, "2.1.0"));
    }

    private Path archive(final String version, final String range, final boolean duplicate)
            throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream inner = new ZipOutputStream(bytes)) {
            inner.putNextEntry(new ZipEntry("fabric.mod.json"));
            inner.write(
                    ("{\"id\":\"brainage_combat_protocol\",\"version\":\"" + version + "\"}")
                            .getBytes(StandardCharsets.UTF_8));
        }
        final Path path = this.directory.resolve("companion.jar");
        try (ZipOutputStream outer = new ZipOutputStream(Files.newOutputStream(path))) {
            outer.putNextEntry(new ZipEntry("fabric.mod.json"));
            final String extra = duplicate ? ", {\"file\":\"copy.jar\"}" : "";
            outer.write(
                    """
                    {"depends":{"brainage_combat_protocol":"%s"},"jars":[{"file":"protocol.jar"}%s]}
                    """
                            .formatted(range, extra)
                            .getBytes(StandardCharsets.UTF_8));
            outer.putNextEntry(new ZipEntry("protocol.jar"));
            bytes.writeTo(outer);
            if (duplicate) {
                outer.putNextEntry(new ZipEntry("copy.jar"));
                bytes.writeTo(outer);
            }
        }
        return path;
    }
}
