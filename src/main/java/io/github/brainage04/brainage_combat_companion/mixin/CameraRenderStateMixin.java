package io.github.brainage04.brainage_combat_companion.mixin;

import io.github.brainage04.brainage_combat_companion.LegacyCameraState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(CameraRenderState.class)
abstract class CameraRenderStateMixin implements LegacyCameraState {
    @Unique private float companion$cameraPitch;

    @Override
    public float companion$cameraPitch() {
        return companion$cameraPitch;
    }

    @Override
    public void companion$cameraPitch(float pitch) {
        companion$cameraPitch = pitch;
    }
}
