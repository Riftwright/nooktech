package dev.nooktech.deco;

import dev.nooktech.deco.SteelBraceBlock.Slope;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Steel Brace's item. The blocks a brace crosses a bay by meet only at their corners, so past the first there is
 * nothing to set the next against: used on a brace, as scaffolding is on scaffolding, it carries that brace's line on -
 * from the end nearer the click, or the other once that one has met something. A line with both its ends met is crossed
 * by the other bar of its X, from its middle out, so a bay is finished by the same click again and again. Sneaking, the
 * brace clicked is crossed where it stands.
 */
public class SteelBraceItem extends BlockItem {
    /** How far along a line from the brace clicked the next may be set. */
    private static final int REACH = 12;

    public SteelBraceItem(SteelBraceBlock block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState there = level.getBlockState(pos);
        if (!there.is(this.getBlock())) {
            return context;
        }
        Settled next = this.next(context, pos, there);
        Player player = context.getPlayer();
        return next != null && (player == null || level.mayInteract(player, next.getClickedPos())) ? next : null;
    }

    private @Nullable Settled next(BlockPlaceContext context, BlockPos pos, BlockState there) {
        Line line;
        if (context.replacingClickedOnBlock()) {
            if (context.isSecondaryUseActive() && there.getValue(SteelBraceBlock.SLOPE) != Slope.CROSS) {
                return crossed(context, pos, there);
            }
            line = new Line(context, pos, there.getValue(SteelBraceBlock.NORMAL), clicked(context, pos, there));
        } else {
            // set against the block beside a brace: the bar that click asks for, into the brace's own block if it has not
            // that one, else on along it
            BlockState wanted = ((SteelBraceBlock) this.getBlock()).wanted(context);
            if (wanted.getValue(SteelBraceBlock.NORMAL) != there.getValue(SteelBraceBlock.NORMAL)) {
                return null;
            }
            Slope slope = wanted.getValue(SteelBraceBlock.SLOPE);
            if (!there.getValue(SteelBraceBlock.SLOPE).has(slope)) {
                return crossed(context, pos, there);
            }
            line = new Line(context, pos, there.getValue(SteelBraceBlock.NORMAL), slope);
        }
        int first = line.nearerEnd();
        End one = line.walk(0, first);
        End other = line.walk(0, -first);
        if (one.next != null || other.next != null) {
            return one.next != null ? one.next : other.next;
        }
        return one.met && other.met ? line.mate(first > 0 ? -other.steps : -one.steps, first > 0 ? one.steps : other.steps, first) : null;
    }

    /** The bar of {@code there} the click is nearer: an X's whose end is nearest, else its one. */
    private static Slope clicked(BlockPlaceContext context, BlockPos pos, BlockState there) {
        Slope slope = there.getValue(SteelBraceBlock.SLOPE);
        if (slope != Slope.CROSS) {
            return slope;
        }
        Direction.Axis normal = there.getValue(SteelBraceBlock.NORMAL);
        return along(context, pos, SteelBraceBlock.a(normal)) * along(context, pos, SteelBraceBlock.b(normal)) >= 0 ? Slope.RISING : Slope.FALLING;
    }

    /** Where the click is along {@code axis} from the middle of {@code pos}. */
    private static double along(BlockPlaceContext context, BlockPos pos, Direction.Axis axis) {
        return context.getClickLocation().get(axis) - pos.get(axis) - 0.5;
    }

    private static Settled crossed(BlockPlaceContext context, BlockPos pos, BlockState there) {
        return new Settled(context, pos, there.setValue(SteelBraceBlock.SLOPE, Slope.CROSS));
    }

    /** One bar's line: {@code slope} in a plane facing along {@code normal}, through {@code pos} (its step 0). */
    private final class Line {
        private final BlockPlaceContext context;
        private final BlockPos pos;
        private final Direction.Axis normal;
        private final Slope slope;

        Line(BlockPlaceContext context, BlockPos pos, Direction.Axis normal, Slope slope) {
            this.context = context;
            this.pos = pos;
            this.normal = normal;
            this.slope = slope;
        }

        /** The block {@code steps} along it: up its first axis, and up or down its second as it slopes. */
        BlockPos at(int steps) {
            return this.pos.relative(SteelBraceBlock.a(this.normal), steps)
                    .relative(SteelBraceBlock.b(this.normal), this.slope == Slope.RISING ? steps : -steps);
        }

