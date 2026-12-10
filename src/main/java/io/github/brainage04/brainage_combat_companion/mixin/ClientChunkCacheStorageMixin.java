package io.github.brainage04.brainage_combat_companion.mixin;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes the client chunk cache's per-extraction-buffer load tracking last-event-wins.
 *
 * <p>Vanilla records a chunk's removal and its reload in the same buffer without cancelling the
 * opposite event, and {@code SectionOcclusionGraph.updateLoadedChunks} applies additions before
 * removals. A chunk removed and then reloaded between two extractions therefore stays in the cache
 * but is dropped from the render graph for good. Each callback here only cancels the opposite event
 * in the buffer currently being written; events already handed to an earlier extraction are final.
 */
@Mixin(targets = "net.minecraft.client.multiplayer.ClientChunkCache$Storage")
abstract class ClientChunkCacheStorageMixin {
    @Shadow @Final private LongOpenHashSet[] addedLoadedChunks;
    @Shadow @Final private LongOpenHashSet[] removedLoadedChunks;
    @Shadow private int updatingSetsIndex;

    @Inject(method = "onChunkRemoved", at = @At("HEAD"))
    private void companion$removalCancelsPendingLoad(
            final LevelChunk chunk, final CallbackInfo ci) {
        this.addedLoadedChunks[this.updatingSetsIndex].remove(chunk.getPos().pack());
    }

    @Inject(method = "onChunkAdded", at = @At("HEAD"))
    private void companion$loadCancelsPendingRemoval(
            final LevelChunk chunk, final CallbackInfo ci) {
        this.removedLoadedChunks[this.updatingSetsIndex].remove(chunk.getPos().pack());
    }
}
