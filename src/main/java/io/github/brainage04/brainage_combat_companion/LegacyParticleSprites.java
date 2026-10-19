package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.flag.FeatureFlagSet;

/** Restores the one missing vanilla critical-sprite pixel in a separate runtime texture. */
public final class LegacyParticleSprites {
    private static final Identifier CRITICAL =
            Identifier.fromNamespaceAndPath("brainage_combat_companion", "legacy_critical_hit");
    private static final Pack PACK = createPack();
    public static final RepositorySource SOURCE = consumer -> consumer.accept(PACK);

    private LegacyParticleSprites() {}

    public static TextureAtlasSprite critical() {
        return Minecraft.getInstance()
                .getAtlasManager()
                .getAtlasOrThrow(AtlasIds.PARTICLES)
                .getSprite(CRITICAL);
    }

    private static Pack createPack() {
        var cache =
                FabricLoader.getInstance()
                        .getConfigDir()
                        .resolve("brainage-combat-companion/legacy-particles");
        var target =
                cache.resolve(
                        "assets/brainage_combat_companion/textures/particle/legacy_critical_hit.png");
        try (var input =
                        Objects.requireNonNull(
                                LegacyParticleSprites.class.getResourceAsStream(
                                        "/assets/minecraft/textures/particle/critical_hit.png"));
                var image = NativeImage.read(input)) {
            // Both historical 8x8 tiles contain this opaque white pixel; 26.2 omits it.
            image.setPixel(6, 5, 0xFFFFFFFF);
            Files.createDirectories(target.getParent());
            image.writeToFile(target);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot prepare historical particle sprite", exception);
        }
        return new Pack(
                new PackLocationInfo(
                        "brainage_combat_companion:legacy_particles",
                        Component.literal("Brainage historical particles"),
                        PackSource.BUILT_IN,
                        Optional.empty()),
                new PathPackResources.PathResourcesSupplier(cache),
                new Pack.Metadata(
                        Component.literal(
                                "Historical particle correction generated from installed vanilla resources"),
                        PackCompatibility.COMPATIBLE,
                        FeatureFlagSet.of(),
                        List.of()),
                new PackSelectionConfig(true, Pack.Position.TOP, true));
    }
}
