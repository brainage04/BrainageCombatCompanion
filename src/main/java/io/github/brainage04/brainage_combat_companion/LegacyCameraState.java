package io.github.brainage04.brainage_combat_companion;

/** The extracted pitch belongs to the render frame, not the mutable camera or player. */
public interface LegacyCameraState {
    float companion$cameraPitch();

    void companion$cameraPitch(float pitch);
}
