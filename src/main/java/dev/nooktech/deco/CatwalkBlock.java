package dev.nooktech.deco;

import dev.nooktech.ropeway.RopewayPierBlock;
import dev.nooktech.registry.TecSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * A Catwalk (キャットウォーク): a steel grating deck on a frame, with a handrail along each open side (the user,
 * 2026-10-28). Its rails go up of themselves: none toward another catwalk, a wall (a block whose side is solid), or a way on
 * or off - a ladder, stairs, a door, a trapdoor, scaffolding - so a walkway laid out joins up and is open where it is
 * entered, and railed where it would be fallen from. Its rails are as tall to the body as a fence (a player does not step
 * or jump over them); the grating lets light through.
 * <p>
 * Its model draws a post at the middle of each rail, and one at each corner {@link #POST_NE} and the like say: where two
 * of its rails meet, where a rail of its own ends at a way off (a ladder, a door), and where a rail of a catwalk beside it
 * ends at its open corner - the inside of an L or a T, either side of an opening in a railing. A rail running on into
 * the next catwalk's takes no post at the seam, so a run shows one post a block and never two side by side.
 * <p>
 * Nookworks' Wrench puts a rail up or takes it down by hand (the user, 2026-11-03): the side whose face is clicked, or
 * on its deck or a rail's inner face the side nearest the point clicked. A side so set is {@link #FORCED_NORTH forced}:
 * kept as set whatever is built beside it, until the Wrench clicks it again and leaves it to the rule once more - so
 * each click turns that rail over, and a second gives the side back to itself. A world saved before has no forced side.
 * The corner posts are worked out from the rails as they stand, so they stand right by forced rails too. The Steel
 * Stairs ({@link SteelStairsBlock}) and the Steel Ladder ({@link SteelLadderBlock}) are stairs and a ladder to it.
 */
public class CatwalkBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    /** A post at its corner (see the class notes). */
    public static final BooleanProperty POST_NE = BooleanProperty.create("post_ne");
    public static final BooleanProperty POST_SE = BooleanProperty.create("post_se");
    public static final BooleanProperty POST_SW = BooleanProperty.create("post_sw");
    public static final BooleanProperty POST_NW = BooleanProperty.create("post_nw");
    /** A side whose rail the Wrench set by hand (see the class notes): its rail kept as it is, not worked out. */
    public static final BooleanProperty FORCED_NORTH = BooleanProperty.create("forced_north");
    public static final BooleanProperty FORCED_EAST = BooleanProperty.create("forced_east");
    public static final BooleanProperty FORCED_SOUTH = BooleanProperty.create("forced_south");
    public static final BooleanProperty FORCED_WEST = BooleanProperty.create("forced_west");
    /**
     * Set in water it stays wet, as a fence or Nookworks' Supports do (the r25 check of 2026-11-28: set in water, it put
     * the water out of its block). A catwalk of a world saved before has no such property saved and loads dry, as it stood.
     */
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** The deck's top, in pixels: a grating two thick on its frame. */
    public static final int DECK = 2;
    private static final VoxelShape FLOOR = Block.box(0, 0, 0, 16, DECK, 16);
    /** Its outline and its body by its rails alone ({@link #rails}): the same whatever its posts and forced sides. */
    private static final VoxelShape[] OUTLINES = new VoxelShape[16];
    private static final VoxelShape[] BODIES = new VoxelShape[16];

    static {
        for (int rails = 0; rails < 16; rails++) {
            OUTLINES[rails] = shape(rails, 15);
            BODIES[rails] = shape(rails, 24);
        }
    }

    public CatwalkBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false)
                .setValue(WEST, false).setValue(POST_NE, false).setValue(POST_SE, false).setValue(POST_SW, false)
                .setValue(POST_NW, false).setValue(FORCED_NORTH, false).setValue(FORCED_EAST, false).setValue(FORCED_SOUTH, false)
                .setValue(FORCED_WEST, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, POST_NE, POST_SE, POST_SW, POST_NW, FORCED_NORTH, FORCED_EAST, FORCED_SOUTH, FORCED_WEST,
                WATERLOGGED);
    }

    /** Whether the rail on its {@code direction} side was set by hand (see the class notes). */
    public static BooleanProperty forced(Direction direction) {
        return switch (direction) {
            case NORTH -> FORCED_NORTH;
            case EAST -> FORCED_EAST;
            case SOUTH -> FORCED_SOUTH;
            default -> FORCED_WEST;
        };
    }

    public static BooleanProperty side(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            default -> WEST;
        };
    }

    /** The post at the corner between {@code northSouth} and {@code eastWest}. */
    public static BooleanProperty post(Direction northSouth, Direction eastWest) {
        return northSouth == Direction.NORTH ? (eastWest == Direction.EAST ? POST_NE : POST_NW) : (eastWest == Direction.EAST ? POST_SE : POST_SW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean wet = context.getLevel().getFluidState(context.getClickedPos()).isSourceOfType(Fluids.WATER);
        return fitted(this.defaultBlockState().setValue(WATERLOGGED, wet), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        // standing water in it keeps flowing out of it, as from any wet block
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        // a neighbour's rails changing moves this one's corner posts, so all of it is worked out again
        return direction.getAxis().isHorizontal() ? fitted(state, level, pos) : state;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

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

    /** {@code state} with its rails and its corner posts as its neighbours have them; a forced rail kept as it is. */
    static BlockState fitted(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (!state.getValue(forced(direction))) {
                state = state.setValue(side(direction), railed(level, pos, direction));
            }
        }
        for (Direction northSouth : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
            for (Direction eastWest : new Direction[] {Direction.EAST, Direction.WEST}) {
                state = state.setValue(post(northSouth, eastWest), posted(state, level, pos, northSouth, eastWest));
            }
        }
        return state;
    }

    /**
     * Whether a post stands at the corner between {@code a} and {@code b}: both sides railed; one railed and the other
     * open onto anything but a catwalk (its rail ends there; a catwalk there stands the post if the rail does not run on
     * into its own); or both open, and the catwalk beside it on one of them railed along the other (that rail ends here).
     */
    static boolean posted(BlockState state, BlockGetter level, BlockPos pos, Direction a, Direction b) {
        boolean alongA = state.getValue(side(a));
        boolean alongB = state.getValue(side(b));
        BlockState towardA = level.getBlockState(pos.relative(a));
        BlockState towardB = level.getBlockState(pos.relative(b));
        if (alongA || alongB) {
            return alongA && alongB || !((alongA ? towardB : towardA).getBlock() instanceof CatwalkBlock);
        }
        return towardA.getBlock() instanceof CatwalkBlock && towardA.getValue(side(b))
                || towardB.getBlock() instanceof CatwalkBlock && towardB.getValue(side(a));
    }

    /** Whether the catwalk at {@code pos} takes a rail along its {@code direction} side. */
    static boolean railed(BlockGetter level, BlockPos pos, Direction direction) {
        BlockPos next = pos.relative(direction);
        BlockState there = level.getBlockState(next);
        Block block = there.getBlock();
        // a Ropeway Station Pier is climbed from inside, at its open front: the way off is there only (D03-8)
        if (block instanceof RopewayPierBlock) {
            return there.getValue(RopewayPierBlock.FACING) != direction.getOpposite();
        }
        // anything climbed - a ladder, a rope let down, vines - is a way off as a ladder is (the user, 2026-11-06, D03-8:
        // the rail stood closed before Nookworks' rope)
        if (block instanceof CatwalkBlock || block instanceof LadderBlock || block instanceof StairBlock || block instanceof ScaffoldingBlock
                || there.is(BlockTags.CLIMBABLE) || there.is(BlockTags.DOORS) || there.is(BlockTags.TRAPDOORS)) {
            return false;
        }
        // a stair, a ladder or anything climbed down from it onto a walk below, a step off it
        BlockState below = level.getBlockState(next.below());
        if (below.getBlock() instanceof StairBlock || below.getBlock() instanceof LadderBlock || below.is(BlockTags.CLIMBABLE)
                && !(below.getBlock() instanceof RopewayPierBlock)) {
            return false;
        }
        return !there.isFaceSturdy(level, next, direction.getOpposite());
    }

    /**
     * Nookworks' Wrench puts up or takes down the rail on the side clicked ({@link #sideClicked}), set so by hand, or on
     * a side already set by hand leaves it to the rule again ({@link #toggled}); worn a point, said over the hotbar as
     * the Wrench says a pipe's side, with the click the add-on's other Wrench settings make.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        // Nookworks' Wrench in its Recover mode neither turns nor sets up (its WrenchItem#onItemUseFirst): what it does not
        // take up is left to its own use, as with any other item in hand (the user, 2026-11-28, of a Catwalk the Wrench
        // would not take up, its rail set instead)
        if (!stack.is(Tags.Items.TOOLS_WRENCH)
                || stack.getItem() instanceof dev.nookworks.item.WrenchItem && dev.nookworks.item.WrenchItem.mode(stack) == dev.nookworks.item.WrenchMode.RECOVER) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), stack)) {
            return InteractionResult.FAIL;
        }
        Direction side = sideClicked(hit, pos);
        BlockState next = toggled(state, level, pos, side);
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, next);
            player.sendOverlayMessage(said(next, side));
            level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * The side a click at {@code hit} means: the side whose outer face was clicked (a rail's or the frame's, standing at
     * most two pixels in from the block's edge); else - on the deck, under it, on a rail's inner face or a post - the side
     * nearest the point clicked.
     */
    public static Direction sideClicked(BlockHitResult hit, BlockPos pos) {
        Vec3 at = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction face = hit.getDirection();
        if (face.getAxis().isHorizontal()) {
            double along = face.getAxis().choose(at.x, at.y, at.z);
            boolean outer = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along > 1 - 2 / 16.0 : along < 2 / 16.0;
            if (outer) {
                return face;
            }
        }
        Direction nearest = Direction.NORTH;
        double best = at.z;
        if (1 - at.z < best) {
            nearest = Direction.SOUTH;
            best = 1 - at.z;
        }
        if (at.x < best) {
            nearest = Direction.WEST;
            best = at.x;
        }
        if (1 - at.x < best) {
            nearest = Direction.EAST;
        }
        return nearest;
    }

    /**
     * {@code state} after the Wrench on its {@code side}: an automatic side set by hand to the other of what it shows; a
     * side set by hand left to the rule again. Its posts worked out anew either way.
     */
    public static BlockState toggled(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        BooleanProperty forced = forced(side);
        BlockState next = state.getValue(forced) ? state.setValue(forced, false)
                : state.setValue(forced, true).setValue(side(side), !state.getValue(side(side)));
        return fitted(next, level, pos);
    }

    /** What the Wrench having set its {@code side} so says: the rail put up or taken down by hand, or left to itself. */
    public static Component said(BlockState next, Direction side) {
        String key = !next.getValue(forced(side)) ? "rail_auto" : next.getValue(side(side)) ? "rail_up" : "rail_down";
        return Component.translatable("message.nooktech.catwalk." + key, Component.translatable("direction.nookworks." + side.getSerializedName()));
    }

    /** Its four rails as bits: north 1, east 2, south 4, west 8. */
    private static int rails(BlockState state) {
        return (state.getValue(NORTH) ? 1 : 0) | (state.getValue(EAST) ? 2 : 0) | (state.getValue(SOUTH) ? 4 : 0) | (state.getValue(WEST) ? 8 : 0);
    }

    private VoxelShape outline(BlockState state) {
        return OUTLINES[rails(state)];
    }

    private VoxelShape body(BlockState state) {
        return BODIES[rails(state)];
    }

    /** Its deck, and a rail {@code height} pixels high along each railed side ({@link #rails}' bits). */
    private static VoxelShape shape(int rails, double height) {
        VoxelShape shape = FLOOR;
        if ((rails & 1) != 0) {
            shape = Shapes.or(shape, Block.box(0, 0, 0, 16, height, 1));
        }
        if ((rails & 4) != 0) {
            shape = Shapes.or(shape, Block.box(0, 0, 15, 16, height, 16));
        }
        if ((rails & 8) != 0) {
            shape = Shapes.or(shape, Block.box(0, 0, 0, 1, height, 16));
        }
        if ((rails & 2) != 0) {
            shape = Shapes.or(shape, Block.box(15, 0, 0, 16, height, 16));
        }
        return shape.optimize();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.outline(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.body(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(side(rotation.rotate(direction)), state.getValue(side(direction)))
                    .setValue(forced(rotation.rotate(direction)), state.getValue(forced(direction)));
            // each corner taken with the side clockwise of it: north-east with north, south-east with east...
            Direction next = direction.getClockWise();
            turned = turned.setValue(corner(rotation.rotate(direction), rotation.rotate(next)), state.getValue(corner(direction, next)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(side(mirror.mirror(direction)), state.getValue(side(direction)))
                    .setValue(forced(mirror.mirror(direction)), state.getValue(forced(direction)));
            Direction next = direction.getClockWise();
            turned = turned.setValue(corner(mirror.mirror(direction), mirror.mirror(next)), state.getValue(corner(direction, next)));
        }
        return turned;
    }

    /** The corner post between two neighbouring sides, in either order. */
    private static BooleanProperty corner(Direction one, Direction other) {
        return one.getAxis() == Direction.Axis.Z ? post(one, other) : post(other, one);
    }
}
