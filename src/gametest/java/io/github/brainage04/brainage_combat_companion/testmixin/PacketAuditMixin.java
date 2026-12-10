package io.github.brainage04.brainage_combat_companion.testmixin;

import io.github.brainage04.brainage_combat_companion.PacketAudit;
import io.github.brainage04.brainage_combat_companion.SwingProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
abstract class PacketAuditMixin {
    @Inject(method = "send", at = @At("HEAD"))
    private void companionTest$packet(final Packet<?> packet, final CallbackInfo ci) {
        if (packet instanceof ServerboundAttackPacket) {
            PacketAudit.attacks++;
            PacketAudit.ATTACK_ORDER.add("attack");
            // The historical client swung before it attacked; the Companion restores that locally.
            final var player = Minecraft.getInstance().player;
            PacketAudit.swingingWhenAttackSent = player != null && SwingProbe.swinging(player);
        }
        // 26.3 sends the arm swing as the punch packet after the attack packet.
        if (packet instanceof ServerboundPunchPacket) {
            PacketAudit.swings++;
            PacketAudit.ATTACK_ORDER.add("swing");
        }
        if (packet instanceof ServerboundUseItemPacket) {
            PacketAudit.uses++;
        }
        if (packet instanceof ServerboundPlayerActionPacket action
                && action.getAction() == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK) {
            PacketAudit.digStarts++;
        }
    }
}
