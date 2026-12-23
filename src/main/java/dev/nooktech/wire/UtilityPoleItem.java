package dev.nooktech.wire;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * The Utility Pole's item. Used on a pole's side it raises that pole by a block, as one set on its top is (the user,
 * 2026-12-22: the top of a pole three blocks high is out of reach from the ground) - the way the game's scaffolding goes
 * up. With no room over the pole it sets nothing; sneaking, it is set beside the pole as any block.
 * <p>
 * The place is worked out before the game's own placing begins ({@link #place}), not in its updatePlacementContext as
 * scaffolding's is: the game first asks whether the block the click points into can be replaced, and beside a pole
 * stands a cable, a fence or another pole as often as air - scaffolding passes that only because it is replaced by
 * its own item.
 */
public class UtilityPoleItem extends BlockItem {
    public UtilityPoleItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPlaceContext over = this.over(context);
        return over == null ? InteractionResult.FAIL : super.place(over);
    }

    /** Where this click sets the pole: over the pole whose side was clicked, null with no room there; else as clicked. */
    private @Nullable BlockPlaceContext over(BlockPlaceContext context) {
        if (context.replacingClickedOnBlock() || context.isSecondaryUseActive() || !context.getClickedFace().getAxis().isHorizontal()) {
            return context;
        }
        Level level = context.getLevel();
        BlockPos hit = context.getClickedPos().relative(context.getClickedFace().getOpposite());
        if (!level.getBlockState(hit).is(this.getBlock())) {
            return context;
        }
        BlockPos.MutableBlockPos over = hit.mutable().move(Direction.UP);
        while (level.getBlockState(over).is(this.getBlock())) {
            over.move(Direction.UP);
        }
        if (over.getY() > level.getMaxY() || !level.getBlockState(over).canBeReplaced()) {
            return null;
        }
        return BlockPlaceContext.at(context, over.immutable(), Direction.UP);
    }
}
