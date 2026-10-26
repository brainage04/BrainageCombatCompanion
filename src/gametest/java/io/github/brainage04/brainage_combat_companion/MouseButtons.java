package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * 26.3 numbers mouse buttons like SDL - left 1, middle 2, right 3 - so the GLFW numbers the
 * fixtures used to pass (left 0, right 1) now address nothing or the wrong button.
 */
final class MouseButtons {
    static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;

    private MouseButtons() {}
}
