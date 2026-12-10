package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.LegacyRemoteTracking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native position resynchronization ends the previous legacy interpolation immediately. */
@Mixin(ClientPacketListener.class)
abstract class TrackingPacketListenerMixin {
    @Inject(method = "handleEntityPositionSync", at = @At("TAIL"))
    private void companion$nativeTracking(
            final ClientboundEntityPositionSyncPacket packet, final CallbackInfo callback) {
        final var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(packet.id()) instanceof RemotePlayer player) {
            ((LegacyRemoteTracking.TrackingExtension) player)
                    .brainage_combat_companion$nativeTracking();
        }
    }
}
