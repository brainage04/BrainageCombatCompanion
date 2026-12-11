package io.github.brainage04.brainage_combat_companion;

import java.io.InputStream;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jetbrains.annotations.Nullable;

final class CompanionPacks {
    private static final String ICONS = "/assets/brainage_combat_companion/pack/";

    private CompanionPacks() {}

    static Component description(final String text) {
        return Component.literal(text)
                .withStyle(
                        style ->
                                style.withHoverEvent(
                                        new HoverEvent.ShowText(Component.literal(text))));
    }

    static @Nullable IoSupplier<InputStream> icon(final String name, final String... path) {
        if (path.length != 1 || !path[0].equals("pack.png")) {
            return null;
        }
        final String resource = ICONS + name + ".png";
        return () ->
                Objects.requireNonNull(
                        CompanionPacks.class.getResourceAsStream(resource), resource);
    }
}
