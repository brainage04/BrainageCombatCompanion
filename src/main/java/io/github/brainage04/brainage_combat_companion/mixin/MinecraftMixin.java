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

    // continueDestroyBlock ignores isDestroying on same pos (MultiPlayerGameMode.java:252).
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
