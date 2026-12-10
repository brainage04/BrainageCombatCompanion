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
    private static final float LEGACY_VERTICAL_OFFSET = 0.1F;
    private static final float BASE_VELOCITY_SCALE = 0.4F;
    private static final float INITIAL_VELOCITY_DAMPING = 0.1F;
    private static final float INITIAL_UPWARD_BOOST = 0.1F;
    private static final double INHERITED_VELOCITY_SCALE = 0.4;
    private static final float SCALE_VARIANCE = 0.5F;
    private static final float SCALE_BASE = 0.5F;
    private static final float CRIT_SCALE_MULTIPLIER = 0.75F;
    private static final float QUAD_SIZE_SCALE = 0.1F;
    private static final double LIFETIME_NUMERATOR = 6.0;
    private static final double LIFETIME_DENOM_VARIANCE = 0.8;
    private static final double LIFETIME_DENOM_BASE = 0.6;
    private static final float ENCHANTED_RED_MULTIPLIER = 0.3F;
    private static final float ENCHANTED_GREEN_MULTIPLIER = 0.6F;
    private static final float RANDOM_VELOCITY_SPREAD = 0.4F;
    private static final double GREEN_DECAY = 0.96;
    private static final double BLUE_DECAY = 0.9;
    private static final float AIR_VELOCITY_DRAG = 0.7F;
    private static final float GRAVITY_STEP = 0.02F;
    private static final float GROUND_FRICTION = 0.7F;
    private static final float GROWTH_RATE = 32.0F;
    private final double verticalOffset;

    public LegacyCritParticle(
            final ClientLevel level,
            final double x,
            final double y,
            final double z,
            final double xa,
            final double ya,
            final double za,
            final TextureAtlasSprite sprite,
            final boolean old,
            final boolean enchanted) {
        super(level, x, y, z, sprite);
        this.verticalOffset = old ? (double) LEGACY_VERTICAL_OFFSET : 0;
        this.setPos(x, y, z);
        final double rx = randomVelocity(old);
        final double ry = randomVelocity(old);
        final double rz = randomVelocity(old);
        final float speed = (float) (Math.random() + Math.random() + 1.0) * 0.15F;
        final float length = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        this.xd =
                rx
                                / (double) length
                                * (double) speed
                                * (double) BASE_VELOCITY_SCALE
                                * (double) INITIAL_VELOCITY_DAMPING
                        + xa * INHERITED_VELOCITY_SCALE;
        this.yd =
                (ry / (double) length * (double) speed * (double) BASE_VELOCITY_SCALE
                                        + (double) INITIAL_UPWARD_BOOST)
                                * (double) INITIAL_VELOCITY_DAMPING
                        + ya * INHERITED_VELOCITY_SCALE;
        this.zd =
                rz
                                / (double) length
                                * (double) speed
                                * (double) BASE_VELOCITY_SCALE
                                * (double) INITIAL_VELOCITY_DAMPING
                        + za * INHERITED_VELOCITY_SCALE;
        final float color = (float) (Math.random() * (double) 0.3F + (double) 0.6F);
        this.rCol = this.gCol = this.bCol = color;
        float scale = (this.random.nextFloat() * SCALE_VARIANCE + SCALE_BASE) * 2.0F;
        scale *= CRIT_SCALE_MULTIPLIER;
        this.quadSize = QUAD_SIZE_SCALE * scale;
        this.lifetime =
                (int)
                        (LIFETIME_NUMERATOR
                                / (Math.random() * LIFETIME_DENOM_VARIANCE + LIFETIME_DENOM_BASE));
        this.hasPhysics = true;
        this.tick();
        if (enchanted) {
            this.rCol *= ENCHANTED_RED_MULTIPLIER;
            this.gCol *= ENCHANTED_GREEN_MULTIPLIER;
        }
    }

    private static double randomVelocity(final boolean old) {
        final double sample = Math.random() * 2.0 - 1.0;
        return old
                ? (double) ((float) sample * RANDOM_VELOCITY_SPREAD)
                : sample * (double) RANDOM_VELOCITY_SPREAD;
    }

    @Override
    public void setPos(final double x, final double y, final double z) {
        super.setPos(x, y, z);
        if (this.verticalOffset != 0) {
            this.setBoundingBox(this.getBoundingBox().move(0, -this.verticalOffset, 0));
        }
    }

    @Override
    protected void setLocationFromBoundingbox() {
        super.setLocationFromBoundingbox();
        this.y += this.verticalOffset;
    }

    @Override
    public void move(final double xa, final double ya, final double za) {
        double dx = xa;
        double dy = ya;
        double dz = za;
        AABB box = this.getBoundingBox();
        final Iterable<VoxelShape> collisions =
                this.level.getBlockCollisions(null, box.expandTowards(dx, dy, dz));
        dy = Shapes.collide(Direction.Axis.Y, box, collisions, dy);
        box = box.move(0, dy, 0);
        dx = Shapes.collide(Direction.Axis.X, box, collisions, dx);
        box = box.move(dx, 0, 0);
        dz = Shapes.collide(Direction.Axis.Z, box, collisions, dz);
        this.setBoundingBox(box.move(0, 0, dz));
        this.setLocationFromBoundingbox();
        this.onGround = ya != dy && ya < 0;
        if (xa != dx) {
            this.xd = 0;
        }
        if (ya != dy) {
            this.yd = 0;
        }
        if (za != dz) {
            this.zd = 0;
        }
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
        this.move(this.xd, this.yd, this.zd);
        this.gCol = (float) ((double) this.gCol * GREEN_DECAY);
        this.bCol = (float) ((double) this.bCol * BLUE_DECAY);
        this.xd *= (double) AIR_VELOCITY_DRAG;
        this.yd *= (double) AIR_VELOCITY_DRAG;
        this.zd *= (double) AIR_VELOCITY_DRAG;
        this.yd -= (double) GRAVITY_STEP;
        if (this.onGround) {
            this.xd *= (double) GROUND_FRICTION;
            this.zd *= (double) GROUND_FRICTION;
        }
    }

    @Override
    public float getQuadSize(final float partialTick) {
        return this.quadSize
                * Mth.clamp((this.age + partialTick) / this.lifetime * GROWTH_RATE, 0.0F, 1.0F);
    }

    @Override
    protected float getU1() {
        return this.sprite.getU(UV_SPAN);
    }

    @Override
    protected float getV1() {
        return this.sprite.getV(UV_SPAN);
    }

    @Override
    public Layer getLayer() {
        return Layer.OPAQUE;
    }
}
