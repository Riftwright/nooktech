package dev.nooktech.signal;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;

/**
 * The Signal Display: a block of dark steel with a screen on its face that shows the strength of the redstone signal it
 * is given, 0 to 15, as a number and as eight bars rising, a bar to each two strengths (the user's drawing, 2026-11-25,
 * the Nested Timer's meter grown to a whole face; 「2つで1メモリ」). It reads the strongest signal coming in on any side
 * but its face - a comparator or a wire behind it, a lever on top - and gives none itself, nor passes one on: no
 * redstone conductor (r24 review, CX-07: a lever on its face lit a lamp at its back). It faces the player who set it
 * down; its screen glows, drawn at full light by its model.
 */
public class SignalDisplayBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty POWER = BlockStateProperties.POWER;

    public SignalDisplayBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return state.setValue(POWER, signal(context.getLevel(), context.getClickedPos(), state.getValue(FACING)));
    }

    /** The strongest signal coming into {@code pos} on any side but its face, {@code facing}. */
    public static int signal(Level level, BlockPos pos, Direction facing) {
        int best = 0;
        for (Direction side : Direction.values()) {
            if (side != facing) {
                best = Math.max(best, level.getSignal(pos.relative(side), side));
                if (best >= 15) {
                    break;
                }
            }
        }
        return best;
    }

    private static void update(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide()) {
            return;
        }
        int now = signal(level, pos, state.getValue(FACING));
        if (now != state.getValue(POWER)) {
            level.setBlock(pos, state.setValue(POWER, now), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
            boolean movedByPiston) {
        update(state, level, pos);
    }

    /** Set down, or turned by the Wrench to face another way (r24 review, GM-06: it showed what it read before), it reads anew. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(state.getBlock()) || oldState.getValue(FACING) != state.getValue(FACING)) {
            update(state, level, pos);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
