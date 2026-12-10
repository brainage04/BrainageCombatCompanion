package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/** Model-space transforms are applied after the historical arm animation, not folded into it. */
public final class LegacyItemDisplay {
    private static final float MODEL_CENTER_OFFSET = 0.5F;
    private static final float FLAT_Y_OFFSET = -0.3F;
    private static final float FLAT_SCALE = 1.5F;
    private static final int FLAT_ROTATION_Y_DEGREES = 50;
    private static final int FLAT_ROTATION_Z_DEGREES = 335;
    private static final float FLAT_PIVOT_X = -0.9375F;
    private static final float FLAT_PIVOT_Y = -0.0625F;
    private static final float FLAT_PIVOT_Z = -0.53125F;
    private static final int FIRST_PERSON_ROLL_DEGREES = 25;
    private static final float FIRST_PERSON_TRANSLATE_Y = 0.25F;
    private static final float FIRST_PERSON_TRANSLATE_Z = 0.125F;
    private static final float FIRST_PERSON_SCALE = 1.7F;

    private static final ItemTransform FIRST_PERSON_18 = firstPerson(-135);
    private static final ItemTransform FIRST_PERSON_ROD_18 = firstPerson(45);
    private static final Matrix4fc FLAT_17 =
            new Matrix4f()
                    .translate(MODEL_CENTER_OFFSET, MODEL_CENTER_OFFSET, MODEL_CENTER_OFFSET)
                    .translate(0, FLAT_Y_OFFSET, 0)
                    .scale(FLAT_SCALE)
                    .rotateY((float) Math.toRadians(FLAT_ROTATION_Y_DEGREES))
                    .rotateZ((float) Math.toRadians(FLAT_ROTATION_Z_DEGREES))
                    .translate(FLAT_PIVOT_X, FLAT_PIVOT_Y, FLAT_PIVOT_Z)
                    .translate(1, 0, 1)
                    .scale(-1, 1, -1);

    private LegacyItemDisplay() {}

    private static ItemTransform firstPerson(final float yaw) {
        return new ItemTransform(
                new Vector3f(0, yaw, FIRST_PERSON_ROLL_DEGREES),
                new Vector3f(0, FIRST_PERSON_TRANSLATE_Y, FIRST_PERSON_TRANSLATE_Z),
                new Vector3f(FIRST_PERSON_SCALE));
    }

    public static void apply(
            final ItemStackRenderState state, final ItemStack item, final boolean old) {
        final boolean flat = !state.usesBlockLight();
        final ItemTransform transform =
                old || !flat
                        ? ItemTransform.NO_TRANSFORM
                        : item.is(Items.FISHING_ROD) ? FIRST_PERSON_ROD_18 : FIRST_PERSON_18;
        ((StateExtension) state)
                .brainage_combat_companion$display(transform, old && flat ? FLAT_17 : null);
    }

    public interface StateExtension {
        void brainage_combat_companion$display(
                ItemTransform transform, @Nullable Matrix4fc localTransform);
    }
}
