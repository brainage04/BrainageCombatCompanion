package io.github.brainage04.brainage_combat_companion.testmixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.BobProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class BobViewProbeMixin {
    @Unique private static final Matrix4f companion$base = new Matrix4f();
    @Unique private static int companion$entityId = -1;
    @Unique private static long companion$sequence;

    @Inject(method = "bobView", at = @At("HEAD"))
    private void companion$recordBobBase(
            final CameraRenderState cameraState, final PoseStack poseStack, final CallbackInfo ci) {
        final Entity camera = Minecraft.getInstance().getCameraEntity();
        if (cameraState.entityRenderState.isPlayer && camera != null) {
            companion$base.set(poseStack.last().pose());
            companion$entityId = camera.getId();
        } else {
            companion$entityId = -1;
        }
    }

    @Inject(method = "bobView", at = @At("TAIL"))
    private void companion$recordBob(
            final CameraRenderState cameraState, final PoseStack poseStack, final CallbackInfo ci) {
        if (companion$entityId < 0) {
            return;
        }
        final Matrix4f delta = new Matrix4f(companion$base).invert().mul(poseStack.last().pose());
        BobProbe.capture(
                companion$entityId,
                delta.m00(),
                delta.m01(),
                delta.m02(),
                delta.m10(),
                delta.m11(),
                delta.m12(),
                delta.m20(),
                delta.m21(),
                delta.m22(),
                ++companion$sequence);
    }
}
