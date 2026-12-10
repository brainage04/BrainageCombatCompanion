package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.brainage04.brainage_combat_companion.mixin.RenderTypeAccessMixin;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class LegacyHurtOverlay {
    private static final int HURT_TINT_ARGB = 0x66FF0000;
    private static final RenderType TYPE =
            RenderTypeAccessMixin.companion$create(
                    "brainage_legacy_hurt_overlay",
                    RenderSetup.builder(
                                    RenderPipeline.builder()
                                            .withLocation(
                                                    Identifier.fromNamespaceAndPath(
                                                            "brainage_combat_companion",
                                                            "pipeline/legacy_hurt_overlay"))
                                            .withVertexShader("core/entity")
                                            .withFragmentShader(
                                                    Identifier.fromNamespaceAndPath(
                                                            "brainage_combat_companion",
                                                            "core/legacy_hurt_overlay"))
                                            .withShaderDefine("NO_OVERLAY")
                                            .withShaderDefine("EMISSIVE")
                                            // Match RenderPipelines.java:25-32 bind group order.
                                            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                                            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                                            .withBindGroupLayout(
                                                    BindGroupLayouts.DYNAMIC_TRANSFORMS)
                                            .withBindGroupLayout(BindGroupLayouts.FOG)
                                            .withBindGroupLayout(BindGroupLayouts.LIGHTING)
                                            .withCull(false)
                                            .withColorTargetState(
                                                    new ColorTargetState(BlendFunction.TRANSLUCENT))
                                            .withDepthStencilState(
                                                    new DepthStencilState(CompareOp.EQUAL, false))
                                            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
                                            .withPrimitiveTopology(PrimitiveTopology.QUADS)
                                            .build())
                            .createRenderSetup());

    private LegacyHurtOverlay() {}

    public static boolean applies(final Object state) {
        return CombatCompanion.enabled(EnumCosmetic.ARMOUR_TINT)
                && CombatCompanion.style17()
                && state instanceof LivingEntityRenderState living
                && living.hasRedOverlay;
    }

    public static <S> void submit(
            final Model<? super S> model,
            final S state,
            final PoseStack pose,
            final SubmitNodeCollector collector,
            final int light) {
        // Short overload takes outlineColor, not tintedColor (OrderedSubmitNodeCollector.java:75).
        collector
                .order(Integer.MAX_VALUE)
                .submitModel(
                        model,
                        state,
                        pose,
                        TYPE,
                        light,
                        OverlayTexture.NO_OVERLAY,
                        HURT_TINT_ARGB,
                        null,
                        0);
    }
}
