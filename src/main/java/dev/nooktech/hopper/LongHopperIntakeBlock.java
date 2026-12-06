package dev.nooktech.hopper;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Long Hopper's intake, made of its pipe by Nookworks' Wrench: a hopper's funnel on a pipe's neck. Set under a machine it takes what the machine hands
 * down; under a chest it draws from it as a hopper does; it picks up items lying above it. Pipes join its sides and
 * bottom, and so does an outlet set with its back against them (a line with no pipe at all). The speed gear fitted
 * shows as the band round its waist ({@link #GEAR}).
 */
public class LongHopperIntakeBlock extends BaseEntityBlock {
    public static final EnumProperty<Band> GEAR = EnumProperty.create("gear", Band.class);
    /** Joined to a pipe or an outlet's back on each side but the top: a boss drawn out to it. */
    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    public static final BooleanProperty DOWN = PipeBlock.DOWN;

    /**
     * The funnel as drawn (tools/gen_models.py): its rim, the bowl's lower wall stepping in under it, the floor and the band
     * round its waist; solid to a click, so one on its bowl reaches it. Shallow, so its neck can bend out to a pipe at its
     * side under it (the user, 2026-10-26: joined at a side with nothing below, an L, not a T).
     */
    private static final VoxelShape FUNNEL = Shapes.or(Block.box(0, 14.5, 0, 16, 16, 16), Block.box(1, 11.5, 1, 15, 14.5, 15),
            Block.box(2, 11, 2, 14, 11.5, 14), Block.box(3.5, 9, 3.5, 12.5, 11, 12.5));
    /** The bowl, open over its floor: deep enough for an item lying in it under a block set on its rim. */
    private static final VoxelShape INSIDE = Block.box(2, 11.5, 2, 14, 16, 14);
    /** Its neck straight down to its block's bottom: joined below, or at no side. */
    private static final VoxelShape NECK = Block.box(5, 0, 5, 11, 9, 11);
    /** Its neck ending in the bend out to the pipes at its sides: joined at a side and not below. */
    private static final VoxelShape ELBOW = Block.box(5, 5, 5, 11, 9, 11);
    /** Where a pipe joins on each side - its length to the neck and its collar where it leaves the bend - and the collar under its neck. */
    private static final Map<Direction, VoxelShape> JOINS = Map.of(
            Direction.NORTH, Shapes.or(Block.box(5, 5, 0, 11, 11, 5), Block.box(4, 4, 2.5, 12, 12, 4.5)),
            Direction.EAST, Shapes.or(Block.box(11, 5, 5, 16, 11, 11), Block.box(11.5, 4, 4, 13.5, 12, 12)),
            Direction.SOUTH, Shapes.or(Block.box(5, 5, 11, 11, 11, 16), Block.box(4, 4, 11.5, 12, 12, 13.5)),
            Direction.WEST, Shapes.or(Block.box(0, 5, 5, 5, 11, 11), Block.box(2.5, 4, 4, 4.5, 12, 12)),
            Direction.DOWN, Block.box(4, 0, 4, 12, 2, 12));
    /** Its shape and its click shape, by the sides joined (a bit a side, {@link #JOINED_SIDES} in order). */
    private static final VoxelShape[] SHAPES = new VoxelShape[32];
    private static final VoxelShape[] CLICK_SHAPES = new VoxelShape[32];
    private static final Direction[] JOINED_SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN};
    /** The bit of {@link #JOINED_SIDES} that is its bottom. */
    private static final int BELOW = 1 << 4;

    static {
        VoxelShape hollow = Shapes.join(FUNNEL, INSIDE, BooleanOp.ONLY_FIRST);
        for (int joined = 0; joined < SHAPES.length; joined++) {
            VoxelShape joins = bendsOut(joined) ? ELBOW : NECK;
            for (int i = 0; i < JOINED_SIDES.length; i++) {
                if ((joined & 1 << i) != 0) {
                    joins = Shapes.or(joins, JOINS.get(JOINED_SIDES[i]));
                }
            }
            SHAPES[joined] = Shapes.or(hollow, joins);
            CLICK_SHAPES[joined] = Shapes.or(FUNNEL, joins);
        }
    }

    /** Whether its neck bends out to its sides rather than going on down: joined at a side, and not below. */
    private static boolean bendsOut(int joined) {
        return (joined & BELOW) == 0 && joined != 0;
    }

    /** The band round the intake's waist: the speed gear fitted, by its material. */
    public enum Band implements StringRepresentable {
        NONE, GOLD, DIAMOND, NETHERITE, VELARIUM;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public LongHopperIntakeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(GEAR, Band.NONE).setValue(NORTH, false).setValue(EAST, false)
                .setValue(SOUTH, false).setValue(WEST, false).setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GEAR, NORTH, EAST, SOUTH, WEST, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState();
        for (Direction side : Direction.values()) {
            if (side != Direction.UP) {
                state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), joins(context.getLevel(), context.getClickedPos(), side));
            }
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return dir == Direction.UP ? state : state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), joins(level, pos, dir));
    }

    /**
     * Whether what is on {@code side} joins it: a pipe (that has not that side turned off), or an outlet set with its back
     * against it, which its line reaches straight from the intake (HopperNetworks#walk) and is drawn meeting its boss.
     */
    private static boolean joins(BlockGetter level, BlockPos pos, Direction side) {
        BlockState there = level.getBlockState(pos.relative(side));
        return there.getBlock() instanceof LongHopperPipeBlock && !dev.nookworks.block.PipeSides.isOff(there, side.getOpposite())
                || LongHopperOutletBlock.fedFrom(there, side.getOpposite());
    }

    private static int joined(BlockState state) {
        int joined = 0;
        for (int i = 0; i < JOINED_SIDES.length; i++) {
            if (state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(JOINED_SIDES[i]))) {
                joined |= 1 << i;
            }
        }
        return joined;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[joined(state)];
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return CLICK_SHAPES[joined(state)];
    }

    /** A funnel on a pipe: no way through for a mob, and its rim a floor, as vanilla's hopper. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LongHopperIntakeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.LONG_HOPPER_INTAKE.get(), LongHopperIntakeBlockEntity::serverTick);
    }

    /**
     * The Long Hopper in hand is set down against it, a pipe laid on without crouching (the user, 2026-10-24); any other
     * block in hand opens it, as anything else does (the user, 2026-11-29: 「手にアイテム持ってると開けない」 - every block
     * was set down until then), and is set against it crouching, as against any machine. A plain use of a wrench makes it
     * an outlet, giving back what it holds (LongHopperRoles). A speed gear opens it too (fitted in its screen), as a hopper
     * opens whatever is in hand.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        InteractionResult wrenched = LongHopperRoles.used(stack, state, level, pos, player, hand, hit);
        if (wrenched != null) {
            return wrenched;
        }
        return stack.getItem() instanceof LongHopperItem ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof LongHopperIntakeBlockEntity intake) {
            player.openMenu(intake);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock())) {
            HopperNetworks.changed(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        HopperNetworks.changed(level, pos);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
