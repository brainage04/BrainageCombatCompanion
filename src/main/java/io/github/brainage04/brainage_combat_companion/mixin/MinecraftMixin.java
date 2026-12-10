package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyParticleSprites;
import io.github.brainage04.brainage_combat_companion.LegacySounds;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Unique private boolean brainage_combat_companion$swungBeforeAttack;

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void companion$beginAttack(final CallbackInfoReturnable<Boolean> ci) {
        this.brainage_combat_companion$swungBeforeAttack = false;
    }

    /**
     * The historical client swings the arm before it tells the server about the hit, so the other
     * clients see the swing with the hit. 26.3 always swings after the attack packet (the cooldown
     * itself now resets server-side on the punch packet), so the order is restored here.
     */
    @WrapOperation(
            method = "startAttack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"))
    private void companion$swingBeforeAttack(
            final MultiPlayerGameMode gameMode,
            final Player player,
            final Entity target,
            final Operation<Void> original) {
        if (CombatCompanion.POLICY.legacy() && player instanceof LocalPlayer local) {
            this.brainage_combat_companion$swungBeforeAttack =
                    local.swing(
                            InteractionHand.MAIN_HAND,
                            local.getMainHandItem().getAttackAnimation(),
                            false);
        }
        original.call(gameMode, player, target);
    }

    @WrapOperation(
            method = "startAttack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z"))
    private boolean companion$avoidDuplicateSwing(
            final LocalPlayer player,
            final InteractionHand hand,
            final SwingAnimation animation,
            final boolean sendToSwingingEntity,
            final Operation<Boolean> original) {
        return this.brainage_combat_companion$swungBeforeAttack
                ? true
                : original.call(player, hand, animation, sendToSwingingEntity);
    }

    @ModifyArg(
            method = "<init>",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/packs/repository/PackRepository;<init>([Lnet/minecraft/server/packs/repository/RepositorySource;)V"),
            index = 0)
    private RepositorySource[] companion$legacyResources(final RepositorySource[] original) {
        final RepositorySource[] sources = Arrays.copyOf(original, original.length + 2);
        sources[original.length] = LegacySounds.SOURCE;
        sources[original.length + 1] = LegacyParticleSprites.SOURCE;
        return sources;
    }

    /**
     * The 1.7.10 client ran rightClickMouse with no isHittingBlock gate, so a use could start while
     * a block was being dug. 1.8.9 added PlayerControllerMP.getIsHittingBlock, and 26.3's
     * MultiPlayerGameMode.isDestroying is the same gate. Only an agreed 1.7 match takes the old
     * rule; 1.8 and 26.3 keep 26.3's input.
     */
    @WrapOperation(
            method = "startUseItem",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;isDestroying()Z"))
    private boolean companion$useWhileMining(
            final MultiPlayerGameMode gameMode, final Operation<Boolean> original) {
        return original.call(gameMode) && !CombatCompanion.POLICY.legacy17();
    }

    /**
     * 1.7.10's sendClickBlockToController had no isUsingItem gate, so block damage kept
     * accumulating during an eat; 1.8.9 and 26.3 skip the whole dig tick while an item is used.
     * Only an agreed 1.7 match keeps digging. Entity attacks stay discarded while using, because
     * 26.3 drains the attack clicks before startAttack, as the old client did.
     */
    @WrapOperation(
            method = "continueAttack",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean companion$mineWhileUsing(
            final LocalPlayer player, final Operation<Boolean> original) {
        return original.call(player) && !CombatCompanion.POLICY.legacy17();
    }

    /**
     * Outside a use, a fresh attack press reaches startAttack, which starts the dig, before
     * continueAttack runs. During a 1.7 use the press is drained, so continueAttack is the first to
     * see the block, and continueDestroyBlock treats a block at the last dig's position as the dig
     * in progress even after that dig was stopped: the server would see no dig until the finish and
     * would time it from the stopped dig's start. Start the dig instead, outside the five-tick
     * pause after a break.
     */
    @WrapOperation(
            method = "continueAttack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;continueDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean companion$startDigDuringUse(
            final MultiPlayerGameMode gameMode,
            final BlockPos pos,
            final Direction direction,
            final Operation<Boolean> original) {
        final LocalPlayer player = ((Minecraft) (Object) this).player;
        if (CombatCompanion.POLICY.legacy17()
                && player != null
                && player.isUsingItem()
                && !gameMode.isDestroying()
                && ((MultiPlayerGameModeAccessMixin) gameMode).companion$destroyDelay() == 0) {
            return gameMode.startDestroyBlock(pos, direction);
        }
        return original.call(gameMode, pos, direction);
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void companion$worldReplacement(final CallbackInfo ci) {
        CombatCompanion.resetConnection();
    }
}
