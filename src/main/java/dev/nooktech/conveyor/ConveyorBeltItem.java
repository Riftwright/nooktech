package dev.nooktech.conveyor;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Conveyor Belt's item. Clicked on a belt's top (a slope's treads and their risers) or its front end, it lays the next belt of that run, whichever way
 * its player looks (the user, 2026-11-05: belts would not go the way meant, and slopes were hard to lay): the same way,
 * where that belt hands on - ahead, ahead and up after a climb, ahead and down to go on descending - on the same slope, a
 * climb going on climbing and a descent descending; sneaking, the run levels off there instead. Held down, the click
 * repeats as any block's does, so a run is laid by holding the button on its end. Anywhere else - a belt's side or back,
 * any other block - it is set as it always was. The screen shows where and how it will go first (client BeltPreview).
 */
public class ConveyorBeltItem extends BlockItem {
    public ConveyorBeltItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Where and how the next belt of a run goes, laid from the belt at {@code from}. */
    public record Next(BlockPos pos, Direction facing, ConveyorBeltBlock.Slope slope) {}

    /**
     * The belt that clicking {@code hit} on {@code face} with a belt continues: a belt clicked on its top or its front end;
     * null for anything else.
     */
    public static @Nullable BlockPos continued(Level level, BlockPos hit, Direction face) {
        BlockState state = level.getBlockState(hit);
        if (!(state.getBlock() instanceof ConveyorBeltBlock)) {
            return null;
        }
        Direction facing = state.getValue(ConveyorBeltBlock.FACING);
        // a slope's top is a stair of treads: their risers face back along it, and are its top too
        boolean riser = face == facing.getOpposite() && state.getValue(ConveyorBeltBlock.SLOPE) != ConveyorBeltBlock.Slope.FLAT;
        return face == Direction.UP || face == facing || riser ? hit : null;
    }

    /**
     * The next belt after the belt at {@code from} ({@link ConveyorBeltItem}'s rule); null where there is no room for it.
     * A climb goes on climbing only with room over the next place, and a descent descending only with room under it.
     */
    public static @Nullable Next next(Level level, BlockPos from, boolean levelOff) {
        BlockState belt = level.getBlockState(from);
        Direction facing = belt.getValue(ConveyorBeltBlock.FACING);
        ConveyorBeltBlock.Slope slope = belt.getValue(ConveyorBeltBlock.SLOPE);
        BlockPos ahead = from.relative(facing);
        Next next;
        if (slope == ConveyorBeltBlock.Slope.UP) {
            BlockPos at = ahead.above();
            boolean room = level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty();
            next = new Next(at, facing, levelOff || !room ? ConveyorBeltBlock.Slope.FLAT : ConveyorBeltBlock.Slope.UP);
        } else if (slope == ConveyorBeltBlock.Slope.DOWN && !levelOff && level.getBlockState(ahead.below()).canBeReplaced()) {
            next = new Next(ahead.below(), facing, ConveyorBeltBlock.Slope.DOWN);
        } else {
            next = new Next(ahead, facing, levelOff ? ConveyorBeltBlock.Slope.FLAT : ConveyorBeltBlock.slopeFor(level, ahead, facing));
        }
        return level.getBlockState(next.pos()).canBeReplaced() ? next : null;
    }

    /** A placement redirected to a run's next belt, carrying how it lies. */
    public static final class Continued extends BlockPlaceContext {
        public final Next next;

        Continued(Level level, @Nullable Player player, InteractionHand hand, ItemStack stack, Next next) {
            super(level, player, hand, stack, new BlockHitResult(Vec3.atCenterOf(next.pos()), Direction.UP, next.pos(), false));
            this.next = next;
        }
    }

    /** A click on a belt's top or front end lays its run's next belt (see the class notes); else as any block. */
    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        BlockPos clicked = context.replacingClickedOnBlock() ? context.getClickedPos()
                : context.getClickedPos().relative(context.getClickedFace().getOpposite());
        BlockPos from = continued(context.getLevel(), clicked, context.getClickedFace());
        if (from == null) {
            return context;
        }
        Player player = context.getPlayer();
        Next next = next(context.getLevel(), from, player != null && player.isSecondaryUseActive());
        if (next == null) {
            return null;
        }
        // laid where the next belt goes, or nowhere: a place replaceable only for the context-free test (snow two layers
        // deep and more) moved the placement a block up, setting the belt over whatever stood there (r21 review, T02-3)
        Continued continued = new Continued(context.getLevel(), player, context.getHand(), context.getItemInHand(), next);
        return continued.canPlace() && continued.getClickedPos().equals(next.pos()) ? continued : null;
    }
}
