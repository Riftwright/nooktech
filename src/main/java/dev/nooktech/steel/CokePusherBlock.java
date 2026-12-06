package dev.nooktech.steel;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Coke Pusher (コークス押し出し機): a ram in its cylinder, bolted to the Coke Oven's buckstays out from the middle of one
 * of its sides at the chamber's course, facing in (FurnacePorts). When the oven has baked its coke the ram goes in, its
 * head the door on that side, and pushes the coke and the sulfur out through the door opposite, where they drop
 * (CokeOvenBlockEntity#push). It burns nothing: driven, as the oven is heated, by the oven's own gas. Its ram is drawn by
 * client.CokePusherRenderer, sent in by a block event ({@link CokePusherBlockEntity}).
 */
public class CokePusherBlock extends BaseEntityBlock {
    /** The way the ram goes: into the oven. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Its cylinder and cradle, drawn facing south (tools/gen_models_ports.py), turned. */
    private static final VoxelShape[] SHAPES = new VoxelShape[4];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES[facing.get2DDataValue()] = turned(facing, Shapes.or(Block.box(3, 2, 0, 13, 13, 13), Block.box(2, 2, 13, 14, 14, 16)));
        }
    }

    public CokePusherBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Its ram toward the face it is set against; set in the open, the way its setter looks. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        Direction facing = clicked.getAxis().isHorizontal() ? clicked.getOpposite() : context.getHorizontalDirection();
        return this.defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    /**
     * Its cylinder stands from two pixels to fourteen: no way through for a mob (the r25 check of 2026-11-28: the game's
     * default took it for open air, and mobs walked into it).
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CokePusherBlockEntity(pos, state);
    }

    /** {@code shape}, drawn facing south, turned to face {@code facing}. */
    private static VoxelShape turned(Direction facing, VoxelShape shape) {
        VoxelShape out = Shapes.empty();
        for (var box : shape.toAabbs()) {
            double x0 = box.minX, z0 = box.minZ, x1 = box.maxX, z1 = box.maxZ;
            double[] b = switch (facing) {
                case NORTH -> new double[] {1 - x1, 1 - z1, 1 - x0, 1 - z0};
                case EAST -> new double[] {z0, 1 - x1, z1, 1 - x0};
                case WEST -> new double[] {1 - z1, x0, 1 - z0, x1};
                default -> new double[] {x0, z0, x1, z1};
            };
            out = Shapes.or(out, Shapes.box(b[0], box.minY, b[1], b[2], box.maxY, b[3]));
        }
        return out.optimize();
    }
}
