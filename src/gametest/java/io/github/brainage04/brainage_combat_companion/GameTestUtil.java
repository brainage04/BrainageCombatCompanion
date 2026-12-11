package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

@SuppressWarnings("UnstableApiUsage")
enum GameTestUtil {
    ;

    static void check(final boolean condition, final @NotNull String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    static @NotNull JsonArray vector(final @NotNull Vec3 value) {
        final JsonArray result = new JsonArray();
        result.add(value.x);
        result.add(value.y);
        result.add(value.z);
        return result;
    }

    static @NotNull JsonArray vector(final double @NotNull [] values) {
        final JsonArray result = new JsonArray();
        for (final double value : values) {
            result.add(value);
        }
        return result;
    }

    static @NotNull PrintWriter openTrace(
            final @NotNull ClientGameTestContext context, final @NotNull String fileName)
            throws IOException {
        final Path path =
                context.computeOnClient(client -> client.gameDirectory.toPath().resolve(fileName));
        return new PrintWriter(Files.newBufferedWriter(path));
    }
}
