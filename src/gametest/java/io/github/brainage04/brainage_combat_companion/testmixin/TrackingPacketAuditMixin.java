package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import io.github.brainage04.brainage_combat_companion.LegacyRemoteTracking;
import io.github.brainage04.brainage_combat_companion.PacketAudit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LegacyRemoteTracking.class, remap = false)
abstract class TrackingPacketAuditMixin {
    @Inject(method = "receive", at = @At("HEAD"))
    private static void companionTest$tracking(
            final CombatTrackingPayload payload, final CallbackInfo callback) {
        PacketAudit.TRACKING.add(payload);
    }
}
