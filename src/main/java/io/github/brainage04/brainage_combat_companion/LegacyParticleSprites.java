package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.AbstractPackMetadataResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Restores the one missing vanilla critical-sprite pixel in a separate runtime texture.
 *
 * <p>The sprite is generated on demand, from the installed vanilla texture, the first time a
 * resource reload asks this pack for it, and is served from the pack itself. Nothing is generated
 * before the pack is read, nothing is generated at all while the particle cosmetic is unused, and a
 * failure (a missing vanilla texture, an unwritable cache directory, a locked file) only logs: the
 * pack then contributes no sprite and the caller keeps the modern one.
 */
public final class LegacyParticleSprites {
    private static final Logger LOGGER = LoggerFactory.getLogger("BrainageCombatCompanion");
    private static final String NAMESPACE = "brainage_combat_companion";
    private static final Identifier CRITICAL =
            Identifier.fromNamespaceAndPath(NAMESPACE, "legacy_critical_hit");
    private static final String SPRITE = "textures/particle/legacy_critical_hit.png";
    private static final String VANILLA = "/assets/minecraft/textures/particle/critical_hit.png";
    private static final int MISSING_PIXEL_X = 6;
    private static final int MISSING_PIXEL_Y = 5;
    private static volatile boolean generated;
    private static volatile boolean failed;
    private static volatile @Nullable Path sprite;

    public static final RepositorySource SOURCE = consumer -> consumer.accept(createPack());

    private LegacyParticleSprites() {}

    /**
     * The historical critical sprite, or {@code null} when it could not be generated; callers then
     * keep the sprite the installed resources provide.
     */
    public static @Nullable TextureAtlasSprite critical() {
        if (failed || !generated) {
            return null;
        }
        return Minecraft.getInstance()
                .getAtlasManager()
                .getAtlasOrThrow(AtlasIds.PARTICLES)
                .getSprite(CRITICAL);
    }

    /** The generated sprite file, producing it once; {@code null} after a failure. */
    private static @Nullable Path sprite() {
        if (failed) {
            return null;
        }
        final Path known = sprite;
        if (known != null) {
            return known;
        }
        synchronized (LegacyParticleSprites.class) {
            if (failed) {
                return null;
            }
            if (sprite != null) {
                return sprite;
            }
            try {
                sprite = generate();
                generated = true;
            } catch (IOException | RuntimeException exception) {
                failed = true;
                LOGGER.warn(
                        "Cannot generate the historical critical particle sprite; keeping the installed one.",
                        exception);
                return null;
            }
            return sprite;
        }
    }

    private static Path generate() throws IOException {
        final Path directory =
                FabricLoader.getInstance()
                        .getGameDir()
                        .resolve("cache/brainage-combat-companion/legacy-particles");
        final Path target = directory.resolve(SPRITE);
        try (InputStream input = LegacyParticleSprites.class.getResourceAsStream(VANILLA)) {
            if (input == null) {
                throw new IOException("The installed vanilla critical_hit sprite is missing");
            }
            try (NativeImage image = NativeImage.read(input)) {
                patch(image);
                Files.createDirectories(target.getParent());
                final Path temporary =
                        Files.createTempFile(target.getParent(), "legacy_critical_hit", ".png");
                try {
                    image.writeToFile(temporary);
                    Files.move(
                            temporary,
                            target,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } finally {
                    Files.deleteIfExists(temporary);
                }
            }
        }
        return target;
    }

    /** Both historical 8x8 tiles contain this opaque white pixel; the modern one omits it. */
    static void patch(final NativeImage image) {
        image.setPixel(MISSING_PIXEL_X, MISSING_PIXEL_Y, 0xFFFFFFFF);
    }

    private static Pack createPack() {
        return new Pack(
                new PackLocationInfo(
                        NAMESPACE + ":legacy_particles",
                        Component.literal("Skyport historical particles"),
                        PackSource.BUILT_IN,
                        Optional.empty()),
                new Pack.ResourcesSupplier() {
                    @Override
                    public PackResources openMetadata(final PackLocationInfo location) {
                        return new SpriteResources(location);
                    }

                    @Override
                    public Stream<PackResources> openResources(
                            final PackLocationInfo location, final Pack.Metadata metadata) {
                        return Stream.of(new SpriteResources(location));
                    }
                },
                new Pack.Metadata(
                        CompanionPacks.description(
                                "1.8-style critical hit particles, generated at runtime from the vanilla particle"
                                        + " textures already installed in this game; nothing is downloaded."),
                        PackCompatibility.COMPATIBLE,
                        FeatureFlagSet.of(),
                        List.of()),
                new PackSelectionConfig(true, Pack.Position.TOP, true));
    }

    /**
     * Serves exactly one generated texture; every other request falls through to the other packs.
     */
    private static final class SpriteResources extends AbstractPackMetadataResources
            implements PackResources {
        private SpriteResources(final PackLocationInfo location) {
            super(location);
        }

        @Override
        public @Nullable IoSupplier<InputStream> getRootResource(final String... path) {
            return CompanionPacks.icon("legacy_particles", path);
        }

        @Override
        public @Nullable IoSupplier<InputStream> getResource(
                final PackType type, final Identifier location) {
            if (type != PackType.CLIENT_RESOURCES
                    || !location.getNamespace().equals(NAMESPACE)
                    || !location.getPath().equals(SPRITE)) {
                return null;
            }
            final Path file = sprite();
            return file == null ? null : IoSupplier.create(file);
        }

        @Override
        public void listResources(
                final PackType type,
                final String namespace,
                final String directory,
                final ResourceOutput output) {
            if (type != PackType.CLIENT_RESOURCES
                    || !namespace.equals(NAMESPACE)
                    || !(directory.isEmpty()
                            || directory.equals("textures")
                            || directory.equals("textures/particle"))) {
                return;
            }
            final Path file = sprite();
            if (file != null) {
                output.accept(
                        Identifier.fromNamespaceAndPath(NAMESPACE, SPRITE),
                        IoSupplier.create(file));
            }
        }

        @Override
        public Set<String> getNamespaces(final PackType type) {
            return type == PackType.CLIENT_RESOURCES ? Set.of(NAMESPACE) : Set.of();
        }

        @Override
        public void close() {}
    }
}
