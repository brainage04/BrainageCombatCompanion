package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;

/** Test-only scripted sneak input and observations inside the real bot's simulation. */
public final class BotShapeSimulation {
    public static int entityId = -1;
    public static int ticks;
    public static JsonObject latest;

    private BotShapeSimulation() {}

    public static void observe(final ServerPlayer player) {
        if (player.getId() != entityId) {
            return;
        }
        latest = ShapeParityClientGameTest.shape(player);
        latest.addProperty("collisionHeight", player.getBoundingBox().getYsize());
        ticks++;
    }
}
