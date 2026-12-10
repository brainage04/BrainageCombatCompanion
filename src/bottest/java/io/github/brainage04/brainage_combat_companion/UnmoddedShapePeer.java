package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.entity.Pose;
import org.jetbrains.annotations.NotNull;

@SuppressWarnings("UnstableApiUsage")
public final class UnmoddedShapePeer implements FabricClientGameTest {
    private static final int HOST_SOCKET_TIMEOUT_MS = 120_000;
    private static final int PEER_SOCKET_TIMEOUT_MS = 300_000;
    private static final int CLOSE_WAIT_SECONDS = 20;
    private static final int CROUCH_SETTLE_TICKS = 20;
    private static final String USERNAME = "BotShape55Native";
    private static final Set<String> OMIT =
            Set.of("brainage_combat_companion", "skyport_minigames", "sparringbots");
    private static final String TEST_MOD = "brainage_combat_companion-gametest";

    static @NotNull Client start(
            final @NotNull ClientGameTestContext context,
            final @NotNull TestDedicatedServerContext server,
            final @NotNull Path root)
            throws IOException {
        final Path game = root.resolve("unmodded-peer-game");
        Files.createDirectories(game.resolve("mods"));
        boolean fixture = false;
        for (final ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            final String id = mod.getMetadata().getId();
            if (OMIT.contains(id) || mod.getOrigin().getKind() != ModOrigin.Kind.PATH) {
                continue;
            }
            for (final Path source : mod.getOrigin().getPaths()) {
                if (!Files.isRegularFile(source) || !source.toString().endsWith(".jar")) {
                    continue;
                }
                final Path target = game.resolve("mods").resolve(source.getFileName());
                if (TEST_MOD.equals(id)) {
                    fixture = true;
                    peerFixture(source, target);
                } else {
                    Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        if (!fixture) {
            throw new IOException("Production test fixture jar missing");
        }
        final List<String> classpath = new ArrayList<>();
        final String pathSeparator = System.getProperty("path.separator");
        for (final String entry :
                System.getProperty("java.class.path").split(Pattern.quote(pathSeparator))) {
            final Path path = Path.of(entry);
            final String id =
                    Files.isRegularFile(path) && entry.endsWith(".jar") ? modId(path) : "";
            if (!OMIT.contains(id) && !TEST_MOD.equals(id)) {
                classpath.add(entry);
            }
        }
        return new Client(
                ShapePeerUtil.launch(
                        context,
                        server,
                        game,
                        root.resolve("unmodded-peer.log"),
                        USERNAME,
                        String.join(pathSeparator, classpath),
                        option ->
                                (option.startsWith("-Dfabric.")
                                                && !option.startsWith("-Dfabric.addMods="))
                                        || option.startsWith("-Djava.library.path="),
                        "cp55.unmodded.control",
                        List.of(),
                        "NO_COMPANION",
                        "Peer still loads a gameplay mod",
                        "Unmodded peer did not connect",
                        HOST_SOCKET_TIMEOUT_MS));
    }

    private static @NotNull String modId(final @NotNull Path path) throws IOException {
        try (ZipFile archive = new ZipFile(path.toFile())) {
            final ZipEntry metadata = archive.getEntry("fabric.mod.json");
            if (metadata == null) {
                return "";
            }
            try (InputStream input = archive.getInputStream(metadata)) {
                return JsonParser.parseString(
                                new String(input.readAllBytes(), StandardCharsets.UTF_8))
                        .getAsJsonObject()
                        .get("id")
                        .getAsString();
            }
        }
    }

    private static void peerFixture(final @NotNull Path source, final @NotNull Path target)
            throws IOException {
        try (ZipFile input = new ZipFile(source.toFile());
                ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(target))) {
            final Enumeration<? extends ZipEntry> entries = input.entries();
            while (entries.hasMoreElements()) {
                final ZipEntry entry = entries.nextElement();
                output.putNextEntry(new ZipEntry(entry.getName()));
                if (entry.getName().equals("fabric.mod.json")) {
                    final JsonObject metadata;
                    try (InputStream stream = input.getInputStream(entry)) {
                        metadata =
                                JsonParser.parseString(
                                                new String(
                                                        stream.readAllBytes(),
                                                        StandardCharsets.UTF_8))
                                        .getAsJsonObject();
                    }
                    metadata.remove("mixins");
                    metadata.add(
                            "entrypoints",
                            JsonParser.parseString(
                                    "{\"fabric-client-gametest\":[\"io.github.brainage04.brainage_combat_companion.UnmoddedShapePeer\"]}"));
                    output.write(metadata.toString().getBytes(StandardCharsets.UTF_8));
                } else if (!entry.isDirectory()) {
                    try (InputStream stream = input.getInputStream(entry)) {
                        stream.transferTo(output);
                    }
                }
                output.closeEntry();
            }
        }
    }

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT
                || OMIT.stream().anyMatch(FabricLoader.getInstance()::isModLoaded)) {
            throw new AssertionError("Fallback peer contains gameplay mods");
        }
        try (Socket socket =
                        new Socket(
                                InetAddress.getLoopbackAddress(),
                                Integer.getInteger("cp55.unmodded.control"));
                BufferedReader input =
                        new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter output = new PrintWriter(socket.getOutputStream(), true)) {
            socket.setSoTimeout(PEER_SOCKET_TIMEOUT_MS);
            output.println("NO_COMPANION");
            final String address = input.readLine();
            ShapePeerUtil.connectLoopback(context, "Bot shape native peer", address);
            context.getInput().holdKey(options -> options.keyShift);
            output.println("READY");
            String request;
            while ((request = input.readLine()) != null && !request.equals("END")) {
                if (!request.equals("SNEAK")) {
                    throw new IOException("Unexpected fallback-peer command");
                }
                context.waitFor(client -> client.player != null && client.gui.screen() == null);
                context.getInput().releaseKey(options -> options.keyShift);
                context.waitTick();
                context.getInput().holdKey(options -> options.keyShift);
                try {
                    context.waitFor(client -> client.player.getPose() == Pose.CROUCHING);
                } catch (final AssertionError failure) {
                    throw new AssertionError(
                            "Native crouch did not settle: "
                                    + context.computeOnClient(
                                            client ->
                                                    client.player.getPose()
                                                            + " "
                                                            + client.gameMode.getPlayerMode()
                                                            + " "
                                                            + client.level.dimension().identifier()
                                                            + " "
                                                            + client.options.keyShift.isDown()),
                            failure);
                }
                final JsonObject observed =
                        context.computeOnClient(
                                client -> {
                                    final JsonObject shape = new JsonObject();
                                    shape.addProperty("pose", client.player.getPose().name());
                                    shape.addProperty("height", client.player.getBbHeight());
                                    shape.addProperty("eye", client.player.getEyeHeight());
                                    shape.addProperty("step", client.player.maxUpStep());
                                    return shape;
                                });
                output.println(observed.toString());
            }
            ShapePeerUtil.disconnect(context, "Bot shape peer complete");
            context.setScreen(TitleScreen::new);
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static final class Client implements AutoCloseable {
        private final @NotNull ShapePeerUtil.PeerConnection connection;

        private Client(final @NotNull ShapePeerUtil.PeerConnection connection) {
            this.connection = connection;
        }

        @NotNull
        JsonObject crouch(final @NotNull ClientGameTestContext context) throws IOException {
            this.connection.sendLine("SNEAK");
            context.waitTicks(CROUCH_SETTLE_TICKS);
            return this.connection.readJson("Native peer stopped before crouch observation");
        }

        @Override
        public void close() throws IOException {
            this.connection.close(CLOSE_WAIT_SECONDS, true);
        }
    }
}
