package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.LegacyCameraStateExtension;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CameraRenderState.class)
abstract class CameraRenderStateMixin implements LegacyCameraStateExtension {
    @Unique private float brainage_combat_companion$cameraPitch;

    @Override
    public float brainage_combat_companion$cameraPitch() {
        return this.brainage_combat_companion$cameraPitch;
    }

    @Override
    public void brainage_combat_companion$cameraPitch(final float pitch) {
        this.brainage_combat_companion$cameraPitch = pitch;
    }
}
