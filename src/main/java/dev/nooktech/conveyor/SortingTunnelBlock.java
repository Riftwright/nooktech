package dev.nooktech.conveyor;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.sorter.SorterTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.material.FluidState;
import dev.nooktech.registry.TecBlocks;

/**
 * Sorting Tunnel and Precision Sorting Tunnel (仕分けトンネル, 精密仕分けトンネル; the user, 2026-11-08/10): a length of
 * Conveyor Belt with a hood over it that pushes what its two lists name off to its right or its left, and lets the rest
 * ride through (SortingTunnelBlockEntity). It is a belt of its run - carried through, driven and drawn as the belts
 * either side of it, its drums where its run ends - so a line is sorted where it runs, with nothing set over it and no
 * gap in it: a block set over a belt would have had to reach down into the belt's block for what rides there, and stood
 * where a machine on the belt stands. Its hood stands over its middle half: a pillar at each corner, a roof on them high
 * enough for what rides under it (an item is drawn upright, half a block tall: a roof at the block's top cut through
 * every one), open at both ends and at each side's outlet - what rides through shows as in any tunnel, only its roof
 * over it.
 * <p>
 * As Nookworks' sorters, two of them ({@link #tier}): the Sorting Tunnel matches as the Item Sorter does - the same
 * item - the Precision Sorting Tunnel as the Precision Sorter does, with its Exact switch and its tag and mod picker; nine
 * entries a list on both (SortingTunnelBlockEntity#LIST). No power: a redstone signal stops it (its redstone setting in
 * its screen's Settings tab).
 * <p>
 * It lies flat (no slope: its housing is level) and takes things in only at its entrance, straight in line - its sides
 * are its outlets, so no belt hands on into them round a corner, and no machine stands on its roof. A drive meets it as
 * it meets a belt - a Motor's shaft, a Drive Wheel's axle or a line of Shafts at its side, a Bevel Gearbox under it, a
 * belt beside it turning with it - so a tunnel laid over the belt a Motor drove keeps its line running (the user,
 * 2026-11-29: 「モーターとつながっているコンベアの上に仕分け機をおくと、コンベア自体が止まる」); the belt's bearing housing
 * is drawn across the outlet a drive meets, which is closed (SortingTunnelBlockEntity#takes).
 * Laid with its item it faces away from its player as a belt does; clicked onto a belt's top, its item covers that
 * belt in its line (SortingTunnelItem) - and broken by a player, a tunnel over a belt comes off it, the belt left where it
 * was, its line whole ({@link #onDestroyedByPlayer}; the user, 2026-11-14: 「壊すと、コンベアごと壊れちゃうのが少しスト
 * レス」).
 * <p>
 * It is aimed at as a box over its belt, its hood's pillars to pillars and up to its roof ({@link #SHAPES}), though only
 * its belt and roof stop what moves ({@link #SOLID}): aimed at by its pillars alone, a click from its side under the roof
 * went through its open outlet and opened nothing (the user, 2026-11-14: 「真横から上の方をクリックすると、なんか開かない」).
 */
public class SortingTunnelBlock extends ConveyorBeltBlock {
    /** Which of Nookworks' sorters it matches as: the Item Sorter's ITEM, the Precision Sorter's PRECISION. */
    public final SorterTier tier;

    /** The underside of its hood's roof, in pixels: an item on the belt drawn upright and bobbing stays under it. */
    public static final int ROOF = 21;

