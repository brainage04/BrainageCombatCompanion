package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/** A real native-gameplay client with test instrumentation, but without Companion, BM or SB. */
@SuppressWarnings("UnstableApiUsage")
public final class UnmoddedShapePeer implements FabricClientGameTest {
    private static final Set<String> OMIT =
            Set.of("brainage_combat_companion", "skyport_minigames", "sparringbots");
    private static final String TEST_MOD = "brainage_combat_companion-gametest";

    static Client start(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Path root)
            throws IOException {
        final Path game = root.resolve("unmodded-peer-game");
        Files.createDirectories(game.resolve("mods"));
        boolean fixture = false;
        for (var mod : FabricLoader.getInstance().getAllMods()) {
            final String id = mod.getMetadata().getId();
            if (OMIT.contains(id) || mod.getOrigin().getKind() != ModOrigin.Kind.PATH) {
                continue;
            }
            for (Path source : mod.getOrigin().getPaths()) {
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
        try (ServerSocket control = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            control.setSoTimeout(120000);
            final var command = new ArrayList<String>();
            command.add(ProcessHandle.current().info().command().orElseThrow());
            command.add("-Xmx2G");
            for (String option : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
                if ((option.startsWith("-Dfabric.") && !option.startsWith("-Dfabric.addMods="))
                        || option.startsWith("-Djava.library.path=")) {
                    command.add(option);
                }
            }
            command.add("-Dcp55.unmodded.control=" + control.getLocalPort());
            command.add("-cp");
            final var classpath = new ArrayList<String>();
            for (String entry :
                    System.getProperty("java.class.path")
                            .split(Pattern.quote(System.getProperty("path.separator")))) {
                final Path path = Path.of(entry);
                final String id =
                        Files.isRegularFile(path) && entry.endsWith(".jar") ? modId(path) : "";
                if (!OMIT.contains(id) && !TEST_MOD.equals(id)) {
                    classpath.add(entry);
                }
            }
            command.add(String.join(System.getProperty("path.separator"), classpath));
            command.add("net.fabricmc.loader.impl.launch.knot.KnotClient");
            final var assets =
                    Pattern.compile(
                                    "(?:^|\\s)(--assetsDir|--assetIndex|--version|--versionType)\\s+(\"[^\"]*\"|\\S+)")
                            .matcher(System.getProperty("sun.java.command", ""));
            final Set<String> copied = new HashSet<>();
            while (assets.find()) {
                String value = assets.group(2);
                if (value.startsWith("\"")) {
                    value = value.substring(1, value.length() - 1);
                }
                command.add(assets.group(1));
                command.add(value);
                copied.add(assets.group(1));
            }
            if (!copied.containsAll(Set.of("--assetsDir", "--assetIndex"))) {
                throw new IOException("Public asset arguments missing");
            }
            command.addAll(
                    List.of(
                            "--gameDir",
                            game.toString(),
                            "--username",
                            "BotShape55Native",
                            "--accessToken",
                            "0",
                            "--userProperties",
                            "{}",
                            "--width",
                            "960",
                            "--height",
                            "540"));
            final Process child =
                    new ProcessBuilder(command)
                            .directory(game.toFile())
                            .redirectErrorStream(true)
                            .redirectOutput(root.resolve("unmodded-peer.log").toFile())
                            .start();
            try {
                final Client peer = new Client(child, control.accept());
                if (!"NO_COMPANION".equals(peer.input.readLine())) {
                    throw new IOException("Peer still loads a gameplay mod");
                }
                peer.output.println("127.0.0.1:" + server.computeOnServer(mc -> mc.getPort()));
                server.waitFor(
                        mc -> mc.getPlayerList().getPlayerByName("BotShape55Native") != null, 1200);
                context.waitTicks(20);
                if (!"READY".equals(peer.input.readLine())) {
                    throw new IOException("Unmodded peer did not connect");
                }
                return peer;
            } catch (Throwable failure) {
                child.destroy();
                throw failure;
            }
        }
    }

    private static String modId(final Path path) throws IOException {
        try (var archive = new ZipFile(path.toFile())) {
            final ZipEntry metadata = archive.getEntry("fabric.mod.json");
            if (metadata == null) {
                return "";
            }
            try (var input = archive.getInputStream(metadata)) {
                return JsonParser.parseString(
                                new String(
                                        input.readAllBytes(),
                                        java.nio.charset.StandardCharsets.UTF_8))
                        .getAsJsonObject()
                        .get("id")
                        .getAsString();
            }
        }
    }

    private static void peerFixture(final Path source, final Path target) throws IOException {
        try (var input = new ZipFile(source.toFile());
                var output = new ZipOutputStream(Files.newOutputStream(target))) {
            final var entries = input.entries();
            while (entries.hasMoreElements()) {
                final ZipEntry entry = entries.nextElement();
                output.putNextEntry(new ZipEntry(entry.getName()));
                if (entry.getName().equals("fabric.mod.json")) {
                    final JsonObject metadata;
                    try (var stream = input.getInputStream(entry)) {
                        metadata =
                                JsonParser.parseString(
                                                new String(
                                                        stream.readAllBytes(),
                                                        java.nio.charset.StandardCharsets.UTF_8))
                                        .getAsJsonObject();
                    }
                    metadata.remove("mixins");
                    metadata.add(
                            "entrypoints",
                            JsonParser.parseString(
                                    "{\"fabric-client-gametest\":[\"io.github.brainage04.brainage_combat_companion.UnmoddedShapePeer\"]}"));
                    output.write(
                            metadata.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } else if (!entry.isDirectory()) {
                    try (var stream = input.getInputStream(entry)) {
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
        try (var socket =
                        new Socket(
                                InetAddress.getLoopbackAddress(),
                                Integer.getInteger("cp55.unmodded.control"));
                var input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                var output = new PrintWriter(socket.getOutputStream(), true)) {
            socket.setSoTimeout(300000);
            output.println("NO_COMPANION");
            final String address = input.readLine();
            context.runOnClient(
                    client ->
                            ConnectScreen.startConnecting(
                                    client.gui.screen(),
                                    client,
                                    ServerAddress.parseString(address),
                                    new ServerData(
                                            "Bot shape native peer",
                                            address,
                                            ServerData.Type.OTHER),
                                    false,
                                    null));
            context.waitFor(
                    client ->
                            client.player != null
                                    && client.level != null
                                    && client.gui.screen() == null,
                    1200);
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
                    context.waitFor(
                            client ->
                                    client.player.getPose()
                                            == net.minecraft.world.entity.Pose.CROUCHING);
                } catch (AssertionError failure) {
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
                                    final var shape = new JsonObject();
                                    shape.addProperty("pose", client.player.getPose().name());
                                    shape.addProperty("height", client.player.getBbHeight());
                                    shape.addProperty("eye", client.player.getEyeHeight());
                                    shape.addProperty("step", client.player.maxUpStep());
                                    return shape;
                                });
                output.println(observed.toString());
            }
            context.getInput().releaseKey(options -> options.keyShift);
            context.runOnClient(
                    client -> {
                        client.level.disconnect(Component.literal("Bot shape peer complete"));
                        client.disconnectWithSavingScreen();
                    });
            context.waitFor(client -> client.level == null);
            context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static final class Client implements AutoCloseable {
        private final Process process;
        private final Socket socket;
        private final BufferedReader input;
        private final PrintWriter output;

        private Client(final Process process, final Socket socket) throws IOException {
            this.process = process;
            this.socket = socket;
            socket.setSoTimeout(120000);
            this.input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            this.output = new PrintWriter(socket.getOutputStream(), true);
        }

        JsonObject crouch(final ClientGameTestContext context) throws IOException {
            this.output.println("SNEAK");
            context.waitTicks(20);
            final String response = this.input.readLine();
            if (response == null) {
                throw new IOException("Native peer stopped before crouch observation");
            }
            return JsonParser.parseString(response).getAsJsonObject();
        }

        @Override
        public void close() throws IOException {
            this.output.println("END");
            try {
                if (!this.process.waitFor(20, TimeUnit.SECONDS)) {
                    this.process.destroy();
                    throw new IOException("Native peer did not finish");
                }
                if (this.process.exitValue() != 0) {
                    throw new IOException("Native peer failed during cleanup");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                this.process.destroy();
            } finally {
                this.socket.close();
            }
        }
    }
}
