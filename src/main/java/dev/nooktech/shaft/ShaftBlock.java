package dev.nooktech.shaft;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.kinetic.StatusClick;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shaft: a square steel rod at the height of a Nookworks Motor's shaft, a brass collar at each end where it meets the
 * next piece, laid along the axis of the face it is set against (as a log is, and as a Motor points away from the face
 * it is set on) - so set against a Motor's shaft end, it carries it on. Pieces end to end are one line ({@link
 * ShaftLine}); its rod goes round with the Motor's shaft (ShaftRenderer). Nookworks' Wrench turns it round its three
 * axes, as a log.
 */
public class ShaftBlock extends RotatedPillarBlock implements EntityBlock, ShaftLine.Piece {
    /** The rod and its collars' room, by axis: the collars' five pixels across, the whole block long. */
    private static final Map<Direction.Axis, VoxelShape> SHAPES = new EnumMap<>(Direction.Axis.class);

    static {
        SHAPES.put(Direction.Axis.X, Block.box(0, 5.5, 5.5, 16, 10.5, 10.5));
        SHAPES.put(Direction.Axis.Y, Block.box(5.5, 0, 5.5, 10.5, 16, 10.5));
        SHAPES.put(Direction.Axis.Z, Block.box(5.5, 5.5, 0, 10.5, 10.5, 16));
    }

    public ShaftBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public List<Direction> ports(BlockState state) {
        Direction.Axis axis = state.getValue(AXIS);
        return List.of(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE),
                Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AXIS));
    }

    /**
     * An empty hand says over the hotbar what Jade shows of it: what its line turns and how fast, or why it turns nothing
     * (kinetic.StatusClick). With anything in hand the click is that thing's - a Shaft set on, the Wrench.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return StatusClick.use(level, pos, player);
    }

    /** No way through for a mob, as through none of Nookworks' pipes. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShaftBlockEntity(pos, state);
    }
}