        /** Which way along it the click is, from the middle of its block: 1 or -1. */
        int nearerEnd() {
            double a = along(this.context, this.pos, SteelBraceBlock.a(this.normal));
            double b = along(this.context, this.pos, SteelBraceBlock.b(this.normal));
            return (this.slope == Slope.RISING ? a + b : a - b) >= 0 ? 1 : -1;
        }

        /** Its bar set at {@code steps}: alone where there is room, as an X where the other is. Null where neither goes. */
        @Nullable Settled set(int steps) {
            BlockPos to = this.at(steps);
            Level level = this.context.getLevel();
            BlockState there = level.getBlockState(to);
            if (this.ours(there)) {
                return there.getValue(SteelBraceBlock.SLOPE).has(this.slope) ? null : crossed(this.context, to, there);
            }
            if (there.is(SteelBraceItem.this.getBlock()) || !level.isInWorldBounds(to) || !there.canBeReplaced(this.context)) {
                return null;
            }
            return new Settled(this.context, to, SteelBraceItem.this.getBlock().defaultBlockState()
                    .setValue(SteelBraceBlock.NORMAL, this.normal).setValue(SteelBraceBlock.SLOPE, this.slope));
        }

        private boolean ours(BlockState there) {
            return there.is(SteelBraceItem.this.getBlock()) && there.getValue(SteelBraceBlock.NORMAL) == this.normal;
        }

        private boolean runsAt(int steps) {
            BlockState there = this.context.getLevel().getBlockState(this.at(steps));
            return this.ours(there) && there.getValue(SteelBraceBlock.SLOPE).has(this.slope);
        }

        /** Along it from {@code from}, the way {@code way}, past the braces it has to where the next goes or it meets something. */
        End walk(int from, int way) {
            for (int steps = 1; steps <= REACH; steps++) {
                int here = from + way * steps;
                if (!this.runsAt(here)) {
                    Settled next = this.set(here);
                    return new End(next, steps - 1, next == null);
                }
            }
            return new End(null, REACH, false);
        }

        /**
         * The next brace of the line crossing this one, which runs from {@code lo} to {@code hi} and is met at both: the two
         * cross at this one's middle - in its middle block, or, of an even number, at the corner between its middle two,
         * where the other line has the two blocks beside them. From there outward, the end nearer the click first.
         */
        @Nullable Settled mate(int lo, int hi, int first) {
            int middle = Math.floorDiv(lo + hi, 2);
            if ((hi - lo) % 2 == 0) {
                Line mate = new Line(this.context, this.at(middle), this.normal, this.slope.mate());
                return mate.from(0, 0, first);
            }
            // the block beside the middle two along the first axis, then its line's next back: the one beside them the other way
            Line mate = new Line(this.context, this.at(middle).relative(SteelBraceBlock.a(this.normal), 1), this.normal, this.slope.mate());
            return mate.from(-1, 0, first);
        }

        /** The first of its blocks still without it: {@code lo} to {@code hi} first, then out from them both ways. */
        private @Nullable Settled from(int lo, int hi, int first) {
            for (int steps = hi; steps >= lo; steps--) {
                if (!this.runsAt(steps)) {
                    Settled here = this.set(steps);
                    if (here != null) {
                        return here;
                    }
                }
            }
            End one = this.runsAt(first > 0 ? hi : lo) ? this.walk(first > 0 ? hi : lo, first) : new End(null, 0, true);
            if (one.next != null) {
                return one.next;
            }
            return this.runsAt(first > 0 ? lo : hi) ? this.walk(first > 0 ? lo : hi, -first).next : null;
        }
    }

    /** Where a line ends one way: the brace that would carry it on, how many it has past the first, whether it met something. */
    private record End(@Nullable Settled next, int steps, boolean met) {
    }

    /** A placement settled on: this brace, in this block. */
    static final class Settled extends BlockPlaceContext {
        private final BlockState state;

        Settled(BlockPlaceContext context, BlockPos pos, BlockState state) {
            super(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(),
                    new BlockHitResult(Vec3.atCenterOf(pos), context.getClickedFace(), pos, false));
            this.state = state;
        }

        BlockState state() {
            return this.state;
        }
    }
}
