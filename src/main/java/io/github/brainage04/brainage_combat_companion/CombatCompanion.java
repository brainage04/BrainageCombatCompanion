package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatShapePayload;
import io.github.brainage04.brainage_combat.protocol.CombatStatePayload;
import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import io.github.brainage04.brainage_combat.protocol.CombatVelocityPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class CombatCompanion implements ClientModInitializer {
    public static final CombatPolicy POLICY = new CombatPolicy();
    public static final CompanionConfig CONFIG =
            new CompanionConfig(
                    FabricLoader.getInstance()
                            .getConfigDir()
                            .resolve("brainage-combat-companion.properties"));

    public static boolean enabled(Cosmetic feature) {
        return POLICY.enabled(feature, CONFIG);
    }

    public static boolean style17() {
        return POLICY.style17(CONFIG);
    }

    public static boolean legacyModelAnimations() {
        return enabled(Cosmetic.ITEM_POSITIONS)
                || enabled(Cosmetic.BLOCK_HIT)
                || enabled(Cosmetic.SNEAK);
    }

    public static void resetConnection() {
        POLICY.reset();
        LegacySneakShape.reset();
        LegacySounds.resetWarning();
    }

    @Override
    public void onInitializeClient() {
        CONFIG.load();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> resetConnection());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> resetConnection());
        ClientPlayNetworking.registerGlobalReceiver(
                CombatStatePayload.TYPE,
                (payload, context) -> {
                    POLICY.receive(payload);
                    if (!POLICY.agreed()) LegacySneakShape.reset();
                });
        ClientPlayNetworking.registerGlobalReceiver(
                CombatShapePayload.TYPE, (payload, context) -> LegacySneakShape.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(
                CombatTrackingPayload.TYPE,
                (payload, context) -> LegacyRemoteTracking.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(
                CombatVelocityPayload.TYPE,
                (payload, context) -> {
                    if (POLICY.legacy()
                            && payload.version() == CombatProtocol.VERSION
                            && payload.entityId() == context.player().getId()) {
                        context.player().lerpMotion(payload.movement());
                    }
                });
        KeyMapping settings =
                KeyMappingHelper.registerKeyMapping(
                        new KeyMapping(
                                "key.brainage_combat_companion.settings",
                                GLFW.GLFW_KEY_UNKNOWN,
                                KeyMapping.Category.register(
                                        Identifier.fromNamespaceAndPath(
                                                "brainage_combat_companion", "settings"))));
        ClientTickEvents.END_CLIENT_TICK.register(
                client -> {
                    LegacySounds.tick(client);
                    while (settings.consumeClick())
                        client.gui.setScreen(new CompanionScreen(client.gui.screen()));
                });
    }
}
