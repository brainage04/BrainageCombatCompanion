package io.github.brainage04.brainage_combat_companion;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Properties;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

public final class CompanionConfig {
    private final EnumSet<EnumCosmetic> cosmetics = EnumSet.noneOf(EnumCosmetic.class);
    private boolean downloadLegacySounds;
    private final Path path;
    private boolean readable = true;

    public CompanionConfig(final Path path) {
        this.path = path;
    }

    public void load() {
        this.reset();
        this.downloadLegacySounds = false;
        this.readable = true;
        if (!Files.isRegularFile(this.path)) {
            this.readable = Files.notExists(this.path);
            return;
        }
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(this.path)) {
            properties.load(reader);
            this.downloadLegacySounds =
                    Boolean.parseBoolean(
                            properties.getProperty("downloadLegacySounds", "false").trim());
            for (EnumCosmetic feature : EnumCosmetic.values()) {
                if (Boolean.parseBoolean(properties.getProperty(feature.name(), "false").trim())) {
                    this.cosmetics.add(feature);
                }
            }
        } catch (IOException | IllegalArgumentException exception) {
            this.reset();
            this.downloadLegacySounds = false;
            this.readable = false;
            LoggerFactory.getLogger("BrainageCombatCompanion")
                    .warn("Cannot read cosmetic config; all cosmetics remain off", exception);
        }
    }

    /** False when the file could not be read. It is then never written. */
    public boolean readable() {
        return this.readable;
    }

    public void save() {
        if (!this.readable) {
            return;
        }
        final Properties properties = new Properties();
        properties.setProperty("downloadLegacySounds", Boolean.toString(this.downloadLegacySounds));
        for (EnumCosmetic feature : EnumCosmetic.values()) {
            properties.setProperty(feature.name(), Boolean.toString(this.enabled(feature)));
        }
        try {
            final Path parent = this.path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(this.path)) {
                properties.store(
                        writer,
                        "Other servers: cosmetics only. No server permissions are saved here.");
            }
        } catch (IOException exception) {
            LoggerFactory.getLogger("BrainageCombatCompanion")
                    .error("Cannot save cosmetic config", exception);
        }
    }

    public Component unreadableMessage() {
        final Path fileName = this.path.getFileName();
        return Component.translatable(
                "message.brainage_combat_companion.settings_unreadable",
                fileName == null ? this.path.toString() : fileName.toString());
    }

    public boolean enabled(final EnumCosmetic feature) {
        return this.cosmetics.contains(feature);
    }

    public void toggle(final EnumCosmetic feature) {
        if (!this.cosmetics.remove(feature)) {
            this.cosmetics.add(feature);
        }
    }

    public boolean downloadLegacySounds() {
        return this.downloadLegacySounds;
    }

    public void setDownloadLegacySounds(final boolean enabled) {
        this.downloadLegacySounds = enabled;
    }

    public void reset() {
        this.cosmetics.clear();
    }
}
