package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Model-space transforms are applied after the historical arm animation, not folded into it. */
public final class LegacyItemDisplay {
    private static final ItemTransform FIRST_PERSON_18 = firstPerson(-135);
    private static final ItemTransform FIRST_PERSON_ROD_18 = firstPerson(45);
    private static final Matrix4fc FLAT_17 =
            new Matrix4f()
                    .translate(0.5F, 0.5F, 0.5F)
                    .translate(0, -0.3F, 0)
                    .scale(1.5F)
                    .rotateY((float) Math.toRadians(50))
                    .rotateZ((float) Math.toRadians(335))
                    .translate(-0.9375F, -0.0625F, -0.53125F)
                    .translate(1, 0, 1)
                    .scale(-1, 1, -1);

    private LegacyItemDisplay() {}

    private static ItemTransform firstPerson(float yaw) {
        return new ItemTransform(
                new Vector3f(0, yaw, 25), new Vector3f(0, 0.25F, 0.125F), new Vector3f(1.7F));
    }

    public static void apply(ItemStackRenderState state, ItemStack item, boolean old) {
        boolean flat = !state.usesBlockLight();
        ItemTransform transform =
                old || !flat
                        ? ItemTransform.NO_TRANSFORM
                        : item.is(Items.FISHING_ROD) ? FIRST_PERSON_ROD_18 : FIRST_PERSON_18;
        ((StateAccess) state).companion$display(transform, old && flat ? FLAT_17 : null);
    }

    public interface StateAccess {
        void companion$display(ItemTransform transform, @Nullable Matrix4fc localTransform);
    }
}
