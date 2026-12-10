package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Melee weapons added after 1.8 must take the same 1.7 held and swing poses as the iron sword in an
 * agreed 1.7 match. Captures first-person idle, swing and block frames and third-person idle and
 * swing frames for each weapon, with the vanilla textures and, when {@code
 * companion.weaponPosePack} names a resource pack zip, again with that pack, then checks that the
 * 1.7 hand pose took each one. The trident is the control: its in-hand model is a 3D special model
 * with no 1.7 counterpart, and the flat 1.7 transform pushes its prongs out of view, so it keeps
 * the modern pose.
 */
@SuppressWarnings("UnstableApiUsage")
public final class LegacyWeaponPoseClientGameTest implements FabricClientGameTest {
    private static final Item[] WEAPONS = {
        Items.IRON_SWORD,
        Items.COPPER_SWORD,
        Items.NETHERITE_SWORD,
        Items.COPPER_AXE,
        Items.NETHERITE_AXE,
        Items.MACE,
        Items.IRON_SPEAR,
        Items.TRIDENT
    };

    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy weapon poses",
                server -> {
                    server.runOnServer(LegacyWeaponPoseClientGameTest::prepareArena);
                    context.waitTicks(10);
                    context.runOnClient(
                            client -> {
                                CombatCompanion.CONFIG.reset();
                                CombatCompanion.POLICY.receive(
                                        new CombatStatePayload(
                                                CombatProtocol.VERSION, "1.7", true, true));
                            });
                    check(
                            context.computeOnClient(
                                    client -> CombatCompanion.POLICY.mode().equals("1.7")),
                            "The client did not take mode 1.7");
                    RenderEvidence.prepareCapture(context);
                    String wrong = capture(context, server, "vanilla");
                    final String pack = System.getProperty("companion.weaponPosePack");
                    if (pack != null) {
                        final String id = enablePack(context, Path.of(pack));
                        wrong += capture(context, server, "pack");
                        disablePack(context, id);
                    }
                    check(
                            wrong.isEmpty(),
                            "These weapons took the wrong hand pose in a 1.7 match:" + wrong);
                });
    }

    /** A survival player on a smooth stone floor with open air ahead. */
    private static void prepareArena(final MinecraftServer server) {
        final var player = server.getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(0.5, 100, 0.5);
        final var level = player.level();
        for (BlockPos pos : BlockPos.betweenClosed(-5, 99, -5, 5, 102, 5)) {
            level.setBlock(
                    pos,
                    pos.getY() == 99
                            ? Blocks.SMOOTH_STONE.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(),
                    3);
        }
    }

    /** Captures every weapon and returns the ones whose hand pose is not the expected one. */
    private static String capture(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String textures) {
        final StringBuilder wrong = new StringBuilder();
        for (Item weapon : WEAPONS) {
            final String name = BuiltInRegistries.ITEM.getKey(weapon).getPath();
            final String prefix = "weapon-" + textures + "-" + name;
            server.runOnServer(
                    mc -> {
                        final var player = mc.getPlayerList().getPlayers().getFirst();
                        player.stopUsingItem();
                        player.getInventory().clearContent();
                        player.getInventory().setSelectedSlot(0);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
                    });
            context.runOnClient(
                    client -> {
                        client.options.setCameraType(CameraType.FIRST_PERSON);
                        client.player.setYRot(0);
                        client.player.setXRot(12);
                    });
            context.waitFor(client -> client.player.getMainHandItem().is(weapon));
            context.waitTicks(12);
            final boolean legacyPose =
                    context.computeOnClient(
                            client ->
                                    LegacyHandPose.applies(
                                            client.player,
                                            InteractionHand.MAIN_HAND,
                                            client.player.getMainHandItem()));
            if (legacyPose == (weapon == Items.TRIDENT)) {
                wrong.append(' ').append(textures).append('/').append(name);
                wrong.append(legacyPose ? "=1.7" : "=modern");
            }
            RenderEvidence.shot(context, prefix + "-fp-idle");
            swing(context);
            RenderEvidence.shot(context, prefix + "-fp-swing");
            context.waitTicks(12);
            if (weapon.getDefaultInstance().is(net.minecraft.tags.ItemTags.SWORDS)) {
                // The held use key stands in for the block pose of a 1.7 sword.
                context.getInput().holdKey(options -> options.keyUse);
                context.waitTicks(3);
                RenderEvidence.shot(context, prefix + "-fp-block");
                context.getInput().releaseKey(options -> options.keyUse);
                context.waitTicks(6);
            }
            // The HUD would cover the held item; first person keeps it, since hiding it hides the
            // hand too.
            context.runOnClient(
                    client -> {
                        client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                        if (!client.gui.hud.isHidden()) {
                            client.gui.hud.toggle();
                        }
                    });
            context.waitTicks(4);
            RenderEvidence.shot(context, prefix + "-tp-idle");
            swing(context);
            RenderEvidence.shot(context, prefix + "-tp-swing");
            context.runOnClient(
                    client -> {
                        if (client.gui.hud.isHidden()) {
                            client.gui.hud.toggle();
                        }
                    });
            context.waitTicks(12);
        }
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        return wrong.toString();
    }

    /** One attack press at the air ahead; the shot follows the first swing tick. */
    private static void swing(final ClientGameTestContext context) {
        context.getInput().holdKey(options -> options.keyAttack);
        context.waitTick();
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTick();
    }

    private static String enablePack(final ClientGameTestContext context, final Path pack) {
        final String file = pack.getFileName().toString();
        context.runOnClient(
                client -> {
                    try {
                        final Path directory = client.getResourcePackDirectory();
                        Files.createDirectories(directory);
                        Files.copy(
                                pack, directory.resolve(file), StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException exception) {
                        throw new AssertionError("Cannot copy the pack " + pack, exception);
                    }
                    final var repository = client.getResourcePackRepository();
                    repository.reload();
                    check(
                            repository.addPack("file/" + file),
                            "The resource pack did not load: " + file);
                    client.options.updateResourcePacks(repository);
                });
        waitForReload(context);
        return "file/" + file;
    }

    private static void disablePack(final ClientGameTestContext context, final String id) {
        context.runOnClient(
                client -> {
                    final var repository = client.getResourcePackRepository();
                    repository.removePack(id);
                    client.options.updateResourcePacks(repository);
                });
        waitForReload(context);
    }

    private static void waitForReload(final ClientGameTestContext context) {
        context.waitTicks(2);
        context.waitFor(
                client -> client.gui.overlay() == null, ClientGameTestContext.DEFAULT_TIMEOUT * 4);
        context.waitTicks(10);
    }

    private static void check(final boolean condition, final String message) {
        CosmeticOnlyClientGameTest.check(condition, message);
    }
}
