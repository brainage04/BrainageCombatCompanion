package io.github.brainage04.brainage_combat_companion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;

/** Fixed-state render mathematics, separate from the paired-client movement measurement. */
@SuppressWarnings("UnstableApiUsage")
public final class LegacyCosmeticParityClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        final var observations = new ArrayList<String>();
        final var failures = new ArrayList<String>();
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy cosmetic formula regression",
                server -> {
                    context.waitTicks(5);
                    context.runOnClient(
                            client -> {
                                try {
                                    float referencePitch = 0;
                                    for (boolean old : new boolean[] {false, true}) {
                                        final String mode = old ? "1.7" : "1.8";
                                        CombatCompanion.POLICY.reset();
                                        CombatCompanion.CONFIG.reset();
                                        for (EnumCosmetic feature : EnumCosmetic.values()) {
                                            CombatCompanion.CONFIG.toggle(feature);
                                        }
                                        if (old) {
                                            CombatCompanion.CONFIG.toggleStyle();
                                        }
                                        compare(
                                                mode + "-player-skin-layout",
                                                skinLayout(client),
                                                old
                                                        ? new float[] {0, 0, 0, 0, 0, 1}
                                                        : new float[] {1, 1, 1, 1, 1, 0},
                                                observations,
                                                failures);
                                        compare(
                                                mode + "-hurt-overlay-alpha",
                                                new float[] {hurtOverlayAlpha(client)},
                                                new float[] {old ? 255 : 128},
                                                observations,
                                                failures);
                                        // The loader compiles core/entity from this patched text.
                                        final String fragment = LegacyHurtShader.applied();
                                        compare(
                                                mode + "-entity-overlay-float-compositor",
                                                new float[] {
                                                    fragment != null
                                                                    && fragment.contains(
                                                                            "companionOverlayAlpha = 0.7")
                                                            ? 1
                                                            : 0
                                                },
                                                new float[] {1},
                                                observations,
                                                failures);
                                        compare(
                                                mode + "-post-equipment-red-pass-colour",
                                                postEquipmentRedPass(client),
                                                new float[] {old ? 2 : 0, 0, 0},
                                                observations,
                                                failures);
                                        client.options.keyUse.setDown(true);
                                        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                                        for (float swing : new float[] {0, 0.5F}) {
                                            final PoseStack actual = new PoseStack();
                                            if (!LegacyHandPose.apply(
                                                    actual,
                                                    client.player.getMainArm() == HumanoidArm.RIGHT
                                                            ? 1
                                                            : -1,
                                                    CombatCompanion.style17(),
                                                    LegacyHandPose.UseState.local(
                                                            false,
                                                            InteractionHand.MAIN_HAND,
                                                            false),
                                                    InteractionHand.MAIN_HAND,
                                                    sword,
                                                    0,
                                                    swing,
                                                    0.25F,
                                                    1,
                                                    0)) {
                                                throw new AssertionError(
                                                        "Sword block pose was not selected");
                                            }
                                            appendModelTransform(client, sword, actual);
                                            compare(
                                                    mode + "-first-person-block-" + swing,
                                                    actual.last().pose().get(new float[16]),
                                                    referenceBlock(old, swing)
                                                            .last()
                                                            .pose()
                                                            .get(new float[16]),
                                                    observations,
                                                    failures);
                                        }
                                        client.options.keyUse.setDown(false);
                                        for (boolean crouch : new boolean[] {false, true}) {
                                            final var state = new AvatarRenderState();
                                            state.mainArm = HumanoidArm.RIGHT;
                                            state.currentSwing =
                                                    new LivingEntity.SwingDescription(
                                                            InteractionHand.MAIN_HAND,
                                                            SwingAnimation.DEFAULT,
                                                            6);
                                            state.rightArmPose = HumanoidModel.ArmPose.BLOCK;
                                            state.rightHandItemStack = sword;
                                            state.isUsingItem = true;
                                            state.useItemHand = InteractionHand.MAIN_HAND;
                                            state.swingAnimation = 0.5F;
                                            state.walkAnimationPos = 0.6F;
                                            state.walkAnimationSpeed = 0.65F;
                                            state.speedValue = 1;
                                            state.ageInTicks = 12;
                                            state.isCrouching = crouch;
                                            final var mesh =
                                                    LayerDefinition.create(
                                                            HumanoidModel.createMesh(
                                                                    CubeDeformation.NONE, 0),
                                                            64,
                                                            64);
                                            final var model =
                                                    new HumanoidModel<AvatarRenderState>(
                                                            mesh.bakeRoot());
                                            model.setupAnim(state);
                                            final float[] actual = {
                                                model.rightArm.xRot,
                                                model.rightArm.yRot,
                                                model.rightArm.zRot,
                                                model.rightLeg.yRot,
                                                model.rightLeg.zRot,
                                                model.head.y,
                                                model.body.y,
                                                model.rightArm.y,
                                                model.rightLeg.y,
                                                model.rightLeg.z
                                            };
                                            compare(
                                                    mode + "-third-person-block-crouch-" + crouch,
                                                    actual,
                                                    referenceBiped(old, crouch),
                                                    observations,
                                                    failures);
                                        }
                                        measuredIdleSwing(mode, sword, observations, failures);
                                        for (float hurtTime : new float[] {1, 3.25F, 5, 7.5F, 10}) {
                                            final PoseStack expected = new PoseStack();
                                            final float phase = hurtTime / 10;
                                            final float angle =
                                                    Mth.sin(
                                                            phase
                                                                    * phase
                                                                    * phase
                                                                    * phase
                                                                    * (float) Math.PI);
                                            expected.rotate(Axis.ZP.rotationDegrees(-angle * 14));
                                            compare(
                                                    mode + "-hurt-tilt-" + hurtTime,
                                                    hurtMatrix(client, hurtTime),
                                                    expected.last().pose().get(new float[16]),
                                                    observations,
                                                    failures);
                                        }
                                        for (double vertical : new double[] {0.31, 0.12, -0.21}) {
                                            final float targetPitch =
                                                    (float)
                                                            (Math.atan(
                                                                            -vertical
                                                                                    * 0.20000000298023224D)
                                                                    * 15.0D);
                                            referencePitch += (targetPitch - referencePitch) * 0.8F;
                                            final PoseStack expected = new PoseStack();
                                            expected.rotate(
                                                    Axis.XP.rotationDegrees(referencePitch));
                                            compare(
                                                    mode + "-airborne-view-pitch-" + vertical,
                                                    airborneViewMatrix(client, vertical),
                                                    expected.last().pose().get(new float[16]),
                                                    observations,
                                                    failures);
                                        }
                                    }
                                } finally {
                                    client.options.keyUse.setDown(false);
                                    CombatCompanion.POLICY.reset();
                                    CombatCompanion.CONFIG.reset();
                                }
                            });
                });
        final Path output =
                Path.of(
                        System.getProperty(
                                "companion.numericEvidence", "build/legacy-cosmetic-parity.jsonl"));
        try {
            Files.createDirectories(output.toAbsolutePath().getParent());
            Files.write(output, observations);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        if (!failures.isEmpty()) {
            throw new AssertionError(String.join("; ", failures));
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static float[] postEquipmentRedPass(final Minecraft client) {
        final ItemStack previous = client.player.getItemBySlot(EquipmentSlot.CHEST);
        final ItemStack armour = new ItemStack(Items.DIAMOND_CHESTPLATE);
        armour.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        try {
            client.player.setItemSlot(EquipmentSlot.CHEST, armour);
            final AvatarRenderer renderer =
                    (AvatarRenderer) client.getEntityRenderDispatcher().getRenderer(client.player);
            final AvatarRenderState state = renderer.createRenderState();
            renderer.extractRenderState(client.player, state, 0);
            state.hasRedOverlay = true;
            final var submits = new SubmitNodeStorage();
            renderer.submit(state, new PoseStack(), submits, new CameraRenderState());
            final var last = submits.getSubmitsPerOrder().get(Integer.MAX_VALUE);
            if (last == null) {
                return new float[3];
            }
            final int[] observed = new int[2];
            last.translucentModels.sortInto(
                    (submit, sorted) -> {
                        if (!(submit instanceof ModelFeatureRenderer.Submit<?> model)) {
                            throw new AssertionError("Red pass queued a non-model submission");
                        }
                        observed[0]++;
                        if (model.tintedColor() != 0x66FF0000) {
                            observed[1]++;
                        }
                    });
            return new float[] {observed[0], observed[1], last.outline.isEmpty() ? 0 : 1};
        } finally {
            client.player.setItemSlot(EquipmentSlot.CHEST, previous);
        }
    }

    private static float[] skinLayout(final Minecraft client) {
        final var mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        final var model = new PlayerModel(LayerDefinition.create(mesh, 64, 64).bakeRoot(), false);
        final var state = new AvatarRenderState();
        state.mainArm = HumanoidArm.RIGHT;
        state.showJacket = state.showLeftPants = state.showRightPants = true;
        state.showLeftSleeve = state.showRightSleeve = true;
        final var skin = client.player.getSkin();
        state.skin =
                new PlayerSkin(
                        skin.body(),
                        skin.cape(),
                        skin.elytra(),
                        PlayerModelType.SLIM,
                        skin.secure());
        model.setupAnim(state);
        final var dispatcher = client.getEntityRenderDispatcher();
        try {
            final Field renderers = dispatcher.getClass().getDeclaredField("playerRenderers");
            renderers.setAccessible(true);
            final var wide =
                    ((java.util.Map<?, ?>) renderers.get(dispatcher)).get(PlayerModelType.WIDE);
            return new float[] {
                model.leftSleeve.visible ? 1 : 0,
                model.rightSleeve.visible ? 1 : 0,
                model.leftPants.visible ? 1 : 0,
                model.rightPants.visible ? 1 : 0,
                model.jacket.visible ? 1 : 0,
                dispatcher.getRenderer(state) == wide ? 1 : 0
            };
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(
                    "Could not observe actual player skin model selection", exception);
        }
    }

    private static float[] airborneViewMatrix(final Minecraft client, final double vertical) {
        try {
            client.player.setOnGround(false);
            client.player.setDeltaMovement(0, vertical, 0);
            final Method update =
                    net.minecraft.client.player.AbstractClientPlayer.class.getDeclaredMethod(
                            "updateBob");
            update.setAccessible(true);
            update.invoke(client.player);
            final CameraRenderState camera = new CameraRenderState();
            final Field mainCamera = GameRenderer.class.getDeclaredField("mainCamera");
            mainCamera.setAccessible(true);
            ((net.minecraft.client.Camera) mainCamera.get(client.gameRenderer))
                    .extractRenderState(camera, net.minecraft.client.DeltaTracker.ONE);
            camera.entityRenderState.isPlayer = true;
            camera.entityRenderState.bob = 0;
            camera.entityRenderState.backwardsInterpolatedWalkDistance = 0;
            final Method bob =
                    GameRenderer.class.getDeclaredMethod(
                            "bobView", CameraRenderState.class, PoseStack.class);
            bob.setAccessible(true);
            final PoseStack actual = new PoseStack();
            bob.invoke(client.gameRenderer, camera, actual);
            return actual.last().pose().get(new float[16]);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not observe actual airborne camera bob", exception);
        }
    }

    private static int hurtOverlayAlpha(final Minecraft client) {
        final var overlay = client.gameRenderer.overlayTexture();
        overlay.getTextureView();
        try {
            final Field texture =
                    net.minecraft.client.renderer.texture.OverlayTexture.class.getDeclaredField(
                            "texture");
            texture.setAccessible(true);
            final var dynamic =
                    (net.minecraft.client.renderer.texture.DynamicTexture) texture.get(overlay);
            return dynamic.getPixels().getPixel(0, 3) >>> 24;
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(
                    "Could not observe the actual hurt overlay texture", exception);
        }
    }

    private static float[] hurtMatrix(final Minecraft client, final float hurtTime) {
        final var camera = new CameraRenderState();
        camera.entityRenderState.isLiving = true;
        camera.entityRenderState.hurtTime = hurtTime;
        camera.entityRenderState.hurtDuration = 10;
        camera.entityRenderState.hurtDir = 65;
        final double previous =
                client.gameRenderer.gameRenderState().optionsRenderState.damageTiltStrength;
        client.gameRenderer.gameRenderState().optionsRenderState.damageTiltStrength = 0.5;
        try {
            final PoseStack pose = new PoseStack();
            final Method bobHurt =
                    GameRenderer.class.getDeclaredMethod(
                            "bobHurt", CameraRenderState.class, PoseStack.class);
            bobHurt.setAccessible(true);
            bobHurt.invoke(client.gameRenderer, camera, pose);
            return pose.last().pose().get(new float[16]);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not observe actual hurt camera matrix", exception);
        } finally {
            client.gameRenderer.gameRenderState().optionsRenderState.damageTiltStrength = previous;
        }
    }

    private static void appendModelTransform(
            final Minecraft client, final ItemStack item, final PoseStack poses) {
        final ItemStackRenderState state = new ItemStackRenderState();
        client.getItemModelResolver()
                .updateForLiving(
                        state, item, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, client.player);
        try {
            final Field layers = ItemStackRenderState.class.getDeclaredField("layers");
            layers.setAccessible(true);
            final Method apply =
                    ItemStackRenderState.LayerRenderState.class.getDeclaredMethod(
                            "applyTransform", PoseStack.Pose.class);
            apply.setAccessible(true);
            apply.invoke(((Object[]) layers.get(state))[0], poses.last());
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(
                    "Could not observe actual resolved model transform", exception);
        }
    }

    private static void measuredIdleSwing(
            final String mode,
            final ItemStack sword,
            final List<String> observations,
            final List<String> failures) {
        final var state = new AvatarRenderState();
        state.mainArm = HumanoidArm.RIGHT;
        state.currentSwing =
                new LivingEntity.SwingDescription(
                        InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, 6);
        state.rightHandItemStack = sword;
        state.swingAnimation = 0.5F;
        state.ageInTicks = 41;
        state.speedValue = 1;
        final var mesh =
                LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64);
        final var model = new HumanoidModel<AvatarRenderState>(mesh.bakeRoot());
        model.setupAnim(state);
        // Actual 1.7.10 ModelBiped, synchronized case 1-idle-free, tick 40, partial 0.
        compare(
                mode + "-measured-idle-swing-41",
                new float[] {
                    model.rightArm.xRot, model.rightArm.yRot, model.rightArm.zRot, model.body.yRot
                },
                new float[] {-1.0541577F, -0.57832694F, -0.39266804F, -0.19277565F},
                observations,
                failures);
    }

    private static PoseStack referenceBlock(final boolean old, final float swing) {
        final PoseStack pose = new PoseStack();
        pose.translate(0.56F, -0.52F - 0.25F * 0.6F, -0.71999997F);
        pose.rotate(Axis.YP.rotationDegrees(45));
        if (old) {
            final float squared = Mth.sin(swing * swing * (float) Math.PI);
            final float root = Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
            pose.rotate(Axis.YP.rotationDegrees(-20 * squared));
            pose.rotate(Axis.ZP.rotationDegrees(-20 * root));
            pose.rotate(Axis.XP.rotationDegrees(-80 * root));
        }
        pose.scale(0.4F, 0.4F, 0.4F);
        pose.translate(-0.5F, 0.2F, 0);
        pose.rotate(Axis.YP.rotationDegrees(30));
        pose.rotate(Axis.XP.rotationDegrees(-80));
        pose.rotate(Axis.YP.rotationDegrees(60));
        if (old) {
            pose.translate(0, -0.3F, 0);
            pose.scale(1.5F, 1.5F, 1.5F);
            pose.rotate(Axis.YP.rotationDegrees(50));
            pose.rotate(Axis.ZP.rotationDegrees(335));
            pose.translate(-0.9375F, -0.0625F, -0.53125F);
            pose.translate(1, 0, 1);
            pose.scale(-1, 1, -1);
        } else {
            pose.translate(0, 0.25F, 0.125F);
            pose.rotate(Axis.YP.rotationDegrees(-135));
            pose.rotate(Axis.ZP.rotationDegrees(25));
            pose.scale(1.7F, 1.7F, 1.7F);
            pose.translate(-0.5F, -0.5F, -0.5F);
        }
        return pose;
    }

    private static float[] referenceBiped(final boolean old, final boolean crouch) {
        final float swing = 0.5F;
        final float body = historicalSin(Mth.sqrt(swing) * (float) Math.PI * 2) * 0.2F;
        float armX = historicalCos(0.6F * 0.6662F + (float) Math.PI) * 0.65F;
        armX = armX * 0.5F - (float) Math.PI / 10 * 3;
        float phase = 1 - swing;
        phase *= phase;
        phase *= phase;
        final float a = historicalSin((1 - phase) * (float) Math.PI);
        final float b = historicalSin(swing * (float) Math.PI) * 0.7F * 0.75F;
        armX = (float) ((double) armX - ((double) a * 1.2D + b));
        if (crouch) {
            armX += 0.4F;
        }
        armX += historicalSin(12 * 0.067F) * 0.05F;
        final float armZ =
                historicalSin(swing * (float) Math.PI) * -0.4F
                        + historicalCos(12 * 0.09F) * 0.05F
                        + 0.05F;
        return new float[] {
            armX,
            (old ? 0 : -0.5235988F) + body * 3,
            armZ,
            0,
            0,
            crouch ? 1 : 0,
            0,
            2,
            crouch ? 9 : 12,
            crouch ? 4 : 0.1F
        };
    }

    private static float historicalSin(final float angle) {
        final int index = (int) (angle * 10430.378F) & 65535;
        return (float) Math.sin((double) index * Math.PI * 2.0D / 65536.0D);
    }

    private static float historicalCos(final float angle) {
        final int index = (int) (angle * 10430.378F + 16384.0F) & 65535;
        return (float) Math.sin((double) index * Math.PI * 2.0D / 65536.0D);
    }

    private static void compare(
            final String name,
            final float[] actual,
            final float[] expected,
            final List<String> observations,
            final List<String> failures) {
        float difference = 0;
        for (int i = 0; i < actual.length; i++) {
            difference = Math.max(difference, Math.abs(actual[i] - expected[i]));
        }
        observations.add(
                "{\"case\":\""
                        + name
                        + "\",\"actual\":"
                        + Arrays.toString(actual)
                        + ",\"expected\":"
                        + Arrays.toString(expected)
                        + ",\"maxAbsDelta\":"
                        + difference
                        + "}");
        if (difference > 0.00001F) {
            failures.add(name + " max delta " + difference);
        }
    }
}
