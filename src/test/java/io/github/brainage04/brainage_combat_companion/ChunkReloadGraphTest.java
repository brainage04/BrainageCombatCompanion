package io.github.brainage04.brainage_combat_companion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Drives the real vanilla {@code ClientChunkCache.Storage} load tracking and the real {@code
 * SectionOcclusionGraph.updateLoadedChunks} the way {@code LevelExtractor} does: the active
 * buffer's sets are read, the buffers are flipped, and the graph applies the sets it was handed.
 * Under the loader's JUnit launcher the companion mixin applies, so these fail on vanilla.
 */
class ChunkReloadGraphTest {
    private static final int X = 7;
    private static final int Z = -3;

    private static Object unsafe;
    private static Method allocateInstance;
    private static Class<?> storageClass;
    private static Method onChunkRemoved;
    private static Method onChunkAdded;
    private static Field cacheStorage;
    private static Field graphLoadedChunks;

    private ClientChunkCache cache;
    private SectionOcclusionGraph graph;
    private Object storage;

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        final Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        final Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = theUnsafe.get(null);
        allocateInstance = unsafeClass.getMethod("allocateInstance", Class.class);
        storageClass = Class.forName("net.minecraft.client.multiplayer.ClientChunkCache$Storage");
        onChunkRemoved = storageClass.getDeclaredMethod("onChunkRemoved", LevelChunk.class);
        onChunkAdded = storageClass.getDeclaredMethod("onChunkAdded", LevelChunk.class);
        onChunkRemoved.setAccessible(true);
        onChunkAdded.setAccessible(true);
        cacheStorage = ClientChunkCache.class.getDeclaredField("storage");
        cacheStorage.setAccessible(true);
        graphLoadedChunks = SectionOcclusionGraph.class.getDeclaredField("loadedChunks");
        graphLoadedChunks.setAccessible(true);
    }

    @BeforeEach
    void freshCacheAndGraph() throws ReflectiveOperationException {
        // The Storage constructor only keeps the outer cache; no level is needed for load tracking.
        this.cache = allocate(ClientChunkCache.class);
        final Constructor<?> constructor =
                storageClass.getDeclaredConstructor(ClientChunkCache.class, int.class);
        constructor.setAccessible(true);
        this.storage = constructor.newInstance(this.cache, 8);
        cacheStorage.set(this.cache, this.storage);
        this.graph = new SectionOcclusionGraph();
    }

    @Test
    void removeThenReloadInOneBufferKeepsTheChunkInTheGraph() throws ReflectiveOperationException {
        this.load(X, Z);
        this.extract();
        assertTrue(this.graphHas(X, Z));

        this.unload(X, Z);
        this.load(X, Z);
        assertFalse(this.cache.removedLoadedChunks().contains(ChunkPos.pack(X, Z)));
        assertTrue(this.cache.addedLoadedChunks().contains(ChunkPos.pack(X, Z)));
        this.extract();

        assertTrue(this.graphHas(X, Z), "a chunk reloaded after its removal must stay loaded");
    }

    @Test
    void loadThenRemoveInOneBufferLeavesTheChunkAbsent() throws ReflectiveOperationException {
        this.load(X, Z);
        this.unload(X, Z);
        assertTrue(this.cache.removedLoadedChunks().contains(ChunkPos.pack(X, Z)));
        assertFalse(this.cache.addedLoadedChunks().contains(ChunkPos.pack(X, Z)));
        this.extract();
        assertFalse(this.graphHas(X, Z), "a chunk removed after its load must be absent");

        this.load(X, Z);
        this.extract();
        assertTrue(this.graphHas(X, Z));
        this.unload(X, Z);
        this.load(X, Z);
        this.unload(X, Z);
        this.extract();
        assertFalse(this.graphHas(X, Z), "the last of remove, load, remove must win");
    }

    @Test
    void repeatedCyclesInOneBufferFollowTheLastEvent() throws ReflectiveOperationException {
        this.load(X, Z);
        this.extract();
        for (int cycle = 0; cycle < 6; cycle++) {
            this.unload(X, Z);
            this.load(X, Z);
        }
        this.extract();
        assertTrue(this.graphHas(X, Z), "six remove/load cycles end loaded");

        for (int cycle = 0; cycle < 6; cycle++) {
            this.unload(X, Z);
            this.load(X, Z);
        }
        this.unload(X, Z);
        this.extract();
        assertFalse(this.graphHas(X, Z), "six remove/load cycles then a removal end absent");
    }

    @Test
    void anEventIsNeverCancelledAfterItsBufferWasHandedToTheGraph()
            throws ReflectiveOperationException {
        this.load(X, Z);
        this.extract();

        this.unload(X, Z);
        final LongOpenHashSet handedOffRemovals = this.cache.removedLoadedChunks();
        final LongOpenHashSet handedOffLoads = this.cache.addedLoadedChunks();
        this.cache.flipUpdateTrackingSets();
        this.load(X, Z);

        assertTrue(
                handedOffRemovals.contains(ChunkPos.pack(X, Z)),
                "a later reload must not edit the buffer already handed to the extractor");
        assertFalse(handedOffLoads.contains(ChunkPos.pack(X, Z)));
        this.graph.updateLoadedChunks(handedOffLoads, handedOffRemovals);
        assertFalse(this.graphHas(X, Z), "the earlier buffer's removal applies on its own");
        this.extract();
        assertTrue(this.graphHas(X, Z), "the reload in the next buffer wins");
    }

    @Test
    void removalInTheNextBufferWinsOverTheLoadInTheEarlierOne()
            throws ReflectiveOperationException {
        this.load(X, Z);
        this.extract();
        assertTrue(this.graphHas(X, Z));
        this.unload(X, Z);
        this.extract();
        assertFalse(this.graphHas(X, Z));

        this.load(X, Z);
        final LongOpenHashSet handedOffLoads = this.cache.addedLoadedChunks();
        final LongOpenHashSet handedOffRemovals = this.cache.removedLoadedChunks();
        this.cache.flipUpdateTrackingSets();
        this.unload(X, Z);
        assertTrue(handedOffLoads.contains(ChunkPos.pack(X, Z)));
        this.graph.updateLoadedChunks(handedOffLoads, handedOffRemovals);
        assertTrue(this.graphHas(X, Z));
        this.extract();
        assertFalse(this.graphHas(X, Z), "the removal in the next buffer wins");
    }

    @Test
    void trackingBuffersAreClearedWhenTheyBecomeActiveAgain() throws ReflectiveOperationException {
        this.load(X, Z);
        this.unload(X, Z);
        this.extract();
        this.extract();
        assertFalse(this.cache.addedLoadedChunks().contains(ChunkPos.pack(X, Z)));
        assertFalse(this.cache.removedLoadedChunks().contains(ChunkPos.pack(X, Z)));
    }

    @Test
    void randomEventSequencesAlwaysMatchTheCacheContents() throws ReflectiveOperationException {
        final Random random = new Random(59L);
        final boolean[] cached = new boolean[8];
        for (int step = 0; step < 4000; step++) {
            final int index = random.nextInt(cached.length);
            // Vanilla only reports a removal for a cached chunk and a load for an empty slot.
            if (cached[index]) {
                this.unload(index, 0);
            } else {
                this.load(index, 0);
            }
            cached[index] = !cached[index];
            if (random.nextInt(3) == 0) {
                this.extract();
                for (int check = 0; check < cached.length; check++) {
                    assertEquals(
                            cached[check],
                            this.graphHas(check, 0),
                            "step " + step + " chunk " + check + " graph and cache disagree");
                }
            }
        }
    }

    private void load(final int x, final int z) throws ReflectiveOperationException {
        onChunkAdded.invoke(this.storage, chunk(x, z));
    }

    private void unload(final int x, final int z) throws ReflectiveOperationException {
        onChunkRemoved.invoke(this.storage, chunk(x, z));
    }

    /** What LevelExtractor does: read the active buffer, flip, then the graph applies the sets. */
    private void extract() {
        final LongOpenHashSet added = this.cache.addedLoadedChunks();
        final LongOpenHashSet removed = this.cache.removedLoadedChunks();
        this.cache.flipUpdateTrackingSets();
        this.graph.updateLoadedChunks(added, removed);
    }

    private boolean graphHas(final int x, final int z) throws ReflectiveOperationException {
        return ((LongOpenHashSet) graphLoadedChunks.get(this.graph)).contains(ChunkPos.pack(x, z));
    }

    /** A chunk with no sections; Storage only reads its position and section layout. */
    private static LevelChunk chunk(final int x, final int z) throws ReflectiveOperationException {
        final LevelChunk chunk = allocate(LevelChunk.class);
        set(chunk, "chunkPos", new ChunkPos(x, z));
        set(chunk, "levelHeightAccessor", LevelHeightAccessor.create(0, 0));
        set(chunk, "sections", new LevelChunkSection[0]);
        return chunk;
    }

    private static <T> T allocate(final Class<T> type) throws ReflectiveOperationException {
        return type.cast(allocateInstance.invoke(unsafe, type));
    }

    private static void set(final LevelChunk chunk, final String name, final Object value)
            throws ReflectiveOperationException {
        final Field field = LevelChunk.class.getSuperclass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(chunk, value);
    }
}
