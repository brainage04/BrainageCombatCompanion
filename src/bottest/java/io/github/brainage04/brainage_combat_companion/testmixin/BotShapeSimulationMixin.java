package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.BotShapeSimulation;
import io.github.brainage04.sparringbots.bot.SparringBot;
import io.github.brainage04.sparringbots.bot.SparringBotPlayer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drive one declared key without replacing the bot's input handling or physical simulation. */
@Mixin(SparringBotPlayer.class)
abstract class BotShapeSimulationMixin {
    @Shadow private SparringBot inputForTick;

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void companion$scriptSneak(final CallbackInfo callback) {
        if (((ServerPlayer) (Object) this).getId() == BotShapeSimulation.entityId
                && this.inputForTick != null) {
            this.inputForTick.input().sneak = true;
        }
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void companion$observePhysics(final CallbackInfo callback) {
        BotShapeSimulation.observe((ServerPlayer) (Object) this);
    }
}
