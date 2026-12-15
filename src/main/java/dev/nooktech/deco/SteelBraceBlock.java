package dev.nooktech.deco;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Steel Brace (鋼鉄の筋交い): an angle of rolled steel run corner to corner across its block, for the bays between
 * H-beams (the user, 2026-12-13: 「筋交いはいいね、ぜひ作って欲しい」). Braces set corner to corner run on as one bar, so
 * a bay of any size is crossed by a line of them ({@link SteelBraceItem} carries a line on, block by block).
 * <p>It lies in a plane facing {@link #NORMAL}: an upright one, or the flat one of a floor or a roof. In it, along the
 * plane's two axes ({@link #a} and {@link #b}), it goes the one way, the other, or both ({@link Slope}) - the two bars of
 * an X either side of the plane's middle, as braces of angle pass back to back, never through one another.
 * <p>At each corner where there is something to hold it, it is bolted to a gusset plate (its model's); where there is
 * nothing it runs on to the corner, to meet the next brace. What each of its four sides has to offer is {@link Fix}: an
 * H-beam's open side takes the plate on between its flanges to its web.
 */
public class SteelBraceBlock extends Block implements SimpleWaterloggedBlock {
    /** The axis its plane faces along: x or z standing, y lying flat. */
    public static final EnumProperty<Direction.Axis> NORMAL = EnumProperty.create("normal", Direction.Axis.class);
    public static final EnumProperty<Slope> SLOPE = EnumProperty.create("slope", Slope.class);
    /** What holds it at its side toward its first axis' negative or positive way, and its second's. */
    public static final EnumProperty<Fix> A_LO = EnumProperty.create("a_lo", Fix.class);
    public static final EnumProperty<Fix> A_HI = EnumProperty.create("a_hi", Fix.class);
    public static final EnumProperty<Fix> B_LO = EnumProperty.create("b_lo", Fix.class);
    public static final EnumProperty<Fix> B_HI = EnumProperty.create("b_hi", Fix.class);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final Map<Direction.Axis, Map<Slope, VoxelShape>> SHAPES = new EnumMap<>(Direction.Axis.class);

    static {
        for (Direction.Axis normal : Direction.Axis.values()) {
            Map<Slope, VoxelShape> shapes = new EnumMap<>(Slope.class);
            shapes.put(Slope.RISING, bar(normal, true));
            shapes.put(Slope.FALLING, bar(normal, false));
            shapes.put(Slope.CROSS, Shapes.or(bar(normal, true), bar(normal, false)));
            SHAPES.put(normal, shapes);
        }
    }

    public SteelBraceBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(NORMAL, Direction.Axis.Z).setValue(SLOPE, Slope.RISING)
                .setValue(A_LO, Fix.NONE).setValue(A_HI, Fix.NONE).setValue(B_LO, Fix.NONE).setValue(B_HI, Fix.NONE)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORMAL, SLOPE, A_LO, A_HI, B_LO, B_HI, WATERLOGGED);
    }

    /** The first of the two axes of a plane facing along {@code normal}: the level one of an upright plane. */
    public static Direction.Axis a(Direction.Axis normal) {
        return normal == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    /** The second: up in an upright plane, z in the flat one. */
    public static Direction.Axis b(Direction.Axis normal) {
        return normal == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
    }

    /** The side's property toward {@code direction} in a plane facing along {@code normal}; null out of the plane. */
    static EnumProperty<Fix> side(Direction.Axis normal, Direction direction) {
        boolean hi = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        return direction.getAxis() == a(normal) ? hi ? A_HI : A_LO : direction.getAxis() == b(normal) ? hi ? B_HI : B_LO : null;
    }

    /** {@code state} with its four sides as its neighbours have them. */
    public static BlockState fitted(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            state = fitted(state, level, pos.relative(direction), direction, level.getBlockState(pos.relative(direction)));
        }
        return state;
    }

    private static BlockState fitted(BlockState state, BlockGetter level, BlockPos neighbourPos, Direction direction, BlockState neighbour) {
        EnumProperty<Fix> side = side(state.getValue(NORMAL), direction);
        return side == null ? state : state.setValue(side, fix(level, neighbourPos, direction, neighbour));
    }

    /** What {@code neighbour}, toward {@code direction}, has to hold a brace by. */
    private static Fix fix(BlockGetter level, BlockPos neighbourPos, Direction direction, BlockState neighbour) {
        if (neighbour.getBlock() instanceof HBeamBlock) {
            return HBeamBlock.webAxis(neighbour) == direction.getAxis() ? Fix.WEB : Fix.FLUSH;
        }
        return neighbour.isFaceSturdy(level, neighbourPos, direction.getOpposite()) ? Fix.FLUSH : Fix.NONE;
    }

    /** Its sides as its neighbours make them; standing water in it keeps flowing out of it, as from any wet block. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return fitted(state, level, neighbourPos, direction, neighbour);
    }

    /**
     * The brace its item has settled on ({@link SteelBraceItem}), or the one this click alone asks for
     * ({@link #wanted}), fitted to what is round it.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = context instanceof SteelBraceItem.Settled settled ? settled.state() : this.wanted(context);
        boolean wet = context.getLevel().getFluidState(context.getClickedPos()).isSourceOfType(Fluids.WATER);
        return fitted(state.setValue(WATERLOGGED, wet), context.getLevel(), context.getClickedPos());
    }

    /**
     * The brace a click asks for: one starting from the corner clicked. Set against a column's side it goes out from the
     * column, from its foot where the lower half is clicked, from its head where the upper; on a floor or under a ceiling
     * it faces the player, from the side clicked - along a lying H-beam, if that is what is clicked. Sneaking, it lies flat.
     */
    BlockState wanted(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction.Axis normal;
        if (context.isSecondaryUseActive()) {
            normal = Direction.Axis.Y;
        } else if (face.getAxis().isHorizontal()) {
            normal = face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        } else {
            normal = context.getHorizontalDirection().getAxis();
            BlockState under = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (under.getBlock() instanceof HBeamBlock && under.getValue(HBeamBlock.AXIS).isHorizontal()) {
                normal = under.getValue(HBeamBlock.AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            }
        }
        return this.defaultBlockState().setValue(NORMAL, normal)
                .setValue(SLOPE, fromLow(context, face, a(normal)) == fromLow(context, face, b(normal)) ? Slope.RISING : Slope.FALLING);
    }

    /** Whether the corner a click starts from is the low one along {@code axis}: the side clicked against, or the half clicked. */
    private static boolean fromLow(BlockPlaceContext context, Direction face, Direction.Axis axis) {
        if (face.getAxis() == axis) {
            return face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        }
        Vec3 at = context.getClickLocation();
        return at.get(axis) - context.getClickedPos().get(axis) < 0.5;
    }

    /** More braces may be set into its block - the other bar of an X - or, through it, at its line's end (SteelBraceItem). */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(this.asItem()) || super.canBeReplaced(state, context);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** A bar across the way: no way through for a mob. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /**
     * The bar's shape, in steps of two pixels, a little fuller than the steel: what is behind it is reached past it, above
     * and below, and a body stops on the bar itself, not on the open corners beside it.
     */
    private static VoxelShape bar(Direction.Axis normal, boolean rising) {
        VoxelShape shape = Shapes.empty();
        for (int step = 0; step < 16; step += 2) {
            double lo = Math.max(0, step - 2);
            double hi = Math.min(16, step + 4);
            double from = rising ? lo : 16 - hi;
            double to = rising ? hi : 16 - lo;
            shape = Shapes.or(shape, switch (normal) {
                case X -> Block.box(5, step, from, 11, step + 2, to);
                case Y -> Block.box(from, 5, step, to, 11, step + 2);
                case Z -> Block.box(from, step, 5, to, step + 2, 11);
            });
        }
        return shape.optimize();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(NORMAL)).get(state.getValue(SLOPE));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror::mirror);
    }

    /** {@code state} with every direction in it taken to where {@code turn} takes it. */
    private static BlockState turned(BlockState state, UnaryOperator<Direction> turn) {
        Direction.Axis normal = state.getValue(NORMAL);
        Direction.Axis to = turn.apply(Direction.fromAxisAndDirection(normal, Direction.AxisDirection.POSITIVE)).getAxis();
        Direction a = turn.apply(Direction.fromAxisAndDirection(a(normal), Direction.AxisDirection.POSITIVE));
        Direction b = turn.apply(Direction.fromAxisAndDirection(b(normal), Direction.AxisDirection.POSITIVE));
        BlockState turned = state.setValue(NORMAL, to);
        if (a.getAxisDirection() != b.getAxisDirection()) {
            turned = turned.setValue(SLOPE, state.getValue(SLOPE).mate());
        }
        for (Direction direction : Direction.values()) {
            EnumProperty<Fix> side = side(normal, direction);
            if (side != null) {
                turned = turned.setValue(side(to, turn.apply(direction)), state.getValue(side));
            }
        }
        return turned;
    }

    /** Which way it goes corner to corner: up along both its axes together, up along one as the other goes down, or both. */
    public enum Slope implements StringRepresentable {
        RISING("rising"),
        FALLING("falling"),
        CROSS("cross");

        private final String name;

        Slope(String name) {
            this.name = name;
        }

        /** Whether the bar {@code line} is in it. */
        public boolean has(Slope line) {
            return this == line || this == CROSS;
        }

        /** The other bar of an X; an X's, itself. */
        public Slope mate() {
            return this == RISING ? FALLING : this == FALLING ? RISING : CROSS;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /** What a side has to bolt a gusset plate to: nothing, a face flush with the block's, or an H-beam's web between its flanges. */
    public enum Fix implements StringRepresentable {
        NONE("none"),
        FLUSH("flush"),
        WEB("web");

        private final String name;

        Fix(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }
}
