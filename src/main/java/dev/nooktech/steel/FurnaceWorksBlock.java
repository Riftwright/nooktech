package dev.nooktech.steel;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A piece of a built brick furnace's works standing in the air round its bricks ({@link FurnaceWorks}): unseen - the
 * furnace's renderer draws the pipes - but as solid as they look, its outline theirs. Its state says whose it is: the
 * furnace's kind, the way its door faces, and where it stands from the door ({@link #ACROSS} the front, {@link #UP},
 * {@link #BACK}). It is the furnace's, not the player's: no hand breaks it, a pick gives the furnace; it goes when the
 * furnace stops standing built, and one whose furnace is gone without taking it goes at a random tick. A click on it does
 * nothing of its own, as on the furnace's bricks: a block in hand is set against it, and the furnace's screen opens at its
 * door only (the user, 2026-11-26: a click on the Blast Furnace's white pipe opening its screen read as a bug - 「これって
 * バグだよね？」 - and of the three ways put, 「２」).
 */
public class FurnaceWorksBlock extends Block {
    public enum Kind implements StringRepresentable {
        COKE_OVEN, BLAST_FURNACE;

        public BrickStructure structure() {
            return this == COKE_OVEN ? BrickStructure.COKE_OVEN : BrickStructure.BLAST_FURNACE;
        }

        static Kind of(BrickStructure structure) {
            return structure == BrickStructure.COKE_OVEN ? COKE_OVEN : BLAST_FURNACE;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Across the front from the door, one each way (0 is a block to the door's left as the clockwise way goes, 1 the door's own column). */
    public static final IntegerProperty ACROSS = IntegerProperty.create("across", 0, 2);
    public static final IntegerProperty UP = IntegerProperty.create("up", 0, 5);
    /** Back from the front: 0 the front row, 2 the back row, 3 the air behind it. */
    public static final IntegerProperty BACK = IntegerProperty.create("back", 0, 3);

    private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public FurnaceWorksBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(KIND, Kind.BLAST_FURNACE).setValue(FACING, Direction.SOUTH)
                .setValue(ACROSS, 1).setValue(UP, 0).setValue(BACK, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND, FACING, ACROSS, UP, BACK);
    }

    /** Where a piece stands from its door, in the world's axes, for a door facing {@code front}. */
    private static BlockPos offset(Direction front, int across, int up, int back) {
        return BrickStructure.at(BlockPos.ZERO, front, across - 1, up, back);
    }

    private static BlockPos offset(BlockState state) {
        return offset(state.getValue(FACING), state.getValue(ACROSS), state.getValue(UP), state.getValue(BACK));
    }

    /** The piece of a furnace of {@code structure} facing {@code front} standing at {@code cell} from its door. */
    static BlockState of(BrickStructure structure, Direction front, BlockPos cell) {
        Direction acrossWay = front.getClockWise();
        Direction backWay = front.getOpposite();
        int across = cell.getX() * acrossWay.getStepX() + cell.getZ() * acrossWay.getStepZ();
        int back = cell.getX() * backWay.getStepX() + cell.getZ() * backWay.getStepZ();
        return TecBlocks.FURNACE_WORKS.get().defaultBlockState().setValue(KIND, Kind.of(structure)).setValue(FACING, front)
                .setValue(ACROSS, across + 1).setValue(UP, cell.getY()).setValue(BACK, back);
    }

    /** Whether {@code state} is the piece of that furnace standing at {@code cell} from its door. */
    static boolean belongs(BlockState state, BrickStructure structure, Direction front, BlockPos cell) {
        return state.is(TecBlocks.FURNACE_WORKS.get()) && state == of(structure, front, cell);
    }

    /** Where its furnace's door stands. */
    public static BlockPos door(BlockState state, BlockPos pos) {
        return pos.subtract(offset(state));
    }

    /**
     * The throat takes a charge for its furnace and has no block entity: set - which may be long after the furnace stands
     * built, once whoever stood in its way steps out - or gone, it says so itself.
     */
    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            level.invalidateCapabilities(pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        level.invalidateCapabilities(pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, s -> FurnaceWorks.cells(s.getValue(KIND).structure(), BlockPos.ZERO, s.getValue(FACING))
                .getOrDefault(offset(s), Shapes.empty()));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /**
     * One out behind its furnace's back wall gives way to a block set there, as grass does: it stood there for good, no
     * hand able to break it, and a second furnace laid back to back could never be finished, nor a wall behind it (U6-3).
     * Its furnace sets none where a block stands, and draws the pipe only where it has room. Its own column and roof keep theirs.
     */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return state.getValue(BACK) == 3;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(state.getValue(KIND) == Kind.COKE_OVEN ? TecItems.COKE_OVEN.get() : TecItems.BLAST_FURNACE.get());
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    /** A piece whose furnace is gone, or no longer stands built, goes: the furnace takes its own away, this is for one it missed. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(door(state, pos)) instanceof BrickFurnaceBlockEntity furnace) || !furnace.formed()
                || furnace.structure() != state.getValue(KIND).structure()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }
}
