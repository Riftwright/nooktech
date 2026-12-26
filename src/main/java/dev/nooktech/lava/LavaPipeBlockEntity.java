package dev.nooktech.lava;

import java.util.List;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Lava Pipe: carries lava - from the Arc Furnace that melts it, a Lava Tank, a cauldron, another mod's machine - to
 * whatever takes it, a step at a time as Nookworks' pipes do (see {@link FluidPipeBlockEntity} for how it moves; a side
 * set to pull with the Wrench draws). Broken, what it held is lost.
 */
public class LavaPipeBlockEntity extends FluidPipeBlockEntity {
    /** A bucket, as Nookworks' Copper Pipe holds: what it hands on in a tick, and what a cauldron takes at once. */
    public static final int BUFFER = 1_000;
    /**
     * How long its ports go on glowing after lava last passed: it moves along a line a step at a time, so a pipe in use
     * holds some only now and then - and one in a running line fills and empties within a tick - and its glow must not
     * flicker, nor send a block update every tick (Nookworks' Experience Pipe's glass, its Sight Glass's window).
     */
    public static final int SHOW_FOR = 40;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;
    private int showing;

    public LavaPipeBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LAVA_PIPE.get(), pos, state, BUFFER);
    }

    @Override
    protected boolean carries(FluidResource resource) {
        return resource.getFluid() == Fluids.LAVA;
    }

    @Override
    protected List<Fluid> candidates() {
        return List.of(Fluids.LAVA);
    }

    /** Lava come into it, however briefly: it glows from now. */
    @Override
    protected void contentsChanged(FluidStack previous) {
        super.contentsChanged(previous);
        if (this.stored() > 0) {
            this.showing = SHOW_FOR;
        }
    }

    /** Its ports glow while there is lava in it, and for {@link #SHOW_FOR} ticks after. */
    @Override
    protected void ticked(ServerLevel level) {
        this.showing = this.stored() > 0 ? SHOW_FOR : Math.max(0, this.showing - 1);
        boolean lit = this.showing > 0;
        BlockState state = this.getBlockState();
        if (state.hasProperty(LavaPipeBlock.LIT) && state.getValue(LavaPipeBlock.LIT) != lit) {
            level.setBlock(this.worldPosition, state.setValue(LavaPipeBlock.LIT, lit), FLAGS);
        }
    }

    /** Flushed with a Wrench, its lava is gone in a spit of sparks: none is set down in the world. */
    @Override
    protected void spill(ServerLevel level, FluidStack held) {
        BlockPos pos = this.worldPosition;
        level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.0);
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.4F);
    }
}
