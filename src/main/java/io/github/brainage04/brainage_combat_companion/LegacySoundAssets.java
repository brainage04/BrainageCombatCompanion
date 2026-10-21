package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Downloads original audio from Mojang only at runtime; no Mojang audio is distributed in the mod.
 */
public final class LegacySoundAssets {
    private static final String INDEX_HASH = "f6ad102bcaa53b1a58358f16e376d548d44933ec";
    private static final int INDEX_SIZE = 78494;
    private static final URI INDEX =
            URI.create("https://piston-meta.mojang.com/v1/packages/" + INDEX_HASH + "/1.8.json");
    private static final List<String> SAMPLES =
            List.of("damage/hit1", "damage/hit2", "damage/hit3", "random/bow", "random/pop");

    private LegacySoundAssets() {}

    public static boolean prepare(Path cache, boolean allowDownload) throws IOException {
        Path index = cache.resolve("1.8.json");
        if (!matches(index, INDEX_HASH, INDEX_SIZE)) {
            if (!allowDownload) return false;
            download(INDEX, index, INDEX_HASH, INDEX_SIZE);
        }
        JsonObject objects =
                JsonParser.parseString(Files.readString(index))
                        .getAsJsonObject()
                        .getAsJsonObject("objects");
        for (String sample : SAMPLES) {
            JsonObject object = objects.getAsJsonObject("minecraft/sounds/" + sample + ".ogg");
            String hash = object.get("hash").getAsString();
            int size = object.get("size").getAsInt();
            Path target =
                    cache.resolve(
                            "assets/brainage_combat_companion/sounds/legacy/" + sample + ".ogg");
            if (!matches(target, hash, size)) {
                if (!allowDownload) return false;
                download(
                        URI.create(
                                "https://resources.download.minecraft.net/"
                                        + hash.substring(0, 2)
                                        + "/"
                                        + hash),
                        target,
                        hash,
                        size);
            }
        }
        Files.writeString(
                cache.resolve("assets/brainage_combat_companion/sounds.json"),
                """
                {
                  "legacy_hurt": {"sounds": [
                    "brainage_combat_companion:legacy/damage/hit1",
                    "brainage_combat_companion:legacy/damage/hit2",
                    "brainage_combat_companion:legacy/damage/hit3"
                  ]},
                  "legacy_throw": {"sounds": ["brainage_combat_companion:legacy/random/bow"]},
                  "legacy_pickup": {"sounds": ["brainage_combat_companion:legacy/random/pop"]}
                }
                """,
                StandardCharsets.UTF_8);
        return true;
    }

    static boolean matches(Path file, String expected, long size) throws IOException {
        return Files.isRegularFile(file)
                && Files.size(file) == size
                && expected.equals(sha1(Files.readAllBytes(file)));
    }

    static String sha1(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("The JVM does not provide SHA-1", exception);
        }
    }

    private static void download(URI source, Path target, String hash, int size)
            throws IOException {
        HttpURLConnection connection = (HttpURLConnection) source.toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        byte[] bytes;
        try (InputStream input = connection.getInputStream()) {
            bytes = input.readNBytes(size + 1);
        }
        if (bytes.length != size || !sha1(bytes).equals(hash)) {
            throw new IOException(
                    "Legacy sound asset does not match its official index digest: " + source);
        }
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
    }
}
