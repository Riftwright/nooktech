package dev.nooktech.lava;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.fluid.FluidPipeBlock;
import dev.nookworks.fluid.FluidPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The Lava Pipe (the user, 2026-12-26: 「ケチなこと言わず、溶岩用のパイプとタンクを作ったらいいと思わない？」): a pipe of
 * Nookworks' make - joined, switched and set to pull with its Wrench as its Copper Pipe is, a line of its own kind only
 * ({@link FluidPipeBlock}) - that carries lava and nothing else ({@link LavaPipeBlockEntity}). Dark steel in pale steel
 * bands, lined with firebrick; while there is lava in it the sight ports in its lengths glow with it and it gives a
 * little light ({@link #LIT}; tools/gen_models_lava.py).
 */
public class LavaPipeBlock extends FluidPipeBlock {
    /** Whether lava is running through it, or was a moment ago: its sight ports glow. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** A pulling arm: a steel flange against the block it draws from (client.LavaLineClient, Nookworks' PipePullRenderer). */
    public static final Identifier PULL_FLANGE = NookTech.id("block/lava_pipe_pull");
    /** The light a pipe with lava in it gives: a glow to see a line by, no lamp. */
    public static final int GLOW = 7;

    public LavaPipeBlock(Properties properties) {
        super(8.0F, properties); // its arms are drawn eight wide, as the Copper Pipe's
        this.registerDefaultState(this.defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    protected BlockEntityType<? extends FluidPipeBlockEntity> pipeType() {
        return TecBlockEntities.LAVA_PIPE.get();
    }

    @Override
    public Identifier pullFlange() {
        return PULL_FLANGE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LavaPipeBlockEntity(pos, state);
    }
}
