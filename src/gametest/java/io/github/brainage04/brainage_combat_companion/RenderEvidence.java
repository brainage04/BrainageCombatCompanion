package io.github.brainage04.brainage_combat_companion;

import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

@SuppressWarnings("UnstableApiUsage")
public final class RenderEvidence {
    private static boolean modern;

    public static boolean emptyChargeFrame;

    private RenderEvidence() {}

    public static boolean hasModern() {
        return modern;
    }

    public static void capture(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String mode) {
        if (!CombatPolicy.legacyMode(mode)) {
            modern = true;
        }
        final String prefix = mode.replace('.', '_');
        server.runOnServer(
                mc -> {
                    final ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.SURVIVAL);
                    player.getInventory().clearContent();
                    player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
                    player.getInventory().setItem(1, new ItemStack(Items.BOW));
                    player.getInventory().setItem(2, new ItemStack(Items.FISHING_ROD));
                    player.getInventory().setItem(3, new ItemStack(Items.APPLE, 8));
                    player.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                    player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                    player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                    player.getFoodData().setFoodLevel(10);
                    player.setHealth(20);
                    player.teleportTo(0.5, 100, 0.5);
                    for (BlockPos pos : BlockPos.betweenClosed(-5, 99, -5, 5, 101, 5)) {
                        player.level()
                                .setBlock(
                                        pos,
                                        pos.getY() == 99
                                                ? Blocks.SMOOTH_STONE.defaultBlockState()
                                                : Blocks.AIR.defaultBlockState(),
                                        3);
                    }
                });
        context.runOnClient(
                client -> {
                    // film-setting: every compared picture starts in first person
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                    client.options
                            .attackIndicator()
                            // film-setting: every compared picture uses the crosshair indicator
                            .set(net.minecraft.client.AttackIndicatorStatus.CROSSHAIR);
                    client.player.setYRot(0);
                    client.player.setXRot(12);
                    client.player.getInventory().setSelectedSlot(0);
                    CombatCompanion.CONFIG.reset();
                });
        context.waitTicks(20);
        prepareCapture(context);
        shot(context, prefix + "-sword-idle");
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        shot(context, prefix + "-sword-swing-1");
        context.waitTicks(2);
        shot(context, prefix + "-sword-swing-3");
        context.waitTicks(8);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(3);
        shot(context, prefix + "-sword-block");
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        shot(context, prefix + "-block-hit-1");
        context.waitTicks(2);
        shot(context, prefix + "-block-hit-3");
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(8);
        select(context, 1);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(10);
        shot(context, prefix + "-bow-draw-10");
        context.waitTicks(10);
        shot(context, prefix + "-bow-draw-20");
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(4);
        select(context, 2);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(4);
        shot(context, prefix + "-rod-cast");
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyUse);
        shot(context, prefix + "-rod-retrieve");
        select(context, 3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(12);
        shot(context, prefix + "-eat-12");
        context.waitTicks(6);
        shot(context, prefix + "-eat-18");
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(3);
        select(context, 0);
        context.getInput().holdShift();
        context.waitTick();
        shot(context, prefix + "-sneak-first-tick");
        context.waitTicks(3);
        shot(context, prefix + "-sneak-settled");
        // film-setting: this picture shows the player from the front
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(context, prefix + "-sneak-body");
        context.getInput().releaseShift();
        context.waitTicks(3);
        server.runOnServer(
                mc -> {
                    final var player = mc.getPlayerList().getPlayers().getFirst();
                    player.damageCooldownTime = 0;
                    final var attacker = mc.getPlayerList().getPlayers().get(1);
                    player.hurtServer(
                            player.level(), player.damageSources().playerAttack(attacker), 2);
                });
        context.waitTick();
        shot(context, prefix + "-armour-hurt");
        // film-setting: put the view back
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        shot(context, prefix + "-hurt-tilt");
        context.waitTicks(15);
        context.runOnClient(client -> emptyChargeFrame = true);
        try {
            shot(context, prefix + "-cooldown-empty");
        } finally {
            context.runOnClient(client -> emptyChargeFrame = false);
        }
        server.runOnServer(
                mc ->
                        mc.getPlayerList()
                                .getPlayers()
                                .getFirst()
                                .setItemInHand(
                                        InteractionHand.OFF_HAND,
                                        new ItemStack(Items.GOLDEN_APPLE)));
        context.waitTicks(3);
        shot(context, prefix + "-offhand-preserved");
    }

    private static void select(final ClientGameTestContext context, final int slot) {
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
        context.waitTicks(6);
    }

    static void prepareCapture(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    // film-setting: every compared picture uses the same scale
                    client.options.guiScale().set(2);
                    client.resizeGui();
                    client.gui.hud.clearTitles();
                    client.gui.hud.getChat().clearMessages(false);
                    client.gui.toastManager().clear();
                });
    }

    static void shot(final ClientGameTestContext context, final String name) {
        final Path screenshot =
                context.takeScreenshot(
                        TestScreenshotOptions.of(name)
                                .disableCounterPrefix()
                                .withSize(1280, 720)
                                .withDestinationDir(
                                        Path.of(
                                                System.getProperty(
                                                        "companion.evidence",
                                                        "evidence/screenshots"))));
        try {
            final var image = javax.imageio.ImageIO.read(screenshot.toFile());
            if (image == null) {
                throw new AssertionError("Screenshot was not a decodable image: " + name);
            }
            final int first = image.getRGB(0, 0);
            for (int y = 0; y < image.getHeight(); y += 16) {
                for (int x = 0; x < image.getWidth(); x += 16) {
                    if (image.getRGB(x, y) != first) {
                        return;
                    }
                }
            }
            throw new AssertionError("Screenshot is blank; rendering did not complete: " + name);
        } catch (java.io.IOException exception) {
            throw new AssertionError("Cannot read captured screenshot " + name, exception);
        }
    }
}
