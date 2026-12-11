package dev.nooktech.transport;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Coordinate Transporter's exit (the user, 2026-12-09: 「指定された座標には、当たり判定のない四角いモヤモヤ見たいなのが出る（モードに
 * よって色が変わる）そこにケーブルとかパイプとかつなぐ」): a swirling square in the cell of one of its coordinates, coloured by its
 * mode, its mouth toward its facing. A block with no collision - players, mobs and hands pass through it and nothing happens
 * - but a block entity, so Nookworks' Energy Cable and Copper Pipe join it as they join a machine (its block entity offers
 * what its mode moves). It stands as an End portal does: no hand, tool, explosion, Wither or dragon breaks it, nothing
 * pushes it, no liquid washes it away. Only its transporter opens and closes it ({@link CoordinateTransporterBlockEntity}):
 * it grows as it opens and shrinks away as it closes ({@link #STAGE}), the transporter's block entity ticking that out.
 */
public class TransporterExitBlock extends BaseEntityBlock {
    public static final EnumProperty<TransporterMode> MODE = EnumProperty.create("mode", TransporterMode.class);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** How far open: 0 a speck, {@link #OPEN} the whole cell. */
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    public static final BooleanProperty CLOSING = BooleanProperty.create("closing");
    public static final int OPEN = 3;
    private static final VoxelShape[] SHAPES = {Block.box(6, 6, 6, 10, 10, 10), Block.box(4, 4, 4, 12, 12, 12), Block.box(2, 2, 2, 14, 14, 14),
            Shapes.block()};

    /** Server thread only: a transporter is setting a block in one of its exits' cells now, which the exit gives way to. */
    private static boolean giving;

    public TransporterExitBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(MODE, TransporterMode.ENERGY).setValue(FACING, Direction.DOWN)
                .setValue(STAGE, 0).setValue(CLOSING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MODE, FACING, STAGE, CLOSING);
    }

    /** An exit of {@code mode} facing {@code facing}, as it is set down: a speck, to grow open. */
    public static BlockState opening(TransporterMode mode, Direction facing) {
        return dev.nooktech.registry.TecBlocks.TRANSPORTER_EXIT.get().defaultBlockState().setValue(MODE, mode).setValue(FACING, facing);
    }

    /** Runs {@code placing} with exits giving way to the block it sets, as air would. */
    static void giving(Runnable placing) {
        boolean was = giving;
        giving = true;
        try {
            placing.run();
        } finally {
            giving = was;
        }
    }

    /** What a click finds: the swirl as large as it is now. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(STAGE)];
    }

    /** Nothing: walked, flown and reached through. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * Motes of its mode's colour drawn in toward it while it is open: from a little way out round the cell they drift to
     * its middle, as if the air were pulled into the hole; none while it opens or closes.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (state.getValue(STAGE) != OPEN || state.getValue(CLOSING) || random.nextInt(3) != 0) {
            return;
        }
        net.minecraft.world.phys.Vec3 middle = net.minecraft.world.phys.Vec3.atCenterOf(pos);
        net.minecraft.world.phys.Vec3 from = middle.add((random.nextDouble() - 0.5) * 2.2, (random.nextDouble() - 0.5) * 2.2,
                (random.nextDouble() - 0.5) * 2.2);
        net.minecraft.world.phys.Vec3 pull = middle.subtract(from).scale(0.06);
        level.addParticle(new net.minecraft.core.particles.DustParticleOptions(state.getValue(MODE).colour() & 0xFFFFFF, 0.7F),
                from.x, from.y, from.z, pull.x, pull.y, pull.z);
    }

    /** A player's block is set beside it, never in it; only its own transporter's block replaces it ({@link #giving}). */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return giving;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return ItemStack.EMPTY;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TransporterExitBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.TRANSPORTER_EXIT.get(), TransporterExitBlockEntity::serverTick);
    }
}
