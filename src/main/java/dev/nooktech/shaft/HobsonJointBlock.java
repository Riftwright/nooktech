package dev.nooktech.shaft;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Hobson's Joint: a line of shafts turned round a right angle by six bent rods - each an L, an arm in a hole of the hub
 * on the shaft coming in and an arm in a hole of the hub on the shaft going out - that slide in and out of their holes
 * as the hubs go round, carrying the turning round the corner at its own speed (the user, 2026-10-31: wanted for its
 * look). Open, to be seen: brass hubs, bright steel rods, each shaft end held in an iron bearing plate standing on a base
 * plate (ShaftRenderer draws the hubs and the rods going round; tools/gen_models.py the rest).
 * <p>
 * It turns a line as a Bevel Gearbox does, and is set and worked as one ({@link #INPUT}, {@link #OUTPUT}, Nookworks'
 * Wrench): a joint carries the turning on round its bend just as a bevel pair does (kinetic.Spin#bevel), so the two
 * differ in look, not in what they do - but the joint's rods bend only at a right angle, its output never straight on.
 */
public class HobsonJointBlock extends BevelGearboxBlock {
    /** Its room, by input and output: the hubs and rods about its middle, a shaft end to each, a bearing plate at a side. */
    private static final Map<List<Direction>, VoxelShape> SHAPES = new ConcurrentHashMap<>();
    private static final VoxelShape MIDDLE = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape BASE = Block.box(0.5, 0, 0.5, 15.5, 1, 15.5);

    public HobsonJointBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Its faces only ever at a right angle: the rods bend no other way (set down, turned to a thing set beside it). */
    @Override
    protected boolean allows(Direction input, Direction output) {
        return input.getAxis() != output.getAxis();
    }

    /** The Wrench's output: as the gearbox's, but never straight on from its input - the rods bend only at a right angle. */
    @Override
    protected BlockState outputOn(BlockState state, Direction clicked) {
        Direction input = state.getValue(INPUT);
        BlockState next = state;
        for (int i = 0; i < 6; i++) {
            next = outputTo(next, i == 0 ? clicked : next.getValue(OUTPUT));
            if (next.getValue(OUTPUT).getAxis() != input.getAxis()) {
                return next;
            }
        }
        return state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction input = state.getValue(INPUT);
        Direction output = state.getValue(OUTPUT);
        return SHAPES.computeIfAbsent(List.of(input, output), k -> shape(input, output));
    }

    private static VoxelShape shape(Direction input, Direction output) {
        VoxelShape shape = Shapes.or(MIDDLE, end(input), end(output));
        if (input != Direction.DOWN && output != Direction.DOWN) {
            shape = Shapes.or(shape, BASE);
        }
        return shape;
    }

    /** A shaft end out to the face {@code side} through its hub; on a side, its bearing plate down to the base. */
    private static VoxelShape end(Direction side) {
        return switch (side) {
            case NORTH -> Shapes.or(Block.box(5, 5, 0, 11, 11, 8), Block.box(4, 0, 0, 12, 11, 3));
            case SOUTH -> Shapes.or(Block.box(5, 5, 8, 11, 11, 16), Block.box(4, 0, 13, 12, 11, 16));
            case WEST -> Shapes.or(Block.box(0, 5, 5, 8, 11, 11), Block.box(0, 0, 4, 3, 11, 12));
            case EAST -> Shapes.or(Block.box(8, 5, 5, 16, 11, 11), Block.box(13, 0, 4, 16, 11, 12));
            case DOWN -> Block.box(5, 0, 5, 11, 8, 11);
            case UP -> Block.box(5, 8, 5, 11, 16, 11);
        };
    }
}
