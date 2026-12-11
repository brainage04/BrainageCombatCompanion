package io.github.brainage04.brainage_combat_companion.mixin;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// updateLoadedChunks adds before removing (SectionOcclusionGraph.java:407), so cancel opposite.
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
