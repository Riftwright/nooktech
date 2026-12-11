package dev.nooktech.ropeway;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ropeway Station: a terminal three blocks high - a machine cabinet at its foot (its slots, its power, its screen), over
 * it a steel frame round the drive shaft, and on top the bull wheel the cable loop turns round, lying flat, turning while
 * a gondola on its line runs (RopewayStationRenderer). The foot keeps everything (its block entity): broken anywhere, the
 * whole station comes down, given back by its foot alone - to a pickaxe, wherever it is struck - with its slots' contents
 * and its cable.
 */
public class RopewayStationBlock extends TecMachineBlock {
    public static final int HEIGHT = 3;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HEIGHT - 1);
    /** Its shapes as drawn (tools/gen_models_ropeway.py): the cabinet, the frame, the frame under its wheel. */
    private static final VoxelShape FRAME = Block.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape TOP = Shapes.or(Block.box(2, 0, 2, 14, 12, 14), Block.box(0, 12, 0, 16, 16, 16));

    public RopewayStationBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        for (int up = 1; up < HEIGHT; up++) {
            if (pos.getY() + up > level.getMaxY() || !level.getBlockState(pos.above(up)).canBeReplaced(context)) {
                return null;
            }
        }
        return super.getStateForPlacement(context).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        for (int up = 1; up < HEIGHT; up++) {
            level.setBlock(pos.above(up), state.setValue(PART, up).setValue(MachineBlockEntity.RUNNING, false), Block.UPDATE_ALL);
        }
    }

    /** Each block stands on the one under it and holds up the one over it: one gone, the rest go too. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        int part = state.getValue(PART);
        if (dir == Direction.DOWN && part > 0 || dir == Direction.UP && part < HEIGHT - 1) {
            int want = part + (dir == Direction.UP ? 1 : -1);
            if (!neighbourState.is(this) || neighbourState.getValue(PART) != want) {
                if (part == 0) {
                    // the foot keeps everything: it is broken properly a tick later, dropping the station, its slots'
                    // contents, its power (the loot table keeps it) and its cable - whatever took the block over it
                    ticks.scheduleTick(pos, this, 1);
                    return state;
                }
                return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            }
        }
        return state;
    }

    /** A foot left without the frame over it (broken by a machine or an explosion, not a player) comes down with its drops. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != 0) {
            return;
        }
        BlockState over = level.getBlockState(pos.above());
        if (!over.is(this) || over.getValue(PART) != 1) {
            level.destroyBlock(pos, true);
        }
    }

    /**
     * Broken above the foot, the foot (which keeps its slots, power and cable, and drops the station) goes with it, dropping
     * the station only to a hand that could harvest the foot, so it gives back the same whichever block is struck.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(PART) > 0) {
            BlockPos foot = footOf(state, pos);
            BlockState there = level.getBlockState(foot);
            if (there.is(this) && there.getValue(PART) == 0) {
                if (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(there, level, foot)) {
                    level.setBlock(foot, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                } else {
                    level.destroyBlock(foot, true, player);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * A Wire Rope or a Gondola used on any block of it goes to the item (stringing, hanging a gondola on its wheel), not
     * into its slots as cargo; anything else as on every machine.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (stack.getItem() instanceof dev.nooktech.zipline.ZiplineCableItem || stack.getItem() instanceof GondolaItem) {
            return InteractionResult.PASS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /**
     * Whether {@code actor} may break every block of the station that {@code state} at {@code pos} is part of - all come
     * down together, and a claim divided by height may hold one of them (the review of 2026-12-05). {@code except} not
     * asked again: the block whose own breaking is being asked now, or null. True for any other block.
     */
    public static boolean mayBreakWhole(ServerLevel level, BlockPos pos, BlockState state, Player actor, @Nullable BlockPos except) {
        if (!(state.getBlock() instanceof RopewayStationBlock)) {
            return true;
        }
        BlockPos foot = footOf(state, pos);
        for (int up = 0; up < HEIGHT; up++) {
            BlockPos part = foot.above(up);
            BlockState there = level.getBlockState(part);
            if (!part.equals(except) && there.getBlock() instanceof RopewayStationBlock && there.getValue(PART) == up
                    && !dev.nookworks.feature.Permission.mayBreak(level, part, actor)) {
                return false;
            }
        }
        return true;
    }

    /** The foot of the station at {@code pos}, where everything is kept. */
    public static BlockPos footOf(BlockState state, BlockPos pos) {
        return state.hasProperty(PART) ? pos.below(state.getValue(PART)) : pos;
    }

    @Override
    protected BlockPos machineAt(BlockState state, BlockPos pos) {
        return footOf(state, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int part = state.getValue(PART);
        return part == 0 ? Shapes.block() : part == HEIGHT - 1 ? TOP : FRAME;
    }

    /** Its wheel and the cable turning, now and then while a gondola on its line runs. */
    @Override
    public @Nullable SoundEvent workSound(BlockState state) {
        return state.getValue(PART) == 0 && state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.ROPEWAY_STATION_RUN.get() : null;
    }

    @Override
    protected boolean steadyPitch() {
        return true;
    }

    /** The foot's is the station's; its upper parts' hold nothing (UpperPartBlockEntity). */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new RopewayStationBlockEntity(pos, state) : dev.nooktech.machine.UpperPartBlockEntity.of(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(PART) != 0) {
            return null;
        }
        return level.isClientSide() ? createTickerHelper(type, TecBlockEntities.ROPEWAY_STATION.get(), RopewayStationBlockEntity::clientTick)
                : createTickerHelper(type, TecBlockEntities.ROPEWAY_STATION.get(), RopewayStationBlockEntity::serverTick);
    }
}
