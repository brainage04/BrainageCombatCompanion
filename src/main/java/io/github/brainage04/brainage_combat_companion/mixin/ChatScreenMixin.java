package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.LongChatSplitter;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin extends Screen {
    private ChatScreenMixin(final Component title) {
        super(title);
    }

    // Raise EditBox.setMaxLength before ChatScreen.init calls setValue(this.initial)
    // (ChatScreen.java:62-64).
    @ModifyArg(
            method = "init",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/EditBox;setMaxLength(I)V"),
            index = 0)
    private int init$raiseChatLimit(final int maxLength) {
        return LongChatSplitter.MAX_CHAT_INPUT_LENGTH;
    }

    @Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true)
    private void handleChatInput$splitLongMessage(
            final String msg, final boolean addToRecent, final CallbackInfo ci) {
        final String normalized = LongChatSplitter.normalize(msg);
        if (normalized.isEmpty()
                || normalized.startsWith("/")
                || normalized.length() <= LongChatSplitter.VANILLA_CHAT_LIMIT) {
            return;
        }
        if (addToRecent) {
            this.minecraft.gui.hud.getChat().addRecentChat(normalized);
        }
        for (final String chunk : LongChatSplitter.split(normalized)) {
            this.minecraft.player.connection.sendChat(chunk);
        }
        ci.cancel();
    }
}
