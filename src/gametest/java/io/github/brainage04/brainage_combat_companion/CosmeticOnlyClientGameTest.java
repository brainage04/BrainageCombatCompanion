package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

@SuppressWarnings("UnstableApiUsage")
public final class CosmeticOnlyClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        check(
                !FabricLoader.getInstance().isModLoaded("brainage_minigames"),
                "Non-BM control accidentally loaded BM");
        ClientGameTestServers.withDedicatedServer(
                context,
                localServerProperties(),
                "Local non-BM cosmetic isolation",
                server -> {
                    server.runOnServer(
                            mc -> {
                                var player = mc.getPlayerList().getPlayers().getFirst();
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
                                for (Cosmetic feature : Cosmetic.values())
                                    check(
                                            !CombatCompanion.enabled(feature),
                                            "Cosmetics defaulted on");
                            });
                    for (int pass = 0; pass <= Cosmetic.values().length; pass++) {
                        final int index = pass;
                        context.runOnClient(
                                client -> {
                                    CombatCompanion.CONFIG.reset();
                                    if (index > 0)
                                        CombatCompanion.CONFIG.toggle(Cosmetic.values()[index - 1]);
                                    check(
                                            !CombatCompanion.POLICY.noAttackCooldown(),
                                            "Cosmetic granted gameplay permission");
                                    ItemStack bow = client.player.getMainHandItem();
                                    bow.set(DataComponents.MINIMUM_ATTACK_CHARGE, 1.0F);
                                    client.player.resetAttackStrengthTicker();
                                    check(
                                            client.player.cannotAttackWithItem(bow, 0),
                                            "Cosmetic bypassed real charge gate");
                                    bow.remove(DataComponents.MINIMUM_ATTACK_CHARGE);
                                });
                        verifySoundMapping(
                                context,
                                index > 0 && Cosmetic.values()[index - 1] == Cosmetic.SOUNDS);
                        context.getInput().holdMouse(1);
                        context.waitTicks(3);
                        context.runOnClient(
                                client -> {
                                    check(
                                            client.player.isUsingItem(),
                                            "Control did not start bow use");
                                    PacketAudit.reset();
                                });
                        context.getInput().holdMouse(0);
                        context.waitTick();
                        context.getInput().releaseMouse(0);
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
                        context.getInput().releaseMouse(1);
                        context.waitTicks(3);
                    }
                    context.runOnClient(client -> CombatCompanion.CONFIG.reset());
                    RenderEvidence.prepareCapture(context);
                    RenderEvidence.shot(context, "nonbm-defaults-off");
                    context.runOnClient(client -> client.gui.setScreen(new CompanionScreen(null)));
                    RenderEvidence.shot(context, "nonbm-settings");
                    context.runOnClient(client -> client.gui.screen().onClose());
                });
        context.runOnClient(
                client -> check(!CombatCompanion.POLICY.agreed(), "Disconnect retained authority"));
    }

    static java.util.Properties localServerProperties() {
        var properties = ClientGameTestServers.flatServerProperties();
        properties.setProperty("server-ip", "127.0.0.1");
        properties.setProperty("online-mode", "false");
        properties.setProperty("enforce-secure-profile", "false");
        return properties;
    }

    static void verifySoundMapping(ClientGameTestContext context, boolean legacy) {
        context.runOnClient(
                client -> {
                    String[] sounds = {
                        "entity.player.attack.strong",
                        "entity.fishing_bobber.throw",
                        "entity.fishing_bobber.retrieve",
                        "entity.player.hurt"
                    };
                    boolean cached =
                            client.getSoundManager()
                                            .getSoundEvent(
                                                    net.minecraft.resources.Identifier
                                                            .fromNamespaceAndPath(
                                                                    "brainage_combat_companion",
                                                                    "legacy_hurt"))
                                    != null;
                    String[] replacements = {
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
                                                        net.minecraft.sounds.SoundEvent
                                                                .createVariableRangeEvent(
                                                                        net.minecraft.resources
                                                                                .Identifier
                                                                                .withDefaultNamespace(
                                                                                        sounds[i])),
                                                        1));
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

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
