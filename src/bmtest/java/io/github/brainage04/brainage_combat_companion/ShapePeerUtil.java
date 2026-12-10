package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("UnstableApiUsage")
enum ShapePeerUtil {
    ;

    private static final int ACCEPT_TIMEOUT_MS = 120_000;
    private static final int JOIN_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS = 20;
    private static final int FORCE_KILL_WAIT_SECONDS = 5;
    private static final Pattern ASSET_ARG_PATTERN =
            Pattern.compile(
                    "(?:^|\\s)(--assetsDir|--assetIndex|--version|--versionType)\\s+(\"[^\"]*\"|\\S+)");

    static @NotNull List<String> buildCommand(
            final @NotNull Path gameDir,
            final @NotNull String username,
            final @NotNull String classpath,
            final @NotNull Predicate<String> jvmArgFilter,
            final @NotNull List<String> extraJvmArgs)
            throws IOException {
        final List<String> command = new ArrayList<>();
        command.add(ProcessHandle.current().info().command().orElseThrow());
        command.add("-Xmx2G");
        for (final String option : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
            if (jvmArgFilter.test(option)) {
                command.add(option);
            }
        }
        command.addAll(extraJvmArgs);
        command.add("-cp");
        command.add(classpath);
        command.add("net.fabricmc.loader.impl.launch.knot.KnotClient");
        final Matcher assets =
                ASSET_ARG_PATTERN.matcher(System.getProperty("sun.java.command", ""));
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
                        gameDir.toString(),
                        "--username",
                        username,
                        "--accessToken",
                        "0",
                        "--userProperties",
                        "{}",
                        "--width",
                        "960",
                        "--height",
                        "540"));
        return command;
    }

    static @NotNull PeerConnection launch(
            final @NotNull ClientGameTestContext context,
            final @NotNull TestDedicatedServerContext server,
            final @NotNull Path gameDir,
            final @NotNull Path logFile,
            final @NotNull String username,
            final @NotNull String classpath,
            final @NotNull Predicate<String> jvmArgFilter,
            final @NotNull String controlProperty,
            final @NotNull List<String> extraJvmArgs,
            final @NotNull String expectedHello,
            final @NotNull String helloFailure,
            final @NotNull String readyFailure,
            final int socketTimeoutMs)
            throws IOException {
        try (ServerSocket control = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            control.setSoTimeout(ACCEPT_TIMEOUT_MS);
            final List<String> jvmArgs = new ArrayList<>(extraJvmArgs);
            jvmArgs.add("-D" + controlProperty + "=" + control.getLocalPort());
            final List<String> command =
                    buildCommand(gameDir, username, classpath, jvmArgFilter, jvmArgs);
            final Process child =
                    new ProcessBuilder(command)
                            .directory(gameDir.toFile())
                            .redirectErrorStream(true)
                            .redirectOutput(logFile.toFile())
                            .start();
            try {
                final PeerConnection peer =
                        new PeerConnection(child, control.accept(), socketTimeoutMs);
                if (!expectedHello.equals(peer.readLine())) {
                    throw new IOException(helloFailure);
                }
                peer.sendLine("127.0.0.1:" + server.computeOnServer(mc -> mc.getPort()));
                server.waitFor(
                        mc -> mc.getPlayerList().getPlayerByName(username) != null,
                        JOIN_TIMEOUT_TICKS);
                context.waitTicks(SETTLE_TICKS);
                if (!"READY".equals(peer.readLine())) {
                    throw new IOException(readyFailure);
                }
                return peer;
            } catch (final Throwable failure) {
                child.destroy();
                throw failure;
            }
        }
    }

    static void connectLoopback(
            final @NotNull ClientGameTestContext context,
            final @NotNull String serverName,
            final @NotNull String address) {
        context.runOnClient(
                client ->
                        ConnectScreen.startConnecting(
                                client.gui.screen(),
                                client,
                                ServerAddress.parseString(address),
                                new ServerData(serverName, address, ServerData.Type.OTHER),
                                false,
                                null));
        context.waitFor(
                client ->
                        client.player != null
                                && client.level != null
                                && client.gui.screen() == null,
                JOIN_TIMEOUT_TICKS);
    }

    static void disconnect(
            final @NotNull ClientGameTestContext context, final @NotNull String reason) {
        context.getInput().releaseKey(options -> options.keyShift);
        context.runOnClient(
                client -> {
                    if (client.level != null) {
                        client.level.disconnect(Component.literal(reason));
                    }
                    client.disconnectWithSavingScreen();
                });
        context.waitFor(client -> client.level == null);
    }

    static final class PeerConnection {
        private final @NotNull Process process;
        private final @NotNull Socket socket;
        private final @NotNull BufferedReader input;
        private final @NotNull PrintWriter output;

        private PeerConnection(
                final @NotNull Process process,
                final @NotNull Socket socket,
                final int socketTimeoutMs)
                throws IOException {
            this.process = process;
            this.socket = socket;
            socket.setSoTimeout(socketTimeoutMs);
            this.input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            this.output = new PrintWriter(socket.getOutputStream(), true);
        }

        void sendLine(final @NotNull String line) {
            this.output.println(line);
        }

        @Nullable
        String readLine() throws IOException {
            return this.input.readLine();
        }

        @NotNull
        JsonObject readJson(final @NotNull String eofMessage) throws IOException {
            final String response = this.input.readLine();
            if (response == null) {
                throw new IOException(eofMessage);
            }
            return JsonParser.parseString(response).getAsJsonObject();
        }

        void close(final int waitSeconds, final boolean strictExit) throws IOException {
            this.output.println("END");
            try {
                if (!this.process.waitFor(waitSeconds, TimeUnit.SECONDS)) {
                    this.process.destroy();
                    if (strictExit) {
                        throw new IOException("Native peer did not finish");
                    }
                }
                if (strictExit) {
                    if (this.process.exitValue() != 0) {
                        throw new IOException("Native peer failed during cleanup");
                    }
                } else if (!this.process.waitFor(FORCE_KILL_WAIT_SECONDS, TimeUnit.SECONDS)) {
                    this.process.destroyForcibly();
                }
            } catch (final InterruptedException exception) {
                Thread.currentThread().interrupt();
                if (strictExit) {
                    this.process.destroy();
                } else {
                    this.process.destroyForcibly();
                }
            } finally {
                this.socket.close();
            }
        }
    }
}
