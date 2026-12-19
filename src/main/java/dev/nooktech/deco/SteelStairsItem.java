package dev.nooktech.deco;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Steel Stairs' item (the user, 2026-12-18: 「全然思った位置に設置できない」). A flight climbs a block up and one on
 * at a time and is mostly left open underneath, so no face of a stair touches the place its next one goes, and a click
 * on a rail's top set the stair a step low or aside. Used on a Steel Stair, it carries that stair's flight on instead
 * ({@link #useOn}): clicked on the upper half of the stair, a block up and on past the head of its flight;
 * on the lower half, a block down and back past its foot - facing the way the flight climbs, as the Steel Brace carries
 * its line, up to {@link #REACH} along it. Where that place is taken, it sets nothing. Clicked on a stair's outer side,
 * it is set beside it facing the same way, widening the stair. Set anywhere else it faces the way its player looks, as
 * vanilla's stairs do, but for one set where a single catwalk is a block up beside it: it climbs to that catwalk
 * (SteelStairsBlock#getStateForPlacement). Sneaking, it is set as any block is. The screen shows where and how it will
 * go first (client StairsPreview).
 */
public class SteelStairsItem extends BlockItem {
    /** How far along a flight from the stair clicked the next may be set (as the Steel Brace's line). */
    public static final int REACH = 12;
    /** How near a click on a stair's side must be to its edge to be on its outer face, not a rail's inner one. */
    private static final double EDGE = 0.01;

    public SteelStairsItem(SteelStairsBlock block, Item.Properties properties) {
        super(block, properties);
    }

    /** A placement settled on: a stair at {@code pos}, climbing {@code facing}. */
    public static final class Placed extends BlockPlaceContext {
        public final Direction facing;

        Placed(BlockPlaceContext context, BlockPos pos, Direction facing) {
            super(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(),
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            this.facing = facing;
        }
    }

    /**
     * Whether {@code context}'s click carries the flight of the stair clicked on ({@link #useOn}): a Steel Stair clicked, by
     * a player not sneaking who may build.
     */
    public static boolean carriesOn(BlockPlaceContext context, BlockHitResult hit) {
        Player player = context.getPlayer();
        return player != null && !player.isSecondaryUseActive() && player.mayBuild()
                && context.getLevel().getBlockState(hit.getBlockPos()).getBlock() instanceof SteelStairsBlock;
    }

    /**
     * Where the stair clicked through {@code hit} carries its flight on to (see the class notes): its side's outer face
     * beside it, else the upper half up its flight and the lower half down it; null where the place is taken, past
     * {@link #REACH}, out of the world or not the player's to build on.
     */
    public static @Nullable Placed carried(BlockPlaceContext context, BlockHitResult hit) {
        Level level = context.getLevel();
        BlockPos pos = hit.getBlockPos();
        BlockState stair = level.getBlockState(pos);
        if (!(stair.getBlock() instanceof SteelStairsBlock)) {
            return null;
        }
        Direction up = stair.getValue(SteelStairsBlock.FACING);
        Direction face = hit.getDirection();
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        BlockPos to = null;
        if (face.getAxis() != up.getAxis() && face.getAxis().isHorizontal() && outer(local, face)) {
            to = pos.relative(face);
        } else {
            // the stair's treads climb from its foot (along 0) to its head (along 1) as high as they go on: the click's
            // place up that slope, below its middle or above it
            double along = local.get(up.getAxis());
            if (up.getAxisDirection() == Direction.AxisDirection.NEGATIVE) {
                along = 1 - along;
            }
            boolean upper = along + local.y > 1;
            Direction way = upper ? up : up.getOpposite();
            BlockPos at = pos;
            for (int steps = 0; steps < REACH && to == null; steps++) {
                at = at.relative(way).above(upper ? 1 : -1);
                if (!SteelStairsBlock.flight(level.getBlockState(at), up)) {
                    to = at;
                }
            }
        }
        if (to == null || !level.isInWorldBounds(to)) {
            return null;
        }
        Player player = context.getPlayer();
        Placed placed = new Placed(context, to, up);
        // set there or nowhere: a place replaceable only for the context-free test moves a placement a block up
        return placed.canPlace() && placed.getClickedPos().equals(to) && (player == null || level.mayInteract(player, to)) ? placed : null;
    }

    /** Whether a click at {@code local} on a side {@code face} is on the block's outer face there. */
    private static boolean outer(Vec3 local, Direction face) {
        double at = local.get(face.getAxis());
        return face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? at >= 1 - EDGE : at <= EDGE;
    }

    /**
     * Where a click through {@code hit} with these stairs in {@code hand} would set one, and how it would be placed:
     * the flight carried on from a stair clicked, else as any block; null where none would be set (the place taken, or
     * someone standing in it). As the click works it out, for the screen's preview.
     */
    public @Nullable BlockPlaceContext placing(Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, hit);
        BlockPlaceContext settled;
        if (carriesOn(context, hit)) {
            settled = carried(context, hit);
        } else {
            settled = context.canPlace() ? this.updatePlacementContext(context) : null;
        }
        return settled != null && settled.canPlace() && this.getPlacementState(settled) != null ? settled : null;
    }

    /**
     * A Steel Stair clicked with these, not sneaking: its flight carried on (see the class notes), or nothing set - and
     * the click ends there, the game going on to no placement of its own. Here, not in the stair's own use of the click,
     * which the game follows with the item's placement against the face clicked when it sets nothing, and so that the
     * stair set goes through the game's placing of an item (NeoForge's block-place event, which claims may refuse).
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside());
        BlockPlaceContext placing = new BlockPlaceContext(context);
        if (!carriesOn(placing, hit)) {
            return super.useOn(context);
        }
        Placed placed = carried(placing, hit);
        return placed == null ? InteractionResult.FAIL : this.place(placed);
    }
}
