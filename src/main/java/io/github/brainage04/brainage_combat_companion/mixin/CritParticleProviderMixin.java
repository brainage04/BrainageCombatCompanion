package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.Cosmetic;
import io.github.brainage04.brainage_combat_companion.LegacyCritParticle;
import io.github.brainage04.brainage_combat_companion.LegacyParticleSprites;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.CritParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cosmetic only, so a particle-provider change logs a failed injection instead of a crash. */
@Mixin({CritParticle.Provider.class, CritParticle.MagicProvider.class})
abstract class CritParticleProviderMixin {
    @Shadow(remap = false)
    @Final
    private SpriteSet sprite;

    @Inject(
            method =
                    "createParticle(Lnet/minecraft/core/particles/SimpleParticleType;Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/util/RandomSource;)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void companionLegacyCritical(
            SimpleParticleType type,
            ClientLevel level,
            double x,
            double y,
            double z,
            double xa,
            double ya,
            double za,
            RandomSource random,
            CallbackInfoReturnable<Particle> callback) {
        if (CombatCompanion.enabled(Cosmetic.PARTICLES)) {
            callback.setReturnValue(
                    new LegacyCritParticle(
                            level,
                            x,
                            y,
                            z,
                            xa,
                            ya,
                            za,
                            type == ParticleTypes.ENCHANTED_HIT
                                    ? sprite.get(random)
                                    : companion$critical(random),
                            CombatCompanion.style17(),
                            type == ParticleTypes.ENCHANTED_HIT));
        }
    }

    /** The generated historical sprite, or the installed one when it could not be generated. */
    private TextureAtlasSprite companion$critical(RandomSource random) {
        TextureAtlasSprite historical = LegacyParticleSprites.critical();
        return historical == null ? sprite.get(random) : historical;
    }
}
