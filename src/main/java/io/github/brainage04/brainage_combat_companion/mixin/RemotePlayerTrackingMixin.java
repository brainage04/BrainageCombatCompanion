package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat.protocol.CombatTrackingPayload;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyRemoteTracking;
import io.github.brainage04.brainage_combat_companion.LegacySneakShape;
import net.minecraft.client.player.RemotePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RemotePlayer.class)
abstract class RemotePlayerTrackingMixin implements LegacyRemoteTracking.Access {
    @Shadow private int lerpDeltaMovementSteps;
    @Unique private LegacyRemoteTracking companion$tracking;

    @Override
    public void companion$track(CombatTrackingPayload payload) {
        if (companion$tracking == null) {
            if (payload.kind() != CombatTrackingPayload.INITIAL) return;
            companion$tracking = new LegacyRemoteTracking();
        }
        RemotePlayer player = (RemotePlayer) (Object) this;
        companion$tracking.apply(player, payload);
        lerpDeltaMovementSteps = 0;
        player.lerpHeadTo(player.getYHeadRot(), 0);
    }

    @Override
    public void companion$nativeTracking() {
        companion$tracking = null;
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void companion$legacyTrackingTick(CallbackInfo callback) {
        if (companion$tracking == null) return;
        RemotePlayer player = (RemotePlayer) (Object) this;
        if (!CombatCompanion.POLICY.legacy() || !LegacySneakShape.enabled(player)) {
            companion$tracking = null;
            return;
        }
        companion$tracking.tick(player);
    }
}
