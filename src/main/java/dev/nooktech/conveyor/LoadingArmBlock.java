package dev.nooktech.conveyor;

import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.kinetic.StatusClick;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Loading Arm: set on a machine standing on a Conveyor Belt (Nookworks' or the add-on's: {@link ConveyorBeltBlock#BELT_MACHINES};
 * the user, 2026-10-28: 「基本的に全部載せていい」), it reaches back over the machine's edge to the belt
 * before it, picks up one at a time what the machine takes, and drops it into the machine's top - so things that
 * machine has no use for ride on under it, and what it makes drops out of its foot onto the belt to be carried on (the
 * user, 2026-10-27). It takes the machine's top, so a belt line is laid out across the floor rather than stacked; it
 * works on the machine's own power, a little each swing ({@link LoadingArmBlockEntity}).
 * <p>
 * {@link #FACING} is the way the belt under the machine carries: the arm reaches the other way, upstream. Set down, it
 * takes that from the belt, and keeps it to the belt as it is turned.
 * <p>
 * It stands only on a machine a belt carries ({@link ConveyorBeltBlock#BELT_MACHINES}), the one place it works (the user,
 * 2026-11-23: an arm set on Nookworks' Spawn Egg Brewer or Oil Press stood in the air over it, doing nothing), and drops
 * when that machine is taken from under it. On a Nookworks machine whose top is not the block's ({@link Stand}) it brings
 * its own stand down to that machine's lid, as the add-on's own lower cabinets carry their frames up (TecMachineBlock#ARMED).
 */
public class LoadingArmBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The stand it brings down to the machine under it, that machine's own: none on a machine whose top is the block's. */
    public static final EnumProperty<Stand> STAND = EnumProperty.create("stand", Stand.class);

    /**
     * The Nookworks machines (their ids frozen) whose top is under the block's, each with the stand an arm brings down to
     * it (tools/gen_models.py's arm_stands): the Compressor's housing and the Printing Press's rollers stand short of the
     * top or the arm's footprint, the Diesel Generator's lid is its cabinet's, and the Stirring Tank is a vessel on a plinth.
     */
    public enum Stand implements StringRepresentable {
        NONE, COMPRESSOR, DIESEL_GENERATOR, PRINTING_PRESS, STIRRING_TANK;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** The stand for the machine {@code under}. */
        public static Stand of(BlockState under) {
            var id = BuiltInRegistries.BLOCK.getKey(under.getBlock());
            if (id.getNamespace().equals("nookworks")) {
                for (Stand stand : values()) {
                    if (stand != NONE && stand.getSerializedName().equals(id.getPath())) {
                        return stand;
                    }
                }
            }
            return NONE;
        }
    }
    /** Its turret at the back of the machine's top and the funnel before it, drawn facing north; the arm itself is drawn by its renderer. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(Block.box(4, 0, 8.5, 12, 8, 16),
            Block.box(4, 0, 1, 12, 4, 6.5)));

    public LoadingArmBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAND, Stand.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAND);
    }

    /** It stands on a machine a belt carries, and nowhere else. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(ConveyorBeltBlock.BELT_MACHINES);
    }

    /** The machine taken from under it, it drops; another set there, it brings that one's stand. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (direction != Direction.DOWN) {
            return state;
        }
        return state.canSurvive(level, pos) ? state.setValue(STAND, Stand.of(neighbour)) : Blocks.AIR.defaultBlockState();
    }

    /** Set down by a command or a mod (no placing asked) on a machine, it brings that machine's stand. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        Stand stand = Stand.of(level.getBlockState(pos.below()));
        if (state.getValue(STAND) != stand) {
            level.setBlock(pos, state.setValue(STAND, stand), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction belt = LoadingArmBlockEntity.beltFacing(context.getLevel(), context.getClickedPos());
        return this.defaultBlockState().setValue(FACING, belt != null ? belt : context.getHorizontalDirection())
                .setValue(STAND, Stand.of(context.getLevel().getBlockState(context.getClickedPos().below())));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /**
     * An empty hand says over the hotbar what Jade shows of it: working, or what it waits on - its machine's power, a
     * belt carrying into the machine (kinetic.StatusClick).
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return StatusClick.use(level, pos, player);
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
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LoadingArmBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.LOADING_ARM.get(), LoadingArmBlockEntity::serverTick);
    }
}
