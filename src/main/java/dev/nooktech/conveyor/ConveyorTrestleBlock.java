package dev.nooktech.conveyor;

import org.jspecify.annotations.Nullable;

import dev.nookworks.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * The Conveyor Trestle (the user, 2026-11-06, on a belt left hanging when what stood under it was broken: a frame for
 * under a belt, as its legs are): two steel posts at a belt's rails, a crossbar over them and a cross brace between, in
 * the belt's own dark steel (tools/gen_models.py's conveyor_trestle). Stacked, trestles stand a belt up off the ground
 * at any height: its legs (ConveyorSupports) come down onto the top one's crossbar as onto a floor. One stands alone too.
 * <p>
 * Its frame lies across the run of the belt it holds up ({@link #AXIS}, the belt's way): set under a belt, or under a
 * trestle under one, it turns to it, and follows it as the belt is turned; set alone, across the way its setter faces,
 * as a belt is laid - and then the Wrench turns it. Where it stands on something but another trestle, its posts are
 * bolted down on base plates ({@link #FOOT}).
 */
public class ConveyorTrestleBlock extends Block implements SimpleWaterloggedBlock {
    /** The run of the belt it holds up: its frame lies across it. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Standing on something but another trestle: its posts on base plates. */
    public static final BooleanProperty FOOT = BooleanProperty.create("foot");
    /**
     * Set in water it stays wet, as a fence or Nookworks' Supports do (the r25 check of 2026-11-28: set in water, it put
     * the water out of its block). A trestle of a world saved before has no such property saved and loads dry, as it stood.
     */
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    // drawn for a run along z (a belt facing north or south): the frame across x, in the middle of the block where the
    // belt's middle legs stand; its crossbar a pixel deeper each way, for them to stand on
    private static final VoxelShape[] SHAPES = {
            shape(false, false), shape(false, true), shape(true, false), shape(true, true)};

    public ConveyorTrestleBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(FOOT, true).setValue(WATERLOGGED, false));
    }

    private static VoxelShape shape(boolean alongX, boolean foot) {
        VoxelShape frame = Shapes.or(box(alongX, 0, 0, 7, 16, 16, 9), box(alongX, 0, 14, 6.5, 16, 16, 9.5));
        return foot ? Shapes.or(frame, box(alongX, 0, 0, 5.5, 3, 1, 10.5), box(alongX, 13, 0, 5.5, 16, 1, 10.5)) : frame;
    }

    /** A box drawn for a run along z, turned a quarter for one along x. */
    private static VoxelShape box(boolean alongX, double x0, double y0, double z0, double x1, double y1, double z1) {
        return alongX ? Block.box(z0, y0, x0, z1, y1, x1) : Block.box(x0, y0, z0, x1, y1, z1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, FOOT, WATERLOGGED);
    }

    /**
     * The way of the belt over {@code above}'s place: a belt's own, or what a trestle there follows; null where neither
     * stands there.
     */
    public static Direction.@Nullable Axis led(BlockState above) {
        if (above.getBlock() instanceof ConveyorBeltBlock) {
            return above.getValue(ConveyorBeltBlock.FACING).getAxis();
        }
        return above.getBlock() instanceof ConveyorTrestleBlock ? above.getValue(AXIS) : null;
    }

    /** Whether it stands on {@code below} on base plates: on anything solid underfoot but another trestle. */
    private static boolean foot(LevelReader level, BlockPos pos, BlockState below) {
        return !(below.getBlock() instanceof ConveyorTrestleBlock) && !below.getCollisionShape(level, pos).isEmpty();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState below = level.getBlockState(pos.below());
        Direction.Axis axis = led(level.getBlockState(pos.above()));
        if (axis == null) {
            axis = below.getBlock() instanceof ConveyorTrestleBlock ? below.getValue(AXIS) : context.getHorizontalDirection().getAxis();
        }
        return this.defaultBlockState().setValue(AXIS, axis).setValue(FOOT, foot(level, pos.below(), below))
                .setValue(WATERLOGGED, level.getFluidState(pos).isSourceOfType(Fluids.WATER));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        // standing water in it keeps flowing out of it, as from any wet block
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (direction == Direction.UP) {
            Direction.Axis axis = led(neighbour);
            return axis == null ? state : state.setValue(AXIS, axis);
        }
        return direction == Direction.DOWN ? state.setValue(FOOT, foot(level, neighbourPos, neighbour)) : state;
    }

    /**
     * The Wrench turns a stack standing free: the top one by the Wrench's own turn (Nookworks' Wrench, through
     * {@link #rotate}), and clicked lower down, the top one all the same - the rest follow it. Under a belt the stack
     * turns with that belt, so the click says so and the Wrench is not let turn it (it would be set back as soon as
     * anything round it changed). A lower trestle of a free stack said it turned with a belt there was none of, and
     * would not turn (r21 review, T02-4).
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        BlockPos top = pos;
        while (level.getBlockState(top.above()).getBlock() instanceof ConveyorTrestleBlock && top.getY() < level.getMaxY()) {
            top = top.above();
        }
        if (level.getBlockState(top.above()).getBlock() instanceof ConveyorBeltBlock) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.nooktech.conveyor_trestle.led"));
            }
            return InteractionResult.SUCCESS;
        }
        if (top.equals(pos)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit); // the Wrench's own turn
        }
        if (!level.mayInteract(player, top) || !player.mayUseItemAt(top, hit.getDirection(), stack)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            BlockState upper = level.getBlockState(top);
            level.setBlockAndUpdate(top, this.rotate(upper, player.isShiftKeyDown() ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90));
            // the Wrench's own turn, as it sounds turning a block (Nookworks' WrenchItem; the sound check of 2026-11-14)
            level.playSound(null, pos, ModSounds.WRENCH_TURN.get(), SoundSource.BLOCKS, 0.6F, 1.05F);
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[(state.getValue(AXIS) == Direction.Axis.X ? 2 : 0) + (state.getValue(FOOT) ? 1 : 0)];
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** A frame across the way: no mob walks through it, as none walks through a fence. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Turned a quarter, it lies across the other way, as a log does. */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarter ? state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
    }
}
