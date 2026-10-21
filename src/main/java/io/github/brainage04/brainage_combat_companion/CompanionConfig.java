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
    private final EnumSet<Cosmetic> cosmetics = EnumSet.noneOf(Cosmetic.class);
    private boolean style17;
    private boolean downloadLegacySounds = true;
    private final Path path;

    public CompanionConfig(Path path) {
        this.path = path;
    }

    public void load() {
        reset();
        if (!Files.isRegularFile(path)) return;
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path)) {
            properties.load(reader);
            style17 = properties.getProperty("style", "1.8").equals("1.7");
            downloadLegacySounds =
                    Boolean.parseBoolean(properties.getProperty("downloadLegacySounds", "true"));
            for (Cosmetic feature : Cosmetic.values()) {
                if (properties.getProperty(feature.name(), "false").equals("true"))
                    cosmetics.add(feature);
            }
        } catch (IOException | IllegalArgumentException exception) {
            reset();
            LoggerFactory.getLogger("BrainageCombatCompanion")
                    .warn("Cannot read cosmetic config; all cosmetics remain off", exception);
        }
    }

    public void save() {
        Properties properties = new Properties();
        properties.setProperty("style", style17 ? "1.7" : "1.8");
        properties.setProperty("downloadLegacySounds", Boolean.toString(downloadLegacySounds));
        for (Cosmetic feature : Cosmetic.values())
            properties.setProperty(feature.name(), Boolean.toString(enabled(feature)));
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                properties.store(
                        writer,
                        "Other servers: cosmetics only. No server permissions are saved here.");
            }
        } catch (IOException exception) {
            LoggerFactory.getLogger("BrainageCombatCompanion")
                    .error("Cannot save cosmetic config", exception);
        }
    }

    public boolean enabled(Cosmetic feature) {
        return cosmetics.contains(feature);
    }

    public void toggle(Cosmetic feature) {
        if (!cosmetics.remove(feature)) cosmetics.add(feature);
    }

    public boolean style17() {
        return style17;
    }

    public void toggleStyle() {
        style17 = !style17;
    }

    public boolean downloadLegacySounds() {
        return downloadLegacySounds;
    }

    public void setDownloadLegacySounds(boolean enabled) {
        downloadLegacySounds = enabled;
    }

    public void reset() {
        cosmetics.clear();
        style17 = false;
    }
}
