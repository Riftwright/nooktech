package dev.nooktech.hopper;

import dev.nookworks.block.PipeSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Long Hopper's pipe - what its item sets down: black iron, six pixels across, plain along a straight run, a
 * fitting with verdigris collars where it bends or branches and a capped bore where it ends. Joins other pipes, an
 * intake on its sides and bottom (never its funnel's top), and an outlet whose back is set against it. A side is
 * turned off with Nookworks' Wrench, sneaking, as Nookworks' own pipes are ({@link PipeSides}); a plain use of the
 * Wrench makes it an intake (LongHopperRoles). Items pass through it unseen (LongHopperIntakeBlockEntity keeps them);
 * one taken away drops what was passing through it.
 */
public class LongHopperPipeBlock extends PipeBlock {
    public LongHopperPipeBlock(BlockBehaviour.Properties properties) {
        super(6.0F, properties);
        BlockState state = this.stateDefinition.any();
        for (var property : PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(property, false);
        }
        this.registerDefaultState(PipeSides.allOn(state));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
        PipeSides.addTo(builder);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState();
        for (Direction dir : Direction.values()) {
            BlockPos next = context.getClickedPos().relative(dir);
            state = state.setValue(PROPERTY_BY_DIRECTION.get(dir), joinsTo(context.getLevel(), next, dir)
                    && PipeSides.mayJoin(state, context.getLevel(), context.getClickedPos(), dir));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(dir), joinsTo(level, neighbourPos, dir) && PipeSides.mayJoin(state, level, pos, dir));
    }

    /** A plain use of a wrench makes it an intake (sneaking, Nookworks' Wrench has already switched the side used). */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        InteractionResult wrenched = LongHopperRoles.used(stack, state, level, pos, player, hand, hit);
        return wrenched != null ? wrenched : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /**
     * Whether a pipe joins what is at {@code neighbour}, on its {@code dir} side: another pipe; an intake, but not from
     * above its funnel; an outlet set with its back to this pipe.
     */
    public static boolean joinsTo(BlockGetter level, BlockPos neighbour, Direction dir) {
        return joins(level.getBlockState(neighbour), dir);
    }

    /** {@link #joinsTo}, of what stands there already read. */
    static boolean joins(BlockState there, Direction dir) {
        if (there.getBlock() instanceof LongHopperPipeBlock) {
            return true;
        }
        if (there.getBlock() instanceof LongHopperIntakeBlock) {
            return dir != Direction.DOWN;
        }
        return LongHopperOutletBlock.fedFrom(there, dir.getOpposite());
    }

    /**
     * A pipe set down, or a side of it switched by the Wrench, changes the lines through it or beside it; its drawn joins
     * following a neighbour's change do not (that neighbour told of its own change).
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this) || switched(oldState, state)) {
            HopperNetworks.changed(level, pos);
        }
    }

    /** Whether a side of the pipe was switched off or on between {@code was} and {@code now}. */
    private static boolean switched(BlockState was, BlockState now) {
        for (Direction dir : Direction.values()) {
            if (PipeSides.isOff(was, dir) != PipeSides.isOff(now, dir)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        HopperNetworks.changed(level, pos);
    }

    /** A pipe: no way through for a mob, as Nookworks' pipes and vanilla's chorus plant of the same make are none. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return PipeSides.turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return PipeSides.turned(state, mirror::mirror);
    }
}
