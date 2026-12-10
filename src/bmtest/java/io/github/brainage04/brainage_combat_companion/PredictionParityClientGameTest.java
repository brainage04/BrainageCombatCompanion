package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** Observes the real packet-sending attack path before asynchronous server feedback can run. */
@SuppressWarnings("UnstableApiUsage")
public final class PredictionParityClientGameTest implements FabricClientGameTest {
    private record Scenario(
            String name,
            boolean sprint,
            int knockback,
            int sharpness,
            boolean airborne,
            boolean stationary) {}

    private static final Scenario[] SCENARIOS = {
        new Scenario("standing", false, 0, 0, false, false),
        new Scenario("sprinting", true, 0, 0, false, false),
        new Scenario("knockback-one", false, 1, 0, false, false),
        new Scenario("knockback-two", false, 2, 0, false, false),
        new Scenario("sprint-knockback-two", true, 2, 0, false, false),
        new Scenario("airborne-sprint-critical", true, 0, 0, true, false),
        new Scenario("sharpness", false, 0, 2, false, false),
        new Scenario("no-sweep", false, 0, 0, false, true)
    };

    @Override
    public void runTest(final ClientGameTestContext context) {
        final var fixture = new BmClientGameTest();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy attack prediction",
                server -> {
                    server.runOnServer(fixture::openMatch);
                    final var evidence =
                            context.computeOnClient(
                                    client ->
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-prediction.jsonl"));
                    try (var trace =
                            new PrintWriter(java.nio.file.Files.newBufferedWriter(evidence))) {
                        for (int mode : new int[] {1, 2, 0, -1}) {
                            final String name =
                                    mode == 1
                                            ? "1.8"
                                            : mode == 2 ? "1.7" : mode == 0 ? "26.3" : "unknown";
                            if (mode >= 0) {
                                server.runOnServer(mc -> fixture.reopenForMode(mc, mode));
                                context.waitFor(
                                        client -> CombatCompanion.POLICY.mode().equals(name));
                            } else {
                                context.runOnClient(client -> CombatCompanion.POLICY.reset());
                            }
                            // Every mode runs in its own match, so the opponent is a new entity.
                            final int targetId =
                                    server.computeOnServer(
                                            mc ->
                                                    mc.getPlayerList().getPlayers().stream()
                                                            .filter(
                                                                    player ->
                                                                            player.getGameProfile()
                                                                                    .name()
                                                                                    .equals(
                                                                                            "cc_opponent"))
                                                            .findFirst()
                                                            .orElseThrow()
                                                            .getId());
                            context.waitFor(client -> client.level.getEntity(targetId) != null);
                            for (Scenario scenario : SCENARIOS) {
                                observe(
                                        context,
                                        server,
                                        trace,
                                        name,
                                        mode == 1 || mode == 2,
                                        targetId,
                                        scenario);
                            }
                        }
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    } finally {
                        server.runOnServer(fixture::closeMatch);
                    }
                });
    }

    private static void observe(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final PrintWriter trace,
            final String mode,
            final boolean legacy,
            final int targetId,
            final Scenario scenario) {
        final ItemStack weapon =
                server.computeOnServer(
                        mc -> {
                            final var sword = new ItemStack(Items.DIAMOND_SWORD);
                            final var registry =
                                    mc.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                            if (scenario.knockback > 0) {
                                sword.enchant(
                                        registry.getOrThrow(Enchantments.KNOCKBACK),
                                        scenario.knockback);
                            }
                            if (scenario.sharpness > 0) {
                                sword.enchant(
                                        registry.getOrThrow(Enchantments.SHARPNESS),
                                        scenario.sharpness);
                            }
                            for (var player : mc.getPlayerList().getPlayers()) {
                                player.setHealth(20.0F);
                                player.damageCooldownTime = 0;
                                if (player.getId() != targetId) {
                                    player.setItemInHand(InteractionHand.MAIN_HAND, sword.copy());
                                }
                            }
                            return sword;
                        });
        context.runOnClient(
                client -> client.player.setItemInHand(InteractionHand.MAIN_HAND, weapon.copy()));
        context.waitFor(client -> client.player.getAttackStrengthScale(0.5F) > 0.9F);
        final var row =
                context.computeOnClient(
                        client -> {
                            final var player = client.player;
                            final Entity target = client.level.getEntity(targetId);
                            final Vec3 own =
                                    scenario.stationary ? Vec3.ZERO : new Vec3(0.3, 0.0, 0.4);
                            final Vec3 victim = new Vec3(0.1, 0.2, 0.3);
                            player.setDeltaMovement(own);
                            player.setSpeed(0.1F);
                            player.setYRot(0.0F);
                            player.setOnGround(!scenario.airborne);
                            player.fallDistance = scenario.airborne ? 1.0F : 0.0F;
                            player.setSprinting(scenario.sprint);
                            target.setDeltaMovement(victim);
                            target.setOnGround(false);
                            PredictionCapture.reset();
                            client.gameMode.attack(player, target);
                            final var observation = new JsonObject();
                            observation.addProperty("mode", mode);
                            observation.addProperty("case", scenario.name);
                            observation.add("attackerBefore", vector(own));
                            observation.add("attackerAfter", vector(player.getDeltaMovement()));
                            observation.add("targetBefore", vector(victim));
                            observation.add("targetAfter", vector(target.getDeltaMovement()));
                            observation.addProperty("sprintAfter", player.isSprinting());
                            observation.addProperty("critical", PredictionCapture.critical);
                            observation.addProperty("enchanted", PredictionCapture.enchanted);
                            observation.addProperty("sweep", PredictionCapture.sweep);
                            final int bonus = scenario.knockback + (scenario.sprint ? 1 : 0);
                            final boolean reset = legacy ? bonus > 0 : scenario.sprint;
                            final Vec3 expectedOwn = reset ? own.multiply(0.6, 1.0, 0.6) : own;
                            final Vec3 expectedVictim =
                                    legacy && reset
                                            ? victim.add(0.0, 0.1, bonus * 0.5F)
                                            : !legacy && reset
                                                    ? new Vec3(
                                                            victim.x * 0.5,
                                                            victim.y,
                                                            victim.z * 0.5 + 0.5)
                                                    : victim;
                            observation.add("expectedAttacker", vector(expectedOwn));
                            observation.add("expectedTarget", vector(expectedVictim));
                            final boolean expectedSprint = scenario.sprint && !reset;
                            final int expectedCritical = legacy && scenario.airborne ? 1 : 0;
                            final int expectedEnchanted = legacy && scenario.sharpness > 0 ? 1 : 0;
                            final boolean expectedSweep = !legacy && scenario.stationary;
                            final boolean matches =
                                    expectedOwn.equals(player.getDeltaMovement())
                                            && expectedVictim.equals(target.getDeltaMovement())
                                            && player.isSprinting() == expectedSprint
                                            && PredictionCapture.critical == expectedCritical
                                            && PredictionCapture.enchanted == expectedEnchanted
                                            && PredictionCapture.sweep == expectedSweep;
                            observation.addProperty("matches", matches);
                            return observation;
                        });
        trace.println(row);
        trace.flush();
        if (!row.get("matches").getAsBoolean()) {
            throw new AssertionError("Historical client attack prediction differs: " + row);
        }
    }

    private static JsonArray vector(final Vec3 movement) {
        final var result = new JsonArray();
        result.add(movement.x);
        result.add(movement.y);
        result.add(movement.z);
        return result;
    }
}
