package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Native active-use input and sender packet order; no recipient-physics claims. */
@SuppressWarnings("UnstableApiUsage")
public final class LegacyInputClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        final var fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy input and attack packet ordering",
                server -> {
                    try {
                        context.waitFor(client -> CombatCompanion.POLICY.agreed());
                        server.runOnServer(fixture::openMatch);
                        for (int mode : new int[] {1, 2, 0}) {
                            server.runOnServer(
                                    mc ->
                                            mc.getCommands()
                                                    .performPrefixedCommand(
                                                            mc.createCommandSourceStack(),
                                                            "gamerule skyport_minigames:combat_mode "
                                                                    + mode));
                            context.waitFor(
                                    client ->
                                            CombatCompanion.POLICY
                                                    .mode()
                                                    .equals(
                                                            mode == 1
                                                                    ? "1.8"
                                                                    : mode == 2 ? "1.7" : "26.3"));
                            fixture.attackDuringUse(context, server, mode != 0);
                        }
                    } finally {
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }
}
