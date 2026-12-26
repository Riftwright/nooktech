package dev.nooktech.power;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Solar Trough (SolarTroughBlockEntity): a steel pedestal with its engine and dynamo, the trough of mirrors on an
 * axle at its top, turned through the day to face the sun and back east through the night (client.SolarTroughRenderer).
 * The trough is wider than its block, so troughs stand in north-south rows - end to end they read as one long trough -
 * with two clear blocks to the next row (TroughSweep: anything in its way stops it). Its trough is solid as it stands
 * (getCollisionShape): it is stood on and walked into, not through. An empty hand reads what it makes and why. It
 * makes no sound (the user, 2026-12-26: 「音いらないんじゃない？太陽発電って音なるの？」).
 */
public class SolarTroughBlock extends BaseEntityBlock {
    /** The pedestal and the axle's bearing: what is outlined, clicked and built against. */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 3, 14), Block.box(5, 3, 5, 11, 12, 11), Block.box(4, 12, 1, 12, 16, 15));
    /** Its collision's turns, in degrees: one shape for each step from stop to stop, the trough held to the nearest. */
    private static final float SOLID_STEP = 5;
    /** The pedestal with the trough at each step's turn, from the east stop (SolarTroughBlockEntity#REACH) to the west. */
    private static final VoxelShape[] SOLID = new VoxelShape[Math.round(2 * SolarTroughBlockEntity.REACH / SOLID_STEP) + 1];

    static {
        for (int k = 0; k < SOLID.length; k++) {
            SOLID[k] = Shapes.or(SHAPE, TroughSweep.solid(-SolarTroughBlockEntity.REACH + k * SOLID_STEP));
        }
    }

    public SolarTroughBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(MachineBlockEntity.RUNNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MachineBlockEntity.RUNNING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /**
     * The pedestal and its trough as it stands now, roughly (the user, 2026-12-02: 「ざっくりでいいから当たり判定があった
     * ほうがいいんじゃないかな。プレイヤー貫通しちゃう。」): turned to the sun, upright while anything is in its way
     * (SolarTroughBlockEntity#solidTurn, the same on server and client), held to the nearest of its shapes - the sun moves
     * so slowly that a step is passed every few minutes. Reaching past its block, it is looked at by what stands beside
     * it too (a block's collision may reach one block out) - though the game looks at what reaches past a block's corner
     * (beside it and above it at once) only for what overlaps its own column or row, so a thing wholly over the mirror
     * beside the pedestal falls through it (the 2026-12-04 review; solid only with blocks of its own there). For the
     * shapes the game keeps for each state (asked of an empty world: whether it reaches past its block at all) upright;
     * not yet set down - asked whether it may be, a player standing beside - its pedestal alone (upright, its mirror
     * kept it from being set down by one standing next to its place).
     */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof SolarTroughBlockEntity trough) {
            return solid(trough.solidTurn());
        }
        return level == net.minecraft.world.level.EmptyBlockGetter.INSTANCE ? solid(0) : SHAPE;
    }

    /** The pedestal and the trough at {@code turn} degrees off the zenith, held to the nearest step. */
    public static VoxelShape solid(float turn) {
        int k = Math.round((turn + SolarTroughBlockEntity.REACH) / SOLID_STEP);
        return SOLID[Math.max(0, Math.min(SOLID.length - 1, k))];
    }

    /** What is set on it or hung from it is held by the pedestal and bearing alone, as before its trough was solid. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarTroughBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.SOLAR_TROUGH.get(), SolarTroughBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SolarTroughBlockEntity trough) {
            trough.readout(player::sendOverlayMessage);
        }
        return InteractionResult.SUCCESS;
    }
}
