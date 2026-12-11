package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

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
                        for (final int mode : BmParityHarnessUtil.AGREED_MODES) {
                            server.runOnServer(
                                    mc ->
                                            mc.getCommands()
                                                    .performPrefixedCommand(
                                                            mc.createCommandSourceStack(),
                                                            "gamerule skyport_minigames:combat_mode "
                                                                    + mode));
                            final String expected = BmParityHarnessUtil.modeName(mode);
                            context.waitFor(
                                    client -> CombatCompanion.POLICY.mode().equals(expected));
                            fixture.attackDuringUse(context, server, mode != 0);
                        }
                    } finally {
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }
}
