package io.github.brainage04.brainage_combat_companion;

/** The extracted pitch belongs to the render frame, not the mutable camera or player. */
public interface LegacyCameraStateExtension {
    float brainage_combat_companion$cameraPitch();

    void brainage_combat_companion$cameraPitch(float pitch);
}
