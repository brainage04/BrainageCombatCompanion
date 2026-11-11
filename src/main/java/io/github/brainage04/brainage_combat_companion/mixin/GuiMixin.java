package io.github.brainage04.brainage_combat_companion.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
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
    @Unique private static final long HANDOVER_MILLIS = 1000;

    @Shadow @Final private Minecraft minecraft;

    @Shadow private @Nullable Screen screen;

    @Unique private boolean companion$closed;

    @Unique private long companion$closedAt;

    @Unique private double companion$closedX;

    @Unique private double companion$closedY;

    @Unique private boolean companion$releasedWhileGrabbed;

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void companion$rememberCursor(@Nullable Screen next, CallbackInfo ci) {
        if (screen != null && next == null) {
            MouseHandler mouse = minecraft.mouseHandler;
            companion$closedX = mouse.xpos();
            companion$closedY = mouse.ypos();
            companion$closedAt = Util.getMillis();
            companion$closed = true;
            // Closing a screen grabs the mouse; that is not a hand-over into another screen.
            companion$releasedWhileGrabbed = false;
        }
    }

    @Inject(
            method = "setScreen",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/MouseHandler;releaseMouse()V"))
    private void companion$noteGrab(@Nullable Screen next, CallbackInfo ci) {
        companion$releasedWhileGrabbed = minecraft.mouseHandler.isMouseGrabbed();
    }

    /**
     * 26.3 ends {@code setScreen} with {@code resyncMousePosition}, which reads the real pointer
     * back and would undo an earlier restore, so the remembered position is put back at the very
     * end.
     */
    @Inject(method = "setScreen", at = @At("TAIL"))
    private void companion$restoreCursor(@Nullable Screen next, CallbackInfo ci) {
        // Closing a screen grabs the mouse, and MouseHandler.grabMouse calls setScreen(null) again;
        // that nested call must not consume the position recorded for the next screen.
        if (!companion$releasedWhileGrabbed) return;
        companion$releasedWhileGrabbed = false;
        boolean handover =
                companion$closed && Util.getMillis() - companion$closedAt <= HANDOVER_MILLIS;
        companion$closed = false;
        if (!handover) return;
        MouseHandlerAccessor mouse = (MouseHandlerAccessor) minecraft.mouseHandler;
        mouse.companion$setXpos(companion$closedX);
        mouse.companion$setYpos(companion$closedY);
        InputConstants.releaseMouse(minecraft.getWindow(), companion$closedX, companion$closedY);
    }
}
