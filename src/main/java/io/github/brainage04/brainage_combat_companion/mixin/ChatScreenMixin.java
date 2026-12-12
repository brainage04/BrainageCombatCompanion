package io.github.brainage04.brainage_combat_companion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.brainage04.brainage_combat_companion.ChatEditBoxExtension;
import io.github.brainage04.brainage_combat_companion.CombatCompanion;
import io.github.brainage04.brainage_combat_companion.LongChatSplitter;
import java.util.List;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin extends Screen {
    @Shadow protected EditBox input;
    @Shadow protected String initial;

    private ChatScreenMixin(final Component title) {
        super(title);
    }

    // Raise setMaxLength before init calls setValue(this.initial) (ChatScreen.java:62-64) so
    // resizes and restored drafts over 256 characters are not truncated.
    @ModifyArg(
            method = "init",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/EditBox;setMaxLength(I)V"),
            index = 0)
    private int init$raiseChatLimit(final int maxLength) {
        ((ChatEditBoxExtension) this.input).brainage_combat_companion$enableDynamicChatLimit();
        return LongChatSplitter.inputLimitFor(this.initial);
    }

    @Inject(method = "onEdited", at = @At("HEAD"))
    private void onEdited$syncCommandLimit(final String value, final CallbackInfo ci) {
        brainage_combat_companion$syncInputLimit(this.input, value);
    }

    @WrapOperation(
            method = "insertText",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/EditBox;setValue(Ljava/lang/String;)V"))
    private void insertText$syncLimitBeforeReplace(
            final EditBox box, final String value, final Operation<Void> original) {
        brainage_combat_companion$syncInputLimit(box, value);
        original.call(box, value);
    }

    @WrapOperation(
            method = "moveInHistory",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/EditBox;setValue(Ljava/lang/String;)V"))
    private void moveInHistory$syncLimitBeforeRecall(
            final EditBox box, final String value, final Operation<Void> original) {
        brainage_combat_companion$syncInputLimit(box, value);
        original.call(box, value);
    }

    @Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true)
    private void handleChatInput$splitLongMessage(
            final String msg, final boolean addToRecent, final CallbackInfo ci) {
        final List<String> chunks = LongChatSplitter.split(msg, CombatCompanion.POLICY.agreed());
        if (chunks.size() < 2) {
            return;
        }
        if (addToRecent) {
            this.minecraft.gui.hud.getChat().addRecentChat(LongChatSplitter.normalize(msg));
        }
        for (final String chunk : chunks) {
            this.minecraft.player.connection.sendChat(chunk);
        }
        ci.cancel();
    }

    // EditBox.setMaxLength truncates without clamping cursor or displayPos (EditBox.java:497-503).
    @Unique
    private static void brainage_combat_companion$syncInputLimit(
            final EditBox box, final String value) {
        final int limit = LongChatSplitter.inputLimitFor(value);
        if (box.getValue().length() > limit) {
            box.moveCursorTo(Math.min(box.getCursorPosition(), limit), false);
        }
        box.setMaxLength(limit);
    }
}
