package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LegacyHandPose;
import io.github.brainage04.brainage_combat_companion.LegacyItemDisplay;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
    @Inject(method = "updateForTopItem", at = @At("RETURN"))
    private void companion$heldItemDisplay(
            final ItemStackRenderState output,
            final ItemStack item,
            final ItemDisplayContext context,
            final @Nullable Level level,
            final @Nullable ItemOwner owner,
            final int seed,
            final CallbackInfo ci) {
        if (!(owner instanceof AbstractClientPlayer player)) {
            return;
        }
        final boolean firstPerson =
                player.getMainArm() == HumanoidArm.RIGHT
                        ? context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                        : context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        final boolean thirdPerson =
                CombatCompanion.style17()
                        && CombatCompanion.legacyModelAnimations()
                        && item.is(ItemTags.SWORDS)
                        && (player.getMainArm() == HumanoidArm.RIGHT
                                ? context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                                : context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
        if ((firstPerson || thirdPerson)
                && LegacyHandPose.applies(player, InteractionHand.MAIN_HAND, item)) {
            LegacyItemDisplay.apply(output, item, CombatCompanion.style17());
        }
    }
}
