package dev.nooktech.client;

import org.joml.Quaternionf;

import dev.nooktech.NookTech;
import dev.nooktech.bulkhead.BulkheadRipple;
import dev.nooktech.bulkhead.PlasmaBulkheadBlock;
import dev.nooktech.registry.TecParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * One panel of a Plasma Bulkhead as a strike's ripple crosses it ({@link BulkheadRipple}; the user's picture,
 * 2026-12-11): its pixels the rings pass lit a pixel thin, the haze behind them in two-pixel squares, the point struck
 * and the glints round it - each laid over the membrane's own pixels on both its faces, so the wall itself seems to
 * change. A strike's one particle (the server's: its "speed" the membrane's normal, as long as the ripple may reach)
 * becomes one of these for each panel the ripple crosses.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BulkheadRippleParticle extends SingleQuadParticle {
    /** How far in front of the membrane's faces the haze lies, and the rings and the point a hair further. */
    private static final float LIFT = (float) (PlasmaBulkheadBlock.TO - 0.5) + 0.003F;
    private static final float ABOVE = 0.002F;
    /** How strong the haze, the rings and the point are at the most. */
    private static final float HAZE = 0.58F;
    private static final float RING = 0.95F;
    private static final float POINT = 1.0F;
    private static final float PIXEL = 1.0F / BulkheadRipple.PX;

    private final BulkheadRipple.Panel panel;
    private final Direction.Axis normal;
    private final Direction.Axis[] plane;
    private final int su;
    private final int sv;
    private final int reach;
    private final TextureAtlasSprite ring;
    private final TextureAtlasSprite haze;
    private final TextureAtlasSprite point;
    private final Quaternionf facingPlus = new Quaternionf();
    private final Quaternionf facingMinus = new Quaternionf();

    BulkheadRippleParticle(ClientLevel level, BulkheadRipple.Panel panel, Direction.Axis normal, int su, int sv, int reach,
                           TextureAtlasSprite ring, TextureAtlasSprite haze, TextureAtlasSprite point) {
        super(level, panel.centre().x, panel.centre().y, panel.centre().z, 0.0, 0.0, 0.0, ring);
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.panel = panel;
        this.normal = normal;
        this.plane = PlasmaBulkheadBlock.planeAxes(normal);
        this.su = su;
        this.sv = sv;
        this.reach = reach;
        this.ring = ring;
        this.haze = haze;
        this.point = point;
        this.lifetime = BulkheadRipple.lasts(reach);
        // a quad lies across x and y facing +z: turned to face along the normal one way, then the other
        switch (normal) {
            case X -> this.facingPlus.rotationY(Mth.HALF_PI);
            case Y -> this.facingPlus.rotationX(-Mth.HALF_PI);
            case Z -> this.facingPlus.identity();
        }
        this.facingMinus.set(this.facingPlus).rotateY(Mth.PI);
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTickTime) {
        double ticks = this.age + partialTickTime;
        int light = this.getLightCoords(partialTickTime);
        Vec3 eye = camera.position();
        float x = (float) (this.x - eye.x);
        float y = (float) (this.y - eye.y);
        float z = (float) (this.z - eye.z);
        int[] rings = new int[BulkheadRipple.RINGS];
        for (int k = 0; k < rings.length; k++) {
            rings[k] = BulkheadRipple.ring(k, ticks, this.reach);
        }
        // the haze, in squares of two pixels
        for (int i = 0; i < BulkheadRipple.PANEL; i += 2) {
            for (int j = 0; j < BulkheadRipple.PANEL; j += 2) {
                int c = Math.max(Math.abs(this.panel.u0() + i + 1 - this.su), Math.abs(this.panel.v0() + j + 1 - this.sv));
                // each square a little stronger or fainter than the next, steady, so the haze has a grain
                double strength = BulkheadRipple.haze(c, ticks, this.reach) * BulkheadRipple.grain(this.panel.u0() + i, this.panel.v0() + j);
                if (strength > 0.01) {
                    this.square(state, this.haze, x, y, z, i + 1.0F, j + 1.0F, PIXEL, 0.0F, (float) (HAZE * strength), light);
                }
            }
        }
        // the rings, the point and the glints, a pixel each
        for (int i = 0; i < BulkheadRipple.PANEL; i++) {
            for (int j = 0; j < BulkheadRipple.PANEL; j++) {
                int u = this.panel.u0() + i;
                int v = this.panel.v0() + j;
                int c = Math.max(Math.abs(u - this.su), Math.abs(v - this.sv));
                double bright = BulkheadRipple.point(c, ticks);
                TextureAtlasSprite sprite = this.point;
                float most = POINT;
                if (bright <= 0.0) {
                    sprite = this.ring;
                    most = RING;
                    for (int k = 0; k < rings.length; k++) {
                        if (rings[k] < 0 || BulkheadRipple.broken(u, v, k)) {
                            continue;
                        }
                        // the ring's line, and a faint glow a pixel each side of it
                        double strength = BulkheadRipple.ringStrength(k, rings[k], this.reach);
                        if (rings[k] == c) {
                            bright = Math.max(bright, strength);
                        } else if (Math.abs(rings[k] - c) == 1) {
                            bright = Math.max(bright, strength * 0.28);
                        }
                    }
                    if (bright <= 0.0 && BulkheadRipple.spark(u, v, c, ticks)) {
                        bright = 0.8;
                    }
                }
                if (bright > 0.01) {
                    this.square(state, sprite, x, y, z, i + 0.5F, j + 0.5F, PIXEL / 2, ABOVE, (float) (most * bright), light);
                }
            }
        }
    }

    /**
     * A square {@code half} a side's half across, its middle {@code i, j} pixels from the panel's first corner, laid on
     * both faces of the membrane {@code above} further than the haze.
     */
    private void square(QuadParticleRenderState state, TextureAtlasSprite sprite, float x, float y, float z, float i, float j,
                        float half, float above, float alpha, int light) {
        float[] off = new float[3];
        off[this.plane[0].ordinal()] = (i - BulkheadRipple.PANEL / 2.0F) * PIXEL;
        off[this.plane[1].ordinal()] = (j - BulkheadRipple.PANEL / 2.0F) * PIXEL;
        float lift = LIFT + above;
        int n = this.normal.ordinal();
        int color = ARGB.colorFromFloat(Math.min(1.0F, alpha), 1.0F, 1.0F, 1.0F);
        off[n] = lift;
        state.add(this.getLayer(), x + off[0], y + off[1], z + off[2], this.facingPlus.x, this.facingPlus.y, this.facingPlus.z, this.facingPlus.w,
                half, sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1(), color, light);
        off[n] = -lift;
        state.add(this.getLayer(), x + off[0], y + off[1], z + off[2], this.facingMinus.x, this.facingMinus.y, this.facingMinus.z, this.facingMinus.w,
                half, sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1(), color, light);
    }

    @Override
    public int getLightCoords(float partialTickTime) {
        return LightCoordsUtil.withBlock(super.getLightCoords(partialTickTime), 15);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    /** The ripples this client is showing (BulkheadRipple.Showing). */
    private static final BulkheadRipple.Showing SHOWING = new BulkheadRipple.Showing();

    /** Its provider, in vanilla's client registry of them (26.4), keyed by its particle type's own id. */
    @SubscribeEvent
    static void providers(RegisterEvent event) {
        event.register(ClientRegistries.PARTICLE_PROVIDER, providers -> {
            SimpleParticleType type = TecParticles.BULKHEAD_RIPPLE.get();
            providers.register(BuiltInRegistries.PARTICLE_TYPE.getKey(type), ParticleResources.instantiateSpriteParticleRegistration(type,
                    sprites -> (options, level, x, y, z, xa, ya, za, random) -> {
                        // the membrane's normal the axis its "speed" lies along, the ripple's reach that speed's length
                        double ax = Math.abs(xa);
                        double ay = Math.abs(ya);
                        double az = Math.abs(za);
                        Direction.Axis normal = ax >= ay && ax >= az ? Direction.Axis.X : ay >= az ? Direction.Axis.Y : Direction.Axis.Z;
                        int reach = (int) Math.round(Math.sqrt(xa * xa + ya * ya + za * za) * BulkheadRipple.PX);
                        if (reach <= 0) {
                            return null;
                        }
                        Vec3 at = new Vec3(x, y, z);
                        Direction.Axis[] plane = PlasmaBulkheadBlock.planeAxes(normal);
                        int su = BulkheadRipple.pixel(at.get(plane[0]));
                        int sv = BulkheadRipple.pixel(at.get(plane[1]));
                        // the ripple's three textures, in particles/bulkhead_ripple.json's order: its rings, its haze, the point struck
                        TextureAtlasSprite ring = sprites.get(0, 2);
                        TextureAtlasSprite haze = sprites.get(1, 2);
                        TextureAtlasSprite point = sprites.get(2, 2);
                        java.util.List<BulkheadRipple.Panel> panels = BulkheadRipple.panels(level, BlockPos.containing(at), normal, at, reach);
                        // none with particles set to Minimal; and not past the panels shown at once (a Wither's skulls on its cage)
                        if (Minecraft.getInstance().options.particles().get() == net.minecraft.server.level.ParticleStatus.MINIMAL
                                || !SHOWING.take(level.getGameTime(), panels.size(), BulkheadRipple.lasts(reach))) {
                            return null;
                        }
                        for (BulkheadRipple.Panel panel : panels) {
                            Minecraft.getInstance().particleEngine.add(new BulkheadRippleParticle(level, panel, normal, su, sv, reach, ring, haze, point));
                        }
                        return null; // the panels are the ripple
                    }));
        });
    }
}
