package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

/** Release jar check run by verifyNestedProtocol. Not shipped in the mod. */
final class NestedProtocol {
    private static final String ID = "brainage_combat_protocol";
    private static final String METADATA = "fabric.mod.json";

    public static void main(final String[] args) throws IOException, VersionParsingException {
        verify(Path.of(args[0]), args[1]);
    }

    static void verify(final Path jar, final String expected)
            throws IOException, VersionParsingException {
        try (ZipFile archive = new ZipFile(jar.toFile())) {
            final JsonObject parent;
            try (InputStream input = open(archive, METADATA)) {
                parent = metadata(input);
            }
            final JsonObject dependencies = parent.getAsJsonObject("depends");
            if (dependencies == null || !dependencies.has(ID)) {
                throw new IllegalStateException("Missing dependency on " + ID);
            }
            final String range = dependencies.get(ID).getAsString();
            if (range.isBlank()) {
                throw new IllegalStateException("Empty dependency range for " + ID);
            }
            String version = null;
            if (parent.has("jars")) {
                for (JsonElement entry : parent.getAsJsonArray("jars")) {
                    final String path = entry.getAsJsonObject().get("file").getAsString();
                    final JsonObject child = childMetadata(archive, path);
                    if (!ID.equals(child.get("id").getAsString())) {
                        continue;
                    }
                    if (version != null) {
                        throw new IllegalStateException("Multiple nested copies of " + ID);
                    }
                    version = child.get("version").getAsString();
                }
            }
            if (!expected.equals(version)) {
                throw new IllegalStateException(
                        "Expected nested " + ID + " " + expected + ", found " + version);
            }
            if (!VersionPredicate.parse(range).test(Version.parse(version))) {
                throw new IllegalStateException(
                        "Nested protocol " + version + " does not satisfy " + range);
            }
            System.out.println("Nested protocol " + version + " satisfies " + range);
        }
    }

    private static InputStream open(final ZipFile archive, final String path) throws IOException {
        final ZipEntry entry = archive.getEntry(path);
        if (entry == null) {
            throw new IOException("Missing " + path + " in " + archive.getName());
        }
        return archive.getInputStream(entry);
    }

    private static JsonObject childMetadata(final ZipFile archive, final String path)
            throws IOException {
        try (ZipInputStream child = new ZipInputStream(open(archive, path))) {
            for (ZipEntry entry; (entry = child.getNextEntry()) != null; ) {
                if (METADATA.equals(entry.getName())) {
                    return metadata(child);
                }
            }
        }
        throw new IOException("Missing " + METADATA + " in " + path);
    }

    private static JsonObject metadata(final InputStream input) {
        return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                .getAsJsonObject();
    }
}
