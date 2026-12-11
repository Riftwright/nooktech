package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * A glint on a Plasma Bulkhead now and then (dev.nooktech.bulkhead.PlasmaBulkheadBlock#animateTick; the user's picture,
 * 2026-12-11: specks of light about the wall): a pixel's speck of the membrane's light, rising a hair, swelling and
 * gone within a second.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BulkheadGlintParticle extends SingleQuadParticle {
    private final float size;

    BulkheadGlintParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, 0.0, 0.0, 0.0, sprite);
        this.xd = 0.0;
        this.yd = 0.004;
        this.zd = 0.0;
        this.gravity = 0.0F;
        this.friction = 1.0F;
        this.hasPhysics = false;
        this.lifetime = 12 + this.random.nextInt(10);
        this.size = 0.035F + this.random.nextFloat() * 0.02F;
        this.quadSize = this.size;
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTickTime) {
        float t = (this.age + partialTickTime) / this.lifetime;
        float swell = t < 0.3F ? t / 0.3F : (1.0F - t) / 0.7F;
        this.alpha = Math.max(0.0F, Math.min(1.0F, swell));
        this.quadSize = this.size * (0.6F + 0.4F * this.alpha);
        super.extract(state, camera, partialTickTime);
    }

    @Override
    public int getLightCoords(float partialTickTime) {
        return LightCoordsUtil.withBlock(super.getLightCoords(partialTickTime), 15);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    @SubscribeEvent
    static void providers(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(TecParticles.BULKHEAD_GLINT.get(), sprites -> (options, level, x, y, z, xa, ya, za, random) ->
                new BulkheadGlintParticle(level, x, y, z, sprites.get(random)));
    }
}
