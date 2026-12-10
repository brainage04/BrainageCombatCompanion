package io.github.brainage04.brainage_combat_companion;

import io.github.brainage04.brainage_combat.protocol.CombatProtocol;
import io.github.brainage04.brainage_combat.protocol.CombatShapePayload;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;

/** Physical dimensions follow the server's complete per-world agreement, not cosmetic settings. */
public final class LegacySneakShape {
    private static IntSet entities = IntSets.EMPTY_SET;
    private static ClientLevel level;

    private LegacySneakShape() {}

    public static boolean enabled(final Entity entity) {
        final var client = Minecraft.getInstance();
        return entity.level() == level
                && CombatCompanion.POLICY.agreed()
                && (entity != client.player || CombatCompanion.POLICY.legacy())
                && entities.contains(entity.getId());
    }

    public static void receive(final CombatShapePayload payload) {
        final var client = Minecraft.getInstance();
        if (payload.version() != CombatProtocol.VERSION
                || !CombatCompanion.POLICY.agreed()
                || client.level == null) {
            reset();
            return;
        }
        final IntSet previous = entities;
        final ClientLevel previousLevel = level;
        entities =
                payload.entityIds().length == 0
                        ? IntSets.EMPTY_SET
                        : new IntOpenHashSet(payload.entityIds());
        level = client.level;
        refresh(previousLevel, previous);
        if (previousLevel != level) {
            refresh(level, entities);
        } else {
            for (var iterator = entities.iterator(); iterator.hasNext(); ) {
                final int id = iterator.nextInt();
                if (!previous.contains(id)) {
                    refresh(level, id);
                }
            }
        }
    }

    public static void reset() {
        final IntSet previous = entities;
        final ClientLevel previousLevel = level;
        entities = IntSets.EMPTY_SET;
        level = null;
        refresh(previousLevel, previous);
    }

    private static void refresh(final ClientLevel world, final IntSet ids) {
        if (world == null) {
            return;
        }
        for (var iterator = ids.iterator(); iterator.hasNext(); ) {
            refresh(world, iterator.nextInt());
        }
    }

    private static void refresh(final ClientLevel world, final int id) {
        final Entity entity = world.getEntity(id);
        if (entity != null) {
            entity.refreshDimensions();
        }
    }
}
