package io.github.brainage04.brainage_combat_companion;

import static io.github.brainage04.brainage_combat_companion.GameTestUtil.check;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.UiChecks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

@SuppressWarnings("UnstableApiUsage")
public final class CosmeticOnlyClientGameTest implements FabricClientGameTest {
    private static final double CURSOR_X = 123;
    private static final double CURSOR_Y = 77;

    @Override
    public void runTest(final ClientGameTestContext context) {
        check(
                !FabricLoader.getInstance().isModLoaded("skyport_minigames"),
                "Non-BM control accidentally loaded BM");
        ClientGameTestServers.withDedicatedServer(
                context,
                localServerProperties(),
                "Local non-BM cosmetic isolation",
                server -> {
                    UiChecks.forMod("brainage_combat_companion")
                            .screen("Companion settings", () -> new CompanionScreen(null))
                            .failOnFindings()
                            .run(context);
                    BoatCollisionClientCheck.run(context, server);
                    server.runOnServer(
                            mc -> {
                                final var player = mc.getPlayerList().getPlayers().getFirst();
                                player.setGameMode(GameType.SURVIVAL);
                                player.setItemInHand(
                                        InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                                player.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                            });
                    context.waitTicks(10);
                    context.runOnClient(
                            client -> {
                                CombatCompanion.CONFIG.reset();
                                check(
                                        !CombatCompanion.POLICY.agreed(),
                                        "Unknown server gained BM authority");
                                for (EnumCosmetic feature : EnumCosmetic.values()) {
                                    check(
                                            !CombatCompanion.enabled(feature),
                                            "Cosmetics defaulted on");
                                }
                            });
                    for (int pass = 0; pass <= EnumCosmetic.values().length; pass++) {
                        final int index = pass;
                        context.runOnClient(
                                client -> {
                                    CombatCompanion.CONFIG.reset();
                                    if (index > 0) {
                                        CombatCompanion.CONFIG.toggle(
                                                EnumCosmetic.values()[index - 1]);
                                    }
                                    check(
                                            !CombatCompanion.POLICY.noAttackCooldown(),
                                            "Cosmetic granted gameplay permission");
                                    final ItemStack bow = client.player.getMainHandItem();
                                    bow.set(DataComponents.MINIMUM_ATTACK_CHARGE, 1.0F);
                                    client.player.resetAttackStrengthTicker();
                                    check(
                                            client.player.cannotAttackWithItem(bow, 0),
                                            "Cosmetic bypassed real charge gate");
                                    bow.remove(DataComponents.MINIMUM_ATTACK_CHARGE);
                                });
                        verifySoundMapping(
                                context,
                                index > 0
                                        && EnumCosmetic.values()[index - 1] == EnumCosmetic.SOUNDS);
                        context.getInput().holdKey(options -> options.keyUse);
                        context.waitTicks(3);
                        context.runOnClient(
                                client -> {
                                    check(
                                            client.player.isUsingItem(),
                                            "Control did not start bow use");
                                    PacketAudit.reset();
                                });
                        context.getInput().holdKey(options -> options.keyAttack);
                        context.waitTick();
                        context.getInput().releaseKey(options -> options.keyAttack);
                        context.runOnClient(
                                client -> {
                                    check(
                                            PacketAudit.attacks == 0,
                                            "Non-BM click sent an attack while using");
                                    check(
                                            PacketAudit.swings == 0,
                                            "Cosmetic swing sent a networked swing");
                                    check(
                                            client.player.isUsingItem(),
                                            "Cosmetic interrupted item use");
                                });
                        context.getInput().releaseKey(options -> options.keyUse);
                        context.waitTicks(3);
                    }
                    context.runOnClient(client -> CombatCompanion.CONFIG.reset());
                    RenderEvidence.prepareCapture(context);
                    RenderEvidence.shot(context, "nonbm-defaults-off");
                    context.runOnClient(client -> client.gui.setScreen(new CompanionScreen(null)));
                    RenderEvidence.shot(context, "nonbm-settings");
                    context.runOnClient(client -> client.gui.screen().onClose());
                    verifyCursorKept(context, server);
                });
        context.runOnClient(
                client -> check(!CombatCompanion.POLICY.agreed(), "Disconnect retained authority"));
    }

    static java.util.Properties localServerProperties() {
        final var properties = ClientGameTestServers.flatServerProperties();
        properties.setProperty("server-ip", "127.0.0.1");
        properties.setProperty("online-mode", "false");
        properties.setProperty("enforce-secure-profile", "false");
        properties.setProperty("white-list", "false");
        properties.setProperty("enforce-whitelist", "false");
        return properties;
    }

    static void verifyCursorKept(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        server.runOnServer(mc -> openChest(mc, "First"));
        context.waitTicks(5);
        context.runOnClient(
                client -> check(client.isWindowActive(), "The test window was not active"));
        context.getInput().setCursorPos(CURSOR_X, CURSOR_Y);
        context.waitTicks(3);
        checkCursor(context, "First");
        server.runOnServer(mc -> openChest(mc, "Second"));
        context.waitTicks(5);
        checkCursor(context, "Second");
        server.runOnServer(mc -> mc.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(2);
        server.runOnServer(mc -> openChest(mc, "Third"));
        context.waitTicks(5);
        checkCursor(context, "Third");
        server.runOnServer(mc -> mc.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(3);
    }

    private static void openChest(final MinecraftServer server, final String title) {
        server.getPlayerList()
                .getPlayers()
                .getFirst()
                .openMenu(
                        new SimpleMenuProvider(
                                (id, inventory, player) ->
                                        ChestMenu.threeRows(id, inventory, new SimpleContainer(27)),
                                Component.literal(title)));
    }

    private static void checkCursor(final ClientGameTestContext context, final String title) {
        context.runOnClient(
                client -> {
                    check(
                            client.gui.screen() != null
                                    && client.gui.screen().getTitle().getString().equals(title),
                            "Expected the " + title + " chest, found " + client.gui.screen());
                    final var mouse =
                            (io.github.brainage04.brainage_combat_companion.mixin
                                            .MouseHandlerAccessMixin)
                                    client.mouseHandler;
                    final double x = mouse.companion$xpos();
                    final double y = mouse.companion$ypos();
                    check(
                            Math.abs(x - CURSOR_X) <= 0.5 && Math.abs(y - CURSOR_Y) <= 0.5,
                            "Expected the cursor at ("
                                    + CURSOR_X
                                    + ", "
                                    + CURSOR_Y
                                    + ") in the "
                                    + title
                                    + " chest, found ("
                                    + x
                                    + ", "
                                    + y
                                    + ")");
                });
    }

    static void verifySoundMapping(final ClientGameTestContext context, final boolean legacy) {
        context.runOnClient(
                client -> {
                    final String[] sounds = {
                        "entity.player.attack.strong",
                        "entity.fishing_bobber.throw",
                        "entity.fishing_bobber.retrieve",
                        "entity.player.hurt"
                    };
                    final boolean cached =
                            client.getSoundManager()
                                            .getSoundEvent(
                                                    net.minecraft.resources.Identifier
                                                            .fromNamespaceAndPath(
                                                                    "brainage_combat_companion",
                                                                    "legacy_hurt"))
                                    != null;
                    final String[] replacements = {
                        "intentionally_empty",
                        cached ? "legacy_throw" : "entity.snowball.throw",
                        "intentionally_empty",
                        cached ? "legacy_hurt" : "entity.player.hurt"
                    };
                    for (int i = 0; i < sounds.length; i++) {
                        PacketAudit.lastSound = null;
                        client.getSoundManager()
                                .play(
                                        net.minecraft.client.resources.sounds.SimpleSoundInstance
                                                .forUI(
                                                        net.minecraft.core.Holder.direct(
                                                                net.minecraft.sounds.SoundEvent
                                                                        .createVariableRangeEvent(
                                                                                net.minecraft
                                                                                        .resources
                                                                                        .Identifier
                                                                                        .withDefaultNamespace(
                                                                                                sounds[
                                                                                                        i]))),
                                                        1.0F,
                                                        1.0F));
                        check(
                                PacketAudit.lastSound != null
                                        && PacketAudit.lastSound
                                                .getPath()
                                                .equals(legacy ? replacements[i] : sounds[i]),
                                "Submitted sound did not follow the cosmetic-only setting: "
                                        + sounds[i]);
                    }
                });
    }
}
