package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainage_combat_companion.mixin.RenderTypeAccess;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** The 1.7 red pass follows equipment and glint instead of tinting their input textures. */
public final class LegacyHurtOverlay {
    private static final RenderType TYPE =
            RenderTypeAccess.companion$create(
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
                                            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                                            .withBindGroupLayout(
                                                    BindGroupLayouts.MATRICES_PROJECTION)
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

    public static boolean applies(Object state) {
        return CombatCompanion.enabled(Cosmetic.ARMOUR_TINT)
                && CombatCompanion.style17()
                && state instanceof LivingEntityRenderState living
                && living.hasRedOverlay;
    }

    public static <S> void submit(
            Model<? super S> model,
            S state,
            PoseStack pose,
            SubmitNodeCollector collector,
            int light) {
        // Equipment allocates successive orders for its material layers and glint. This
        // depth-equal pass must follow all of them, not multiply the glint vertex colour.
        // The short overload's third integer is an outline colour, not the model tint.
        collector
                .order(Integer.MAX_VALUE)
                .submitModel(
                        model,
                        state,
                        pose,
                        TYPE,
                        light,
                        OverlayTexture.NO_OVERLAY,
                        0x66FF0000,
                        null,
                        0,
                        null);
    }
}
