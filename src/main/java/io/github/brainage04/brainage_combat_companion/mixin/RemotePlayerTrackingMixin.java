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
abstract class RemotePlayerTrackingMixin implements LegacyRemoteTracking.TrackingExtension {
    @Shadow private int lerpDeltaMovementSteps;
    @Unique private LegacyRemoteTracking brainage_combat_companion$tracking;

    @Override
    public void brainage_combat_companion$track(final CombatTrackingPayload payload) {
        if (this.brainage_combat_companion$tracking == null) {
            if (payload.kind() != CombatTrackingPayload.INITIAL) {
                return;
            }
            this.brainage_combat_companion$tracking = new LegacyRemoteTracking();
        }
        final RemotePlayer player = (RemotePlayer) (Object) this;
        this.brainage_combat_companion$tracking.apply(player, payload);
        this.lerpDeltaMovementSteps = 0;
        final LivingMovementAccessMixin head = (LivingMovementAccessMixin) player;
        head.companion$setLerpYHeadRot(player.getYHeadRot());
        head.companion$setLerpHeadSteps(0);
    }

    @Override
    public void brainage_combat_companion$nativeTracking() {
        this.brainage_combat_companion$tracking = null;
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void companion$legacyTrackingTick(final CallbackInfo callback) {
        if (this.brainage_combat_companion$tracking == null) {
            return;
        }
        final RemotePlayer player = (RemotePlayer) (Object) this;
        if (!CombatCompanion.POLICY.legacy() || !LegacySneakShape.enabled(player)) {
            this.brainage_combat_companion$tracking = null;
            return;
        }
        this.brainage_combat_companion$tracking.tick(player);
    }
}
