package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.ChatEditBoxExtension;
import io.github.brainage04.brainage_combat_companion.LongChatSplitter;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EditBox.class)
abstract class EditBoxMixin implements ChatEditBoxExtension {
    @Shadow private String value;
    @Shadow private int maxLength;
    @Shadow private int cursorPos;
    @Shadow private int highlightPos;

    @Shadow
    public abstract void setMaxLength(int maxLength);

    @Unique private boolean brainage_combat_companion$dynamicChatLimit;

    @Override
    public void brainage_combat_companion$enableDynamicChatLimit() {
        this.brainage_combat_companion$dynamicChatLimit = true;
    }

    // Raise maxLength before EditBox.insertText clamps maxInsertionLength (EditBox.java:134)
    // when replacing a selected slash command with a longer chat message.
    @Inject(method = "insertText", at = @At("HEAD"))
    private void insertText$raiseChatLimitBeforePaste(final String input, final CallbackInfo ci) {
        if (!this.brainage_combat_companion$dynamicChatLimit) {
            return;
        }
        final int prospectiveLimit =
                LongChatSplitter.prospectiveLimit(
                        this.value, this.cursorPos, this.highlightPos, input);
        if (prospectiveLimit > this.maxLength) {
            this.setMaxLength(prospectiveLimit);
        }
    }
}
