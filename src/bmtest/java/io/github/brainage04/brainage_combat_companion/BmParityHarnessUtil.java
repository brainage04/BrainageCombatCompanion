package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("UnstableApiUsage")
enum BmParityHarnessUtil {
    ;

    static final int[] ALL_MODES = {1, 2, 0, -1};
    static final int[] AGREED_MODES = {1, 2, 0};

    @FunctionalInterface
    interface IParityModeConsumer {
        void accept(
                @NotNull TestDedicatedServerContext server,
                @NotNull BmClientGameTest fixture,
                @NotNull PrintWriter trace,
                int mode,
                @NotNull String modeName,
                boolean legacy);
    }

    static @NotNull String modeName(final int mode) {
        return mode == 1 ? "1.8" : mode == 2 ? "1.7" : mode == 0 ? "26.3" : "unknown";
    }

    static boolean isLegacy(final int mode) {
        return mode == 1 || mode == 2;
    }

    static void switchMode(
            final @NotNull ClientGameTestContext context,
            final @NotNull TestDedicatedServerContext server,
            final @NotNull BmClientGameTest fixture,
            final int mode,
            final @NotNull String name) {
        if (mode >= 0) {
            server.runOnServer(mc -> fixture.reopenForMode(mc, mode));
            context.waitFor(client -> CombatCompanion.POLICY.mode().equals(name));
        } else {
            context.runOnClient(client -> CombatCompanion.POLICY.reset());
        }
    }

    static void runModes(
            final @NotNull ClientGameTestContext context,
            final @NotNull String serverName,
            final @NotNull String traceFile,
            final int @NotNull [] modes,
            final @Nullable Runnable onFinally,
            final @NotNull IParityModeConsumer body) {
        final BmClientGameTest fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                serverName,
                server -> {
                    server.runOnServer(fixture::openMatch);
                    try (PrintWriter trace = GameTestUtil.openTrace(context, traceFile)) {
                        for (final int mode : modes) {
                            final String name = modeName(mode);
                            switchMode(context, server, fixture, mode, name);
                            body.accept(server, fixture, trace, mode, name, isLegacy(mode));
                        }
                    } catch (final IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        if (onFinally != null) {
                            onFinally.run();
                        }
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }
}
