package io.github.brainage04.brainage_combat_companion;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;

/** Optional, connection-policy-gated access to a locally verified historical sound bank. */
public final class LegacySounds {
    private static final String PACK_ID = "brainage_combat_companion:legacy_audio";
    private static final Identifier HURT = legacy("legacy_hurt");
    private static final Identifier THROW = legacy("legacy_throw");
    private static final Identifier PICKUP = legacy("legacy_pickup");
    private static final Identifier MODERN_THROW =
            Identifier.withDefaultNamespace("entity.snowball.throw");
    private static final Path CACHE =
            FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("brainage-combat-companion/legacy-audio");
    private static volatile Pack pack;
    public static final RepositorySource SOURCE =
            consumer -> {
                final Pack available = pack;
                if (available != null) {
                    consumer.accept(available);
                }
            };
    private static volatile boolean ready;
    private static volatile String failure;
    private static boolean started;
    private static final LegacyAudioPolicy.Notice NOTICE = new LegacyAudioPolicy.Notice();

    private LegacySounds() {}

    public static void tick(final Minecraft client) {
        if (!CombatCompanion.enabled(EnumCosmetic.SOUNDS)) {
            return;
        }
        if (!started) {
            started = true;
            // A server can make the legacy sounds part of an agreed match, but only this player's
            // own setting may start a Mojang download; without it an existing verified cache is
            // used and nothing is fetched.
            // Use the launcher's non-demo MSA identity, never credentials or account tokens.
            // Offline/demo identities may still use an existing verified cache.
            final boolean allowDownload =
                    LegacyAudioPolicy.canDownload(
                            CombatCompanion.CONFIG.downloadLegacySounds(),
                            client.isDemo(),
                            client.isOfflineDeveloperMode(),
                            client.getUser().getXuid(),
                            client.getUser().getProfileId());
            Thread.ofVirtual()
                    .name("brainage-legacy-audio")
                    .start(() -> prepare(client, allowDownload));
        }
        // Shown at most once per game launch; fail() always logs the cause to the client log.
        if (failure != null && client.player != null && NOTICE.claim()) {
            client.player.sendSystemMessage(
                    Component.literal(
                            "Brainage Combat Companion: historical audio is unavailable; using modern samples. "
                                    + failure));
        }
    }

    private static void prepare(final Minecraft client, final boolean allowDownload) {
        try {
            if (!LegacySoundAssets.prepare(CACHE, allowDownload)) {
                fail(
                        "No verified cache is available; downloads are disabled or the identity is offline/demo.",
                        null);
                return;
            }
            final var location =
                    new PackLocationInfo(
                            PACK_ID,
                            Component.literal("Skyport historical audio"),
                            PackSource.BUILT_IN,
                            Optional.empty());
            pack =
                    new Pack(
                            location,
                            new Pack.ResourcesSupplier() {
                                @Override
                                public PackMetadataResources openMetadata(
                                        final PackLocationInfo info) {
                                    return new AudioResources(info);
                                }

                                @Override
                                public Stream<PackResources> openResources(
                                        final PackLocationInfo info, final Pack.Metadata metadata) {
                                    return Stream.of(new AudioResources(info));
                                }
                            },
                            new Pack.Metadata(
                                    CompanionPacks.description(
                                            "1.8-style combat sounds (hurt, throw and pickup) from Mojang's own"
                                                    + " audio, downloaded and cached on this computer at runtime."),
                                    PackCompatibility.COMPATIBLE,
                                    FeatureFlagSet.of(),
                                    List.of()),
                            new PackSelectionConfig(true, Pack.Position.TOP, true));
            client.execute(
                    () -> {
                        client.getResourcePackRepository().reload();
                        client.getResourcePackRepository().addPack(PACK_ID);
                        client.reloadResourcePacks()
                                .whenComplete(
                                        (ignored, exception) -> {
                                            if (exception == null) {
                                                ready = true;
                                            } else {
                                                fail(
                                                        "The historical audio resource reload failed.",
                                                        exception);
                                            }
                                        });
                    });
        } catch (IOException | RuntimeException exception) {
            fail("The official audio download or cache verification failed.", exception);
        }
    }

    private static void fail(final String message, final Throwable exception) {
        failure = message;
        LoggerFactory.getLogger("BrainageCombatCompanion").warn(message, exception);
    }

    /** The verified cache directory, presented with the pack's own icon. */
    private static final class AudioResources extends PathPackResources {
        private AudioResources(final PackLocationInfo location) {
            super(location, CACHE);
        }

        @Override
        public @Nullable IoSupplier<InputStream> getRootResource(final String... path) {
            final IoSupplier<InputStream> icon = CompanionPacks.icon("legacy_audio", path);
            return icon != null ? icon : super.getRootResource(path);
        }
    }

    public static Identifier resolve(final Identifier original) {
        if (!CombatCompanion.enabled(EnumCosmetic.SOUNDS)
                || !original.getNamespace().equals("minecraft")) {
            return original;
        }
        final String path = original.getPath();
        if (path.startsWith("entity.player.attack.")
                || path.equals("entity.fishing_bobber.retrieve")) {
            return SoundManager.INTENTIONALLY_EMPTY_SOUND_LOCATION;
        }
        if (path.equals("entity.fishing_bobber.throw")) {
            return ready ? THROW : MODERN_THROW;
        }
        if (!ready) {
            return original;
        }
        if (path.startsWith("entity.player.hurt")) {
            return HURT;
        }
        if (path.equals("entity.snowball.throw") || path.equals("entity.egg.throw")) {
            return THROW;
        }
        if (path.equals("entity.item.pickup")) {
            return PICKUP;
        }
        return original;
    }

    private static Identifier legacy(final String path) {
        return Identifier.fromNamespaceAndPath("brainage_combat_companion", path);
    }
}
