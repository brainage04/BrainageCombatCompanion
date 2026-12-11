package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("UnstableApiUsage")
final class ShapePeer implements AutoCloseable {
    private static final int HOST_SOCKET_TIMEOUT_MS = 30_000;
    private static final int PEER_SOCKET_TIMEOUT_MS = 120_000;
    private static final int CLOSE_WAIT_SECONDS = 30;
    private static final String USERNAME = "Shape55B";

    private final @NotNull ShapePeerUtil.PeerConnection connection;

    private ShapePeer(final @NotNull ShapePeerUtil.PeerConnection connection) {
        this.connection = connection;
    }

    static @NotNull ShapePeer start(
            final @NotNull ClientGameTestContext context,
            final @NotNull TestDedicatedServerContext server,
            final @NotNull Path root)
            throws IOException {
        final Path game = root.resolve("shape-peer-game");
        Files.createDirectories(game.resolve("mods"));
        final Path primary = context.computeOnClient(client -> client.gameDirectory.toPath());
        try (Stream<Path> files = Files.list(primary.resolve("mods"))) {
            for (final Path file :
                    files.filter(path -> path.toString().endsWith(".jar")).toList()) {
                Files.copy(
                        file,
                        game.resolve("mods").resolve(file.getFileName()),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return new ShapePeer(
                ShapePeerUtil.launch(
                        context,
                        server,
                        game,
                        root.resolve("shape-peer.log"),
                        USERNAME,
                        System.getProperty("java.class.path"),
                        option ->
                                option.startsWith("-Dfabric.")
                                        || option.startsWith("-Djava.library.path="),
                        "cp55.shape.control",
                        List.of("-Dcp55.shape.role=B"),
                        "HELLO",
                        "Shape peer handshake failed",
                        "Shape peer did not connect",
                        HOST_SOCKET_TIMEOUT_MS));
    }

    @NotNull
    JsonObject observe(
            final int watchId,
            final boolean selfLegacy,
            final boolean remoteLegacy,
            final float selfStep,
            final float remoteStep) {
        this.connection.sendLine(
                watchId
                        + " "
                        + selfLegacy
                        + " "
                        + remoteLegacy
                        + " "
                        + selfStep
                        + " "
                        + remoteStep);
        try {
            return this.connection.readJson("Shape peer stopped before its observation");
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static boolean crouched(final @Nullable Entity entity, final boolean legacy, final float step) {
        return entity != null
                && entity.getPose() == Pose.CROUCHING
                && entity.getBbHeight() == (legacy ? 1.8F : 1.5F)
                && entity.getEyeHeight() == (legacy ? 1.54F : 1.27F)
                && entity.maxUpStep() == step;
    }

    static void run(final @NotNull ClientGameTestContext context) {
        try (Socket socket =
                        new Socket(
                                InetAddress.getLoopbackAddress(),
                                Integer.getInteger("cp55.shape.control"));
                BufferedReader input =
                        new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter output = new PrintWriter(socket.getOutputStream(), true)) {
            socket.setSoTimeout(PEER_SOCKET_TIMEOUT_MS);
            output.println("HELLO");
            final String address = input.readLine();
            ShapePeerUtil.connectLoopback(context, "Shape loopback", address);
            output.println("READY");
            String line;
            while ((line = input.readLine()) != null && !line.equals("END")) {
                final String[] request = line.split(" ");
                final int watchId = Integer.parseInt(request[0]);
                final boolean selfLegacy = Boolean.parseBoolean(request[1]);
                final boolean remoteLegacy = Boolean.parseBoolean(request[2]);
                final float selfStep = Float.parseFloat(request[3]);
                final float remoteStep = Float.parseFloat(request[4]);
                context.getInput().releaseKey(options -> options.keyShift);
                context.waitTicks(1);
                context.getInput().holdKey(options -> options.keyShift);
                try {
                    context.waitFor(
                            client ->
                                    crouched(client.player, selfLegacy, selfStep)
                                            && crouched(
                                                    client.level.getEntity(watchId),
                                                    remoteLegacy,
                                                    remoteStep));
                } catch (final AssertionError failure) {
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
                                    final JsonObject state = new JsonObject();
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
            ShapePeerUtil.disconnect(context, "Shape peer complete");
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public void close() {
        try {
            this.connection.close(CLOSE_WAIT_SECONDS, false);
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
