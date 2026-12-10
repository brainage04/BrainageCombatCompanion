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
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;

/** A second real companion client, launched only inside its parent's heavy allocation. */
final class ShapePeer implements AutoCloseable {
    private final Process process;
    private final Socket socket;
    private final BufferedReader input;
    private final PrintWriter output;

    private ShapePeer(final Process process, final Socket socket) throws IOException {
        this.process = process;
        this.socket = socket;
        socket.setSoTimeout(30000);
        this.input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.output = new PrintWriter(socket.getOutputStream(), true);
    }

    static ShapePeer start(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final Path root)
            throws IOException {
        final Path game = root.resolve("shape-peer-game");
        Files.createDirectories(game.resolve("mods"));
        final Path primary = context.computeOnClient(client -> client.gameDirectory.toPath());
        try (var files = Files.list(primary.resolve("mods"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".jar")).toList()) {
                Files.copy(
                        file,
                        game.resolve("mods").resolve(file.getFileName()),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        }
        try (ServerSocket control = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            control.setSoTimeout(120000);
            final var command = new ArrayList<String>();
            command.add(ProcessHandle.current().info().command().orElseThrow());
            command.add("-Xmx2G");
            for (String option : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
                if (option.startsWith("-Dfabric.") || option.startsWith("-Djava.library.path=")) {
                    command.add(option);
                }
            }
            command.add("-Dcp55.shape.role=B");
            command.add("-Dcp55.shape.control=" + control.getLocalPort());
            command.add("-cp");
            command.add(System.getProperty("java.class.path"));
            command.add("net.fabricmc.loader.impl.launch.knot.KnotClient");
            // These public launch arguments never include account data or launcher metadata.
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
                            "Shape55B",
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
                            .redirectOutput(root.resolve("shape-peer.log").toFile())
                            .start();
            try {
                final ShapePeer peer = new ShapePeer(child, control.accept());
                if (!"HELLO".equals(peer.input.readLine())) {
                    throw new IOException("Shape peer handshake failed");
                }
                peer.output.println("127.0.0.1:" + server.computeOnServer(mc -> mc.getPort()));
                server.waitFor(
                        mc ->
                                mc.getPlayerList().getPlayers().stream()
                                        .anyMatch(
                                                player ->
                                                        player.getGameProfile()
                                                                .name()
                                                                .equals("Shape55B")),
                        1200);
                context.waitTicks(20);
                if (!"READY".equals(peer.input.readLine())) {
                    throw new IOException("Shape peer did not connect");
                }
                return peer;
            } catch (Throwable failure) {
                child.destroy();
                throw failure;
            }
        }
    }

    JsonObject observe(
            final int watchId, final boolean legacy, final float selfStep, final float remoteStep) {
        this.output.println(watchId + " " + legacy + " " + selfStep + " " + remoteStep);
        try {
            final String state = this.input.readLine();
            if (state == null) {
                throw new IOException("Shape peer stopped before its observation");
            }
            return JsonParser.parseString(state).getAsJsonObject();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static boolean crouched(final Entity entity, final boolean legacy, final float step) {
        return entity != null
                && entity.getPose() == Pose.CROUCHING
                && entity.getBbHeight() == (legacy ? 1.8F : 1.5F)
                && entity.getEyeHeight() == (legacy ? 1.54F : 1.27F)
                && entity.maxUpStep() == step;
    }

    static void run(final ClientGameTestContext context) {
        try (Socket socket =
                        new Socket(
                                InetAddress.getLoopbackAddress(),
                                Integer.getInteger("cp55.shape.control"));
                var input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                var output = new PrintWriter(socket.getOutputStream(), true)) {
            socket.setSoTimeout(120000);
            output.println("HELLO");
            final String address = input.readLine();
            context.runOnClient(
                    client ->
                            ConnectScreen.startConnecting(
                                    client.gui.screen(),
                                    client,
                                    ServerAddress.parseString(address),
                                    new ServerData(
                                            "Shape loopback", address, ServerData.Type.OTHER),
                                    false,
                                    null));
            context.waitFor(
                    client ->
                            client.player != null
                                    && client.level != null
                                    && client.gui.screen() == null,
                    1200);
            output.println("READY");
            String line;
            while ((line = input.readLine()) != null && !line.equals("END")) {
                final String[] request = line.split(" ");
                final int watchId = Integer.parseInt(request[0]);
                final boolean legacy = Boolean.parseBoolean(request[1]);
                final float selfStep = Float.parseFloat(request[2]);
                final float remoteStep = Float.parseFloat(request[3]);
                // Press after match admission, which may reset the server player's input flags.
                context.getInput().releaseKey(options -> options.keyShift);
                context.waitTicks(1);
                context.getInput().holdKey(options -> options.keyShift);
                try {
                    context.waitFor(
                            client ->
                                    crouched(client.player, legacy, selfStep)
                                            && crouched(
                                                    client.level.getEntity(watchId),
                                                    legacy,
                                                    remoteStep));
                } catch (AssertionError failure) {
                    throw new AssertionError(
                            "Peer shape did not settle for "
                                    + line
                                    + ": "
                                    + context.computeOnClient(
                                            client ->
                                                    CombatCompanion.POLICY.mode()
                                                            + " self="
                                                            + ShapeParityClientGameTest.shape(
                                                                    client.player)
                                                            + " remote="
                                                            + (client.level.getEntity(watchId)
                                                                            == null
                                                                    ? "missing"
                                                                    : ShapeParityClientGameTest
                                                                            .shape(
                                                                                    client.level
                                                                                            .getEntity(
                                                                                                    watchId)))),
                            failure);
                }
                final JsonObject observation =
                        context.computeOnClient(
                                client -> {
                                    final var state = new JsonObject();
                                    state.add(
                                            "self", ShapeParityClientGameTest.shape(client.player));
                                    state.add(
                                            "remote",
                                            ShapeParityClientGameTest.shape(
                                                    client.level.getEntity(watchId)));
                                    return state;
                                });
                output.println(observation);
            }
            context.getInput().releaseKey(options -> options.keyShift);
            context.runOnClient(
                    client -> {
                        if (client.level != null) {
                            client.level.disconnect(Component.literal("Shape peer complete"));
                        }
                        client.disconnectWithSavingScreen();
                    });
            context.waitFor(client -> client.level == null);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public void close() {
        this.output.println("END");
        try {
            if (!this.process.waitFor(30, TimeUnit.SECONDS)) {
                this.process.destroy();
            }
            if (!this.process.waitFor(5, TimeUnit.SECONDS)) {
                this.process.destroyForcibly();
            }
            this.socket.close();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            this.process.destroyForcibly();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
