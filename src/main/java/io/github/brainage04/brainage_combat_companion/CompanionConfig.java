package io.github.brainage04.brainage_combat_companion;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Properties;
import org.slf4j.LoggerFactory;

/** Local presentation and download preferences. Server capabilities are never persisted. */
public final class CompanionConfig {
    private final EnumSet<EnumCosmetic> cosmetics = EnumSet.noneOf(EnumCosmetic.class);
    private boolean style17;
    private boolean downloadLegacySounds;
    private final Path path;

    public CompanionConfig(final Path path) {
        this.path = path;
    }

    public void load() {
        this.reset();
        if (!Files.isRegularFile(this.path)) {
            return;
        }
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(this.path)) {
            properties.load(reader);
            this.style17 = properties.getProperty("style", "1.8").equals("1.7");
            this.downloadLegacySounds =
                    Boolean.parseBoolean(properties.getProperty("downloadLegacySounds", "false"));
            for (EnumCosmetic feature : EnumCosmetic.values()) {
                if (properties.getProperty(feature.name(), "false").equals("true")) {
                    this.cosmetics.add(feature);
                }
            }
        } catch (IOException | IllegalArgumentException exception) {
            this.reset();
            LoggerFactory.getLogger("BrainageCombatCompanion")
                    .warn("Cannot read cosmetic config; all cosmetics remain off", exception);
        }
    }

    public void save() {
        final Properties properties = new Properties();
        properties.setProperty("style", this.style17 ? "1.7" : "1.8");
        properties.setProperty("downloadLegacySounds", Boolean.toString(this.downloadLegacySounds));
        for (EnumCosmetic feature : EnumCosmetic.values()) {
            properties.setProperty(feature.name(), Boolean.toString(this.enabled(feature)));
        }
        try {
            Files.createDirectories(this.path.getParent());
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

    public boolean enabled(final EnumCosmetic feature) {
        return this.cosmetics.contains(feature);
    }

    public void toggle(final EnumCosmetic feature) {
        if (!this.cosmetics.remove(feature)) {
            this.cosmetics.add(feature);
        }
    }

    public boolean style17() {
        return this.style17;
    }

    public void toggleStyle() {
        this.style17 = !this.style17;
    }

    public boolean downloadLegacySounds() {
        return this.downloadLegacySounds;
    }

    public void setDownloadLegacySounds(final boolean enabled) {
        this.downloadLegacySounds = enabled;
    }

    public void reset() {
        this.cosmetics.clear();
        this.style17 = false;
    }
}
