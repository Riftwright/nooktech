package dev.nooktech.registry;

import java.util.function.Supplier;

import dev.nooktech.NookTech;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The add-on's particles. */
public final class TecParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, NookTech.MODID);

    /**
     * The ripple a strike sends across a Plasma Bulkhead (dev.nooktech.bulkhead.BulkheadRipple): sent with no count, its
     * "speed" the membrane's normal, as long, in blocks, as the ripple may reach (dev.nooktech.bulkhead.BulkheadHits#ripple;
     * client.BulkheadRippleParticle). Shown however many particles are about, as a hit's answer should be.
     */
    public static final Supplier<SimpleParticleType> BULKHEAD_RIPPLE = PARTICLE_TYPES.register("bulkhead_ripple", () -> new SimpleParticleType(true));
    /** A glint now and then on a Plasma Bulkhead (client.BulkheadGlintParticle). */
    public static final Supplier<SimpleParticleType> BULKHEAD_GLINT = PARTICLE_TYPES.register("bulkhead_glint", () -> new SimpleParticleType(false));

    private TecParticles() {}
}
