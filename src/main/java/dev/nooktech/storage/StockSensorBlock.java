package dev.nooktech.storage;

import java.util.EnumMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * The Stock Sensor (在庫センサー): a small box set on a Storage Cable - its back against the cable, which plugs into it with
 * its flange, as into a container - that counts one item across the cable's network and says so in redstone (see
 * {@link StockSensorBlockEntity}). Set down, its back is against the block clicked, any of the six ways; it reads only
 * through its back. Its lamp is lit while it gives a signal. It gives that signal on every side, as a redstone block does,
 * and a comparator reads the same strength off it.
 */
public class StockSensorBlock extends BaseEntityBlock implements StorageReader {
    /** The way its face looks: its back is against the block the other way. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** Whether it gives a signal now: its lamp lit. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** Its shape for each way it faces: a plate ten pixels across against its back and a box as wide five deep on it, as one. */
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            Direction back = facing.getOpposite();
            SHAPES.put(facing, toward(back, 3, 13, 0, 6));
        }
    }

    public StockSensorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(LIT, false));
    }

    /** A box reaching from the face toward {@code dir}: {@code a..b} across, {@code near..far} pixels in from that face. */
    private static VoxelShape toward(Direction dir, double a, double b, double near, double far) {
        return switch (dir) {
            case NORTH -> Block.box(a, a, near, b, b, far);
            case SOUTH -> Block.box(a, a, 16 - far, b, b, 16 - near);
            case WEST -> Block.box(near, a, a, far, b, b);
            case EAST -> Block.box(16 - far, a, a, 16 - near, b, b);
            case DOWN -> Block.box(a, near, a, b, far, b);
            case UP -> Block.box(a, 16 - far, a, b, 16 - near, b);
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Its back against the face clicked: on a cable's side, it faces out of it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    /** It reads the network only through its back. */
    @Override
    public boolean readsFrom(BlockState state, Direction side) {
        return side == state.getValue(FACING).getOpposite();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StockSensorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.STOCK_SENSOR.get(), StockSensorBlockEntity::serverTick);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** Its signal, on every side alike: weak, as a redstone block's is (it powers what is beside it, not through it). */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof StockSensorBlockEntity sensor ? sensor.signal() : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** A comparator reads the strength it gives. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof StockSensorBlockEntity sensor ? sensor.signal() : 0;
    }

    /**
     * Taken away, the comparators reading it through a block are told (r24 review, CX-06 / GM-05: one held its old
     * strength until something else changed by it), as vanilla's containers and Nookworks' pots tell them.
     */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    /** Turned by the Wrench (the same block, another face), it reads what is at its back now at once (r24 review, Gemini's suggestion 3). */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && oldState.is(this) && oldState.getValue(FACING) != state.getValue(FACING)
                && level.getBlockEntity(pos) instanceof StockSensorBlockEntity sensor) {
            sensor.turned(); // its block entity still holds the old state here: walked again on its next tick, as it is now
        }
    }

    /** A cable laid or cut at its back: it walks its network again at once (anything else waits for its next walk). */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
            net.minecraft.world.level.redstone.@Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StockSensorBlockEntity sensor) {
            sensor.lookAgain();
        }
    }

    /** A wrench passes through to whatever Nookworks' Wrench does; anything else opens its screen. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (stack.is(Tags.Items.TOOLS_WRENCH)) {
            return InteractionResult.PASS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StockSensorBlockEntity sensor) {
            player.openMenu(sensor);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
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
