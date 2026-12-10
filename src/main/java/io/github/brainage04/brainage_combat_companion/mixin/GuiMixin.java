package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the cursor where it was when one screen hands over to another through a moment without a
 * screen. Closing a screen grabs the mouse, which moves the cursor to the middle of the window, and
 * the next screen releases it there; a server that closes a menu before opening the next one, or
 * reopens a menu after a sign or another client screen, would otherwise move the cursor every time.
 */
@Mixin(Gui.class)
abstract class GuiMixin {
    /** How soon after a screen closed the next one counts as replacing it. */
    @Unique private static final long brainage_combat_companion$HANDOVER_MILLIS = 1000;

    @Shadow @Final private Minecraft minecraft;

    @Shadow private @Nullable Screen screen;

    @Unique private boolean brainage_combat_companion$closed;

    @Unique private long brainage_combat_companion$closedAt;

    @Unique private double brainage_combat_companion$closedX;

    @Unique private double brainage_combat_companion$closedY;

    @Unique private boolean brainage_combat_companion$releasedWhileGrabbed;

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void companion$rememberCursor(@Nullable final Screen next, final CallbackInfo ci) {
        if (this.screen != null && next == null) {
            final MouseHandler mouse = this.minecraft.mouseHandler;
            this.brainage_combat_companion$closedX = mouse.xpos();
            this.brainage_combat_companion$closedY = mouse.ypos();
            this.brainage_combat_companion$closedAt = Util.getMillis();
            this.brainage_combat_companion$closed = true;
            // Closing a screen grabs the mouse; that is not a hand-over into another screen.
            this.brainage_combat_companion$releasedWhileGrabbed = false;
        }
    }

    @Inject(
            method = "setScreen",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/MouseHandler;releaseMouse()V"))
    private void companion$noteGrab(@Nullable final Screen next, final CallbackInfo ci) {
        this.brainage_combat_companion$releasedWhileGrabbed =
                this.minecraft.mouseHandler.isMouseGrabbed();
    }

    /**
     * 26.3 ends {@code setScreen} with {@code resyncMousePosition}, which reads the real pointer
     * back and would undo an earlier restore, so the remembered position is put back at the very
     * end.
     */
    @Inject(method = "setScreen", at = @At("TAIL"))
    private void companion$restoreCursor(@Nullable final Screen next, final CallbackInfo ci) {
        // Closing a screen grabs the mouse, and MouseHandler.grabMouse calls setScreen(null) again;
        // that nested call must not consume the position recorded for the next screen.
        if (!this.brainage_combat_companion$releasedWhileGrabbed) {
            return;
        }
        this.brainage_combat_companion$releasedWhileGrabbed = false;
        final boolean handover =
                this.brainage_combat_companion$closed
                        && Util.getMillis() - this.brainage_combat_companion$closedAt
                                <= brainage_combat_companion$HANDOVER_MILLIS;
        this.brainage_combat_companion$closed = false;
        if (!handover) {
            return;
        }
        final MouseHandlerAccessMixin mouse = (MouseHandlerAccessMixin) this.minecraft.mouseHandler;
        mouse.companion$setXpos(this.brainage_combat_companion$closedX);
        mouse.companion$setYpos(this.brainage_combat_companion$closedY);
        InputConstants.releaseMouse(
                this.minecraft.getWindow(),
                this.brainage_combat_companion$closedX,
                this.brainage_combat_companion$closedY);
    }
}