    /**
     * Its shape as it is aimed at and outlined, facing north: the belt's slab, and over its middle half the hood as one
     * box - its pillars at the corners (tools/gen_models_tunnels.py) and the roof on them, the open outlets between them
     * taken in, so a click anywhere on the hood finds it.
     */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(Block.box(0, 0, 0, 16, HEIGHT, 16),
            Block.box(0, HEIGHT, 4, 16, ROOF + 1, 12)));

    /**
     * What stops what moves: the belt's slab and the roof - not its pillars, which stand at the belt's edges, where an
     * item ridden along by a rail would have been pushed out of them.
     */
    private static final Map<Direction, VoxelShape> SOLID = Shapes.rotateHorizontal(Shapes.or(Block.box(0, 0, 0, 16, HEIGHT, 16),
            Block.box(0, ROOF, 4, 16, ROOF + 1, 12)));

    public SortingTunnelBlock(SorterTier tier, BlockBehaviour.Properties properties) {
        super(properties);
        this.tier = tier;
    }

    /** Laid flat, away from its player as they look, or as a run's next belt where its item continues one. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context instanceof ConveyorBeltItem.Continued run ? run.next.facing() : context.getHorizontalDirection();
        return shaped(this.defaultBlockState().setValue(FACING, facing).setValue(SLOPE, Slope.FLAT), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected boolean slopes() {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SOLID.get(state.getValue(FACING));
    }

    /**
     * A click opens its screen, whatever is held, as a machine's does - a tunnel in hand too, which is set or laid on from it
     * crouching (the user, 2026-12-17: 「手に分割トンネルをもっていると、分割トンネルのGUI開けないの、地味に不便だな」; until
     * then it was let by as a belt is, and the screen opened only with the hand emptied) - but a Conveyor Belt in hand, which
     * lays its run's next belt on from it, and Nookworks' Wrench, which turns it.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (laysFrom(stack) || stack.is(net.neoforged.neoforge.common.Tags.Items.TOOLS_WRENCH)) {
            return InteractionResult.PASS;
        }
        return this.useWithoutItem(state, level, pos, player, hit);
    }

    /** Whether {@code stack} in hand lays its run's next belt on from a tunnel clicked without crouching: a Conveyor Belt, not a tunnel. */
    public static boolean laysFrom(ItemStack stack) {
        return stack.getItem() instanceof ConveyorBeltItem && !(stack.getItem() instanceof SortingTunnelItem);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SortingTunnelBlockEntity tunnel) {
            player.openMenu(tunnel);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Broken by a player (or taken up by Nookworks' Wrench: both tunnels are in #nookworks:wrench_pickup, the user,
     * 2026-11-14), a tunnel laid over a belt comes off it: the belt it covered is left in its place, facing as it did, its
     * line whole, the tunnel's owner and its run's speed and way kept on it (ConveyorBeltBlockEntity#takeOver), and the
     * tunnel drops as its loot says. One set down on its own, or laid over a belt before tunnels kept their belts (the belt
     * was given back then), goes whole, as a belt does.
     */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean willHarvest,
            FluidState fluid) {
        if (!(level.getBlockEntity(pos) instanceof SortingTunnelBlockEntity tunnel) || !tunnel.overBelt()) {
            return super.onDestroyedByPlayer(state, level, pos, player, tool, willHarvest, fluid);
        }
        tunnel.leaveBelt();
        BlockState belt = TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(FACING, state.getValue(FACING))
                .setValue(RUNNING, state.getValue(RUNNING)).setValue(SLOPE, Slope.FLAT);
        boolean set = level.setBlock(pos, shaped(belt, level, pos), level.isClientSide() ? Block.UPDATE_ALL_IMMEDIATE : Block.UPDATE_ALL);
        if (set && level.getBlockEntity(pos) instanceof ConveyorBeltBlockEntity left && left != tunnel) {
            left.takeOver(tunnel);
        }
        return set;
    }

    /** Its block entity's type: the Sorting Tunnels' (the Splitter Tunnels have their own). */
    protected BlockEntityType<? extends SortingTunnelBlockEntity> entityType() {
        return TecBlockEntities.SORTING_TUNNEL.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SortingTunnelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, this.entityType(),
                level.isClientSide() ? ConveyorBeltBlockEntity::clientTick : SortingTunnelBlockEntity::serverTick);
    }
}
