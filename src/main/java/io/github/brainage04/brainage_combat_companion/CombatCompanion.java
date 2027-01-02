package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.BoatDropSpeedPayload;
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
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

public final class CombatCompanion implements ClientModInitializer {
    public static final CombatPolicy POLICY = new CombatPolicy();
    public static final CompanionConfig CONFIG =
            new CompanionConfig(
                    FabricLoader.getInstance()
                            .getConfigDir()
                            .resolve("brainage-combat-companion.properties"));

    public static boolean enabled(final EnumCosmetic feature) {
        return POLICY.enabled(feature, CONFIG);
    }

    public static boolean legacyModelAnimations() {
        return enabled(EnumCosmetic.ITEM_POSITIONS)
                || enabled(EnumCosmetic.BLOCK_HIT)
                || enabled(EnumCosmetic.SNEAK);
    }

    static Component error(final Component message) {
        return Component.literal("[Brainage Combat Companion] ")
                .withStyle(ChatFormatting.GRAY)
                .append(message.copy().withStyle(ChatFormatting.RED));
    }

    public static void resetConnection() {
        POLICY.reset();
        LegacySneakShape.reset();
        BoatDropSpeed.reset();
    }

    @Override
    public void onInitializeClient() {
        CONFIG.load();
        ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, client) -> {
                    resetConnection();
                    if (!CONFIG.readable() && client.player != null) {
                        client.player.sendSystemMessage(error(CONFIG.unreadableMessage()));
                    }
                });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> resetConnection());
        ClientPlayNetworking.registerGlobalReceiver(
                CombatStatePayload.TYPE,
                (payload, context) -> {
                    POLICY.receive(payload);
                    if (!POLICY.agreed()) {
                        LegacySneakShape.reset();
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                CombatShapePayload.TYPE, (payload, context) -> LegacySneakShape.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(
                BoatDropSpeedPayload.TYPE, (payload, context) -> BoatDropSpeed.receive(payload));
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
        final KeyMapping settings =
                KeyMappingHelper.registerKeyMapping(CompanionKeys.settingsMapping());
        ClientTickEvents.END_CLIENT_TICK.register(
                client -> {
                    LegacySounds.tick(client);
                    while (settings.consumeClick()) {
                        client.gui.setScreen(new CompanionScreen(client.gui.screen()));
                    }
                });
    }
}
