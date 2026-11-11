package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Historical individual hit-particle state, separate from the entity's emitter. */
public final class LegacyCritParticle extends SingleQuadParticle {
    private static final float UV_SPAN = (0.0625F + 0.0624375F - 0.0625F) * 16.0F;
    private final double verticalOffset;

    public LegacyCritParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            double xa,
            double ya,
            double za,
            TextureAtlasSprite sprite,
            boolean old,
            boolean enchanted) {
        super(level, x, y, z, sprite);
        verticalOffset = old ? (double) 0.1F : 0;
        setPos(x, y, z);
        double rx = randomVelocity(old);
        double ry = randomVelocity(old);
        double rz = randomVelocity(old);
        float speed = (float) (Math.random() + Math.random() + 1.0) * 0.15F;
        float length = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        xd = rx / (double) length * (double) speed * (double) 0.4F * (double) 0.1F + xa * 0.4;
        yd =
                (ry / (double) length * (double) speed * (double) 0.4F + (double) 0.1F)
                                * (double) 0.1F
                        + ya * 0.4;
        zd = rz / (double) length * (double) speed * (double) 0.4F * (double) 0.1F + za * 0.4;
        float color = (float) (Math.random() * (double) 0.3F + (double) 0.6F);
        rCol = gCol = bCol = color;
        float scale = (random.nextFloat() * 0.5F + 0.5F) * 2.0F;
        scale *= 0.75F;
        quadSize = 0.1F * scale;
        lifetime = (int) (6.0 / (Math.random() * 0.8 + 0.6));
        hasPhysics = true;
        tick();
        if (enchanted) {
            rCol *= 0.3F;
            gCol *= 0.6F;
        }
    }

    private static double randomVelocity(boolean old) {
        double sample = Math.random() * 2.0 - 1.0;
        return old ? (double) ((float) sample * 0.4F) : sample * (double) 0.4F;
    }

    @Override
    public void setPos(double x, double y, double z) {
        super.setPos(x, y, z);
        if (verticalOffset != 0) setBoundingBox(getBoundingBox().move(0, -verticalOffset, 0));
    }

    @Override
    protected void setLocationFromBoundingbox() {
        super.setLocationFromBoundingbox();
        y += verticalOffset;
    }

    @Override
    public void move(double xa, double ya, double za) {
        double originalX = xa, originalY = ya, originalZ = za;
        AABB box = getBoundingBox();
        Iterable<VoxelShape> collisions =
                level.getBlockCollisions(null, box.expandTowards(xa, ya, za));
        ya = Shapes.collide(Direction.Axis.Y, box, collisions, ya);
        box = box.move(0, ya, 0);
        xa = Shapes.collide(Direction.Axis.X, box, collisions, xa);
        box = box.move(xa, 0, 0);
        za = Shapes.collide(Direction.Axis.Z, box, collisions, za);
        setBoundingBox(box.move(0, 0, za));
        setLocationFromBoundingbox();
        onGround = originalY != ya && originalY < 0;
        if (originalX != xa) xd = 0;
        if (originalY != ya) yd = 0;
        if (originalZ != za) zd = 0;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) remove();
        move(xd, yd, zd);
        gCol = (float) ((double) gCol * 0.96);
        bCol = (float) ((double) bCol * 0.9);
        xd *= (double) 0.7F;
        yd *= (double) 0.7F;
        zd *= (double) 0.7F;
        yd -= (double) 0.02F;
        if (onGround) {
            xd *= (double) 0.7F;
            zd *= (double) 0.7F;
        }
    }

    @Override
    public float getQuadSize(float partialTick) {
        return quadSize * Mth.clamp((age + partialTick) / lifetime * 32.0F, 0.0F, 1.0F);
    }

    @Override
    protected float getU1() {
        return sprite.getU(UV_SPAN);
    }

    @Override
    protected float getV1() {
        return sprite.getV(UV_SPAN);
    }

    @Override
    public Layer getLayer() {
        return Layer.OPAQUE;
    }
}
