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
    @Unique private boolean companion$swungBeforeAttack;

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void companion$beginAttack(CallbackInfoReturnable<Boolean> ci) {
        companion$swungBeforeAttack = false;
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
            MultiPlayerGameMode gameMode, Player player, Entity target, Operation<Void> original) {
        if (CombatCompanion.POLICY.legacy() && player instanceof LocalPlayer local) {
            companion$swungBeforeAttack =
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
            LocalPlayer player,
            InteractionHand hand,
            SwingAnimation animation,
            boolean sendToSwingingEntity,
            Operation<Boolean> original) {
        return companion$swungBeforeAttack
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
    private RepositorySource[] companion$legacyResources(RepositorySource[] original) {
        RepositorySource[] sources = Arrays.copyOf(original, original.length + 2);
        sources[original.length] = LegacySounds.SOURCE;
        sources[original.length + 1] = LegacyParticleSprites.SOURCE;
        return sources;
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void companion$worldReplacement(CallbackInfo ci) {
        CombatCompanion.resetConnection();
    }
}
