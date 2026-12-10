package io.github.brainage04.brainage_combat_companion;

import java.io.InputStream;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jetbrains.annotations.Nullable;

/** How the companion's built-in resource packs present themselves on the Resource Packs screen. */
final class CompanionPacks {
    private static final String ICONS = "/assets/brainage_combat_companion/pack/";

    private CompanionPacks() {}

    /**
     * A pack description that shows its full text on hover. The pack list cuts a description off
     * after two lines and vanilla only shows a tooltip for text that carries a hover event.
     */
    static Component description(final String text) {
        return Component.literal(text)
                .withStyle(
                        style ->
                                style.withHoverEvent(
                                        new HoverEvent.ShowText(Component.literal(text))));
    }

    /**
     * The bundled icon {@code name} when the pack list asks for {@code pack.png}, else {@code
     * null}.
     */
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
