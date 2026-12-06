package dev.nooktech.deco;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * A Steel Ladder (鋼鉄のはしご): vanilla's ladder in black iron (the user, 2026-11-03) - two stiles standing off the wall
 * on a bracket, four steel rungs a block. Climbed exactly as vanilla's is: a {@link LadderBlock} (set against a wall,
 * held up by it, waterlogged), in #minecraft:climbable, so it climbs, holds a sneaking climber and takes an open trapdoor
 * over it as a ladder does. A catwalk leaves its rail open at it as at any ladder (CatwalkBlock#railed), beside it or
 * coming up from the walk below. Solid whatever its shape (forceSolidOn), as the add-on's other steel, so a bucket of
 * water poured on it washes none of it away.
 * <p>
 * The top of a ladder finishes where it goes ({@link #TOP}; the user, 2026-11-08, with two pictures): up to a catwalk -
 * on the wall's top, or beside or behind the climber at the level over the ladder - its stiles reach on to the catwalk's
 * deck, so the climber's hands end at the walkway, not two pixels under it (「上り先にキャットウォークがあるときは、あと
 * 数ピクセルだけ上まで伸ばす」); up a wall that ends there, nothing over the ladder nor over the wall's top, its stiles rise
 * past the top and bend back over the edge down onto the roof, a rooftop access ladder's goose-neck (「屋上によくある梯子
 * みたいに、上に引っ掛ける形」). Either is drawn only: the ladder's shape is vanilla's still, so nothing of the hook stands
 * in the way of a climber stepping off between its rails. Worked out from the blocks round it whenever one changes - over
 * it and the wall, by the ladder's own shape update; over the wall's top and beside the step, which are no neighbours of
 * its, by the change's notice to theirs ({@link Refit}).
 */
public class SteelLadderBlock extends LadderBlock {
    /** How the top of a ladder finishes: on (another rung over it, or nothing to finish with), at a catwalk, or hooked over a roof's edge. */
    public static final EnumProperty<Top> TOP = EnumProperty.create("top", Top.class);

    public SteelLadderBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(TOP, Top.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TOP);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : topped(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState shaped = super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
        return shaped.is(this) ? topped(shaped, level, pos) : shaped;
    }

    /** A catwalk a block up and one aside opens its rail over it (SteelStairsBlock#refitDiagonals). */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) {
            SteelStairsBlock.refitDiagonals(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        SteelStairsBlock.refitDiagonals(level, pos);
    }

    /** {@code state}, a Steel Ladder at {@code pos}, with its top as the blocks round it have it. */
    public static BlockState topped(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(TOP, top(level, pos, state.getValue(FACING)));
    }

    /**
     * How a ladder at {@code pos} facing {@code facing} (its wall behind it) finishes at its top. Nothing to finish with
     * where something stands over it that a body bumps into - another rung of ladder among them, so only the topmost
     * finishes. Else at a catwalk where the climber steps off: on the wall's top, at either side of the step, or behind
     * it. Else hooked over the edge, where the wall ends there: nothing over the wall's top to bump into, and the wall's
     * top whole, for the hook to come down on.
     */
    public static Top top(BlockGetter level, BlockPos pos, Direction facing) {
        BlockPos above = pos.above();
        BlockState over = level.getBlockState(above);
        if (over.getBlock() instanceof LadderBlock || !over.getCollisionShape(level, above).isEmpty()) {
            return Top.NONE;
        }
        BlockPos wall = pos.relative(facing.getOpposite());
        BlockPos roof = wall.above();
        for (BlockPos step : new BlockPos[] {roof, above.relative(facing.getClockWise()), above.relative(facing.getCounterClockWise()),
                above.relative(facing)}) {
            if (level.getBlockState(step).getBlock() instanceof CatwalkBlock) {
                return Top.CATWALK;
            }
        }
        if (level.getBlockState(roof).getCollisionShape(level, roof).isEmpty() && level.getBlockState(wall).isFaceSturdy(level, wall, Direction.UP)) {
            return Top.HOOK;
        }
        return Top.NONE;
    }

    /** How a ladder's top finishes (see {@link SteelLadderBlock}). */
    public enum Top implements StringRepresentable {
        /** Plain: another rung over it, or nothing a top finishes with. */
        NONE,
        /** Its stiles on up to the deck of the catwalk it climbs to. */
        CATWALK,
        /** Its stiles over the wall's edge onto the roof: a goose-neck. */
        HOOK;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * A block set down or taken away a block up and one aside of a ladder - over its wall's top, beside or behind the
     * step off it - is no neighbour of the ladder's, so its shape is not updated for it: told here, from the change's
     * notice to the blocks round it (NeoForge's, on every change that tells its neighbours), the ladder under it finishes
     * its top anew. Server only; the client is sent the ladder's new state.
     */
    @EventBusSubscriber(modid = NookTech.MODID)
    static final class Refit {
        @SubscribeEvent
        static void changed(BlockEvent.NeighborNotifyEvent event) {
            if (!(event.getLevel() instanceof ServerLevel level)) {
                return;
            }
            BlockPos below = event.getPos().below();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos at = below.relative(side);
                if (!level.isLoaded(at)) {
                    continue;
                }
                BlockState there = level.getBlockState(at);
                if (there.getBlock() instanceof SteelLadderBlock) {
                    BlockState fitted = topped(there, level, at);
                    if (fitted != there) {
                        level.setBlock(at, fitted, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        private Refit() {}
    }
}
