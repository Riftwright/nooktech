package dev.nooktech.deco;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import dev.nooktech.registry.TecSounds;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * An H-beam (H形鋼): rolled steel, two flanges joined by a web, set along any axis as a log is - a column standing, a girder
 * lying (the user, 2026-10-28: 「武骨な鉄骨」). Lying, its flanges are top and bottom, as a girder carries; {@link #TURNED}
 * turns it a quarter round its length (its flanges to the sides), and a column's flanges face the way its setter looked.
 * Proportioned as a medium-width beam is (中幅系列, H x B about 4 : 3): sixteen pixels over its flanges, its flanges twelve
 * wide, so beams side by side across their flanges stand apart by a hand. Its outline and what stops a player are the box
 * round the H, not the H: the user, 2026-11-05, could not set beams side by side (「当たり判定細すぎて並べて置けない」) -
 * aimed at a beam's open side, the look went past the web into the gap between its flanges.
 * <p>Where beams meet it shows how steel is joined (the user, 2026-11-05: 「H型鋼って交差したいときどうしてんの？」, then
 * 「試作してみて」): a beam whose end butts on another's flange carries an end plate there, bolted to that flange
 * ({@link #END_LO}/{@link #END_HI}); a beam butted end on at its open side - against its web - takes the other's web on
 * into its own block between its flanges, to a fin plate welded to its web and bolted through ({@link #SIDE_LO}/
 * {@link #SIDE_HI}), the other's flanges cut back short of its own, as a small beam is framed into a girder. A column
 * under a girder takes the end plate as its cap plate, one on a girder as its base plate. Beams crossing flange to flange
 * (one laid over another) show the nuts bolting them together inside each ({@link #CROSS_LO}/{@link #CROSS_HI}). Beams
 * run on in a line are spliced where Nookworks' Wrench says - every block's joint spliced would be a beam a block long -
 * plates either side of the web and inside the flanges, bolted through ({@link #SPLICE_LO}/{@link #SPLICE_HI}); the user,
 * 2026-11-05: 「半端に辞めたら忘れちゃいそうだから、作っちゃっていいよ」.
 */
public class HBeamBlock extends Block implements SimpleWaterloggedBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final BooleanProperty TURNED = BooleanProperty.create("turned");
    /**
     * Set in water it stays wet, as a fence or Nookworks' Supports do (the r25 check of 2026-11-28: set in water, it put
     * the water out of its block). A beam of a world saved before has no such property saved and loads dry, as it stood.
     */
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** The flanges' and the web's thickness, in pixels. */
    public static final int FLANGE = 2;
    public static final int WEB = 2;
    /** The flanges' width (the beam's B), in pixels, centred on the block. */
    public static final int WIDTH = 12;
    /** An end plate at its end toward the axis' negative (lo) or positive (hi) way: it butts there on a beam's flange. */
    public static final BooleanProperty END_LO = BooleanProperty.create("end_lo");
    public static final BooleanProperty END_HI = BooleanProperty.create("end_hi");
    /** A beam framed into its open side toward the web-thickness axis' negative or positive way, and how that beam lies. */
    public static final EnumProperty<Joint> SIDE_LO = EnumProperty.create("side_lo", Joint.class);
    public static final EnumProperty<Joint> SIDE_HI = EnumProperty.create("side_hi", Joint.class);
    /** A beam crossing it flange to flange at its flange toward the flange axis' negative or positive way. */
    public static final BooleanProperty CROSS_LO = BooleanProperty.create("cross_lo");
    public static final BooleanProperty CROSS_HI = BooleanProperty.create("cross_hi");
    /** A splice, set by the Wrench, where it runs on into a beam in line at its lo or hi end. */
    public static final BooleanProperty SPLICE_LO = BooleanProperty.create("splice_lo");
    public static final BooleanProperty SPLICE_HI = BooleanProperty.create("splice_hi");
    private static final Map<Direction.Axis, VoxelShape[]> SHAPES = new EnumMap<>(Direction.Axis.class);

    static {
        for (Direction.Axis axis : Direction.Axis.values()) {
            SHAPES.put(axis, new VoxelShape[] {shape(axis, false), shape(axis, true)});
        }
    }

    public HBeamBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.Y).setValue(TURNED, false)
                .setValue(END_LO, false).setValue(END_HI, false).setValue(SIDE_LO, Joint.NONE).setValue(SIDE_HI, Joint.NONE)
                .setValue(CROSS_LO, false).setValue(CROSS_HI, false).setValue(SPLICE_LO, false).setValue(SPLICE_HI, false)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, TURNED, END_LO, END_HI, SIDE_LO, SIDE_HI, CROSS_LO, CROSS_HI, SPLICE_LO, SPLICE_HI, WATERLOGGED);
    }

    /** The axis its flanges face along (the H's height across the beam): up for a lying beam, z for a column, unless turned. */
    public static Direction.Axis flangeAxis(BlockState state) {
        boolean turned = state.getValue(TURNED);
        return switch (state.getValue(AXIS)) {
            case Y -> turned ? Direction.Axis.X : Direction.Axis.Z;
            case X -> turned ? Direction.Axis.Z : Direction.Axis.Y;
            case Z -> turned ? Direction.Axis.X : Direction.Axis.Y;
        };
    }

    /** The axis across its web, the third after its length and {@link #flangeAxis}: its open sides face along it. */
    public static Direction.Axis webAxis(BlockState state) {
        Direction.Axis axis = state.getValue(AXIS);
        Direction.Axis flange = flangeAxis(state);
        for (Direction.Axis other : Direction.Axis.values()) {
            if (other != axis && other != flange) {
                return other;
            }
        }
        throw new IllegalStateException();
    }

    /** {@code state} with its joints as its six neighbours have them. */
    public static BlockState fitted(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            state = fitted(state, direction, level.getBlockState(pos.relative(direction)));
        }
        return state;
    }

    /**
     * {@code state} with its joint toward {@code direction} as {@code neighbour} makes it: at an end, an end plate where
     * the neighbour is a beam whose flange faces this end; at an open side, a fin plate where the neighbour is a beam
     * lying end on to it - {@link Joint#ALONG} when that beam's flanges face along this one's length, else
     * {@link Joint#ACROSS}; at a flange, bolts where a beam crosses it flange to flange. A splice stays only while a
     * beam runs on in line there.
     */
    static BlockState fitted(BlockState state, Direction direction, BlockState neighbour) {
        boolean beam = neighbour.getBlock() instanceof HBeamBlock;
        boolean hi = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        Direction.Axis axis = state.getValue(AXIS);
        if (direction.getAxis() == axis) {
            BooleanProperty splice = hi ? SPLICE_HI : SPLICE_LO;
            return state.setValue(hi ? END_HI : END_LO, beam && flangeAxis(neighbour) == axis)
                    .setValue(splice, state.getValue(splice) && inLine(state, neighbour));
        }
        if (direction.getAxis() == flangeAxis(state)) {
            return state.setValue(hi ? CROSS_HI : CROSS_LO,
                    beam && flangeAxis(neighbour) == direction.getAxis() && neighbour.getValue(AXIS) != axis);
        }
        if (direction.getAxis() == webAxis(state)) {
            Joint joint = !beam || neighbour.getValue(AXIS) != direction.getAxis() ? Joint.NONE
                    : flangeAxis(neighbour) == axis ? Joint.ALONG : Joint.ACROSS;
            return state.setValue(hi ? SIDE_HI : SIDE_LO, joint);
        }
        return state;
    }

    /** Whether {@code other} runs on in line with {@code state}: a beam along the same axis, its flanges the same way. */
    public static boolean inLine(BlockState state, BlockState other) {
        return other.getBlock() instanceof HBeamBlock && other.getValue(AXIS) == state.getValue(AXIS)
                && flangeAxis(other) == flangeAxis(state);
    }

    /**
     * Nookworks' Wrench splices it to the beam in line at the end nearer the click, or takes that splice off - both beams'
     * halves of it together; with no beam in line there, nothing.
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
        Direction.Axis axis = state.getValue(AXIS);
        double along = axis.choose(hit.getLocation().x - pos.getX(), hit.getLocation().y - pos.getY(), hit.getLocation().z - pos.getZ());
        Direction end = Direction.fromAxisAndDirection(axis, along >= 0.5 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        BlockPos otherPos = pos.relative(end);
        BlockState other = level.getBlockState(otherPos);
        if (!level.isClientSide()) {
            if (!inLine(state, other)) {
                player.sendOverlayMessage(Component.translatable("message.nooktech.h_beam.splice_none"));
                return InteractionResult.SUCCESS;
            }
            BooleanProperty mine = end.getAxisDirection() == Direction.AxisDirection.POSITIVE ? SPLICE_HI : SPLICE_LO;
            BooleanProperty theirs = mine == SPLICE_HI ? SPLICE_LO : SPLICE_HI;
            boolean on = !state.getValue(mine);
            level.setBlockAndUpdate(pos, state.setValue(mine, on));
            level.setBlockAndUpdate(otherPos, other.setValue(theirs, on));
            player.sendOverlayMessage(Component.translatable(on ? "message.nooktech.h_beam.splice_on" : "message.nooktech.h_beam.splice_off"));
            level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    /** Its joints as its neighbours make them; standing water in it keeps flowing out of it, as from any wet block. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return fitted(state, direction, neighbour);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getClickedFace().getAxis();
        boolean turned = axis == Direction.Axis.Y ? context.getHorizontalDirection().getAxis() == Direction.Axis.X
                : context.isSecondaryUseActive();
        boolean wet = context.getLevel().getFluidState(context.getClickedPos()).isSourceOfType(Fluids.WATER);
        return fitted(this.defaultBlockState().setValue(AXIS, axis).setValue(TURNED, turned).setValue(WATERLOGGED, wet), context.getLevel(),
                context.getClickedPos());
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /**
     * Its box stands a block high, or fourteen pixels lying turned: no way through for a mob (the r25 check of 2026-11-28:
     * the game's default took it, short of a full block, for open air, and mobs walked into it).
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /**
     * The box round its H in the plane across {@code axis}: the full sixteen pixels over its flanges, which lie along the
     * first "across" axis (up for a lying beam, z for a column) or the second when {@code turned}, and its flanges' width
     * the other way.
     */
    private static VoxelShape shape(Direction.Axis axis, boolean turned) {
        double lo = (16 - WIDTH) / 2.0;
        double hi = lo + WIDTH;
        return switch (axis) {
            case Y -> turned ? Block.box(0, 0, lo, 16, 16, hi) : Block.box(lo, 0, 0, hi, 16, 16);
            case X -> turned ? Block.box(0, lo, 0, 16, hi, 16) : Block.box(0, 0, lo, 16, 16, hi);
            case Z -> turned ? Block.box(0, lo, 0, 16, hi, 16) : Block.box(lo, 0, 0, hi, 16, 16);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AXIS))[state.getValue(TURNED) ? 1 : 0];
    }

    /**
     * Turned a quarter, a lying beam swaps its axis between x and z, as a log does; its flanges keep their place round it.
     * Its joints are cleared: its neighbours' updates set them again where it is put down.
     */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction.Axis axis = state.getValue(AXIS);
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        if (!quarter) {
            return state;
        }
        state = state.setValue(END_LO, false).setValue(END_HI, false).setValue(SIDE_LO, Joint.NONE).setValue(SIDE_HI, Joint.NONE)
                .setValue(CROSS_LO, false).setValue(CROSS_HI, false).setValue(SPLICE_LO, false).setValue(SPLICE_HI, false);
        return switch (axis) {
            case X -> state.setValue(AXIS, Direction.Axis.Z);
            case Z -> state.setValue(AXIS, Direction.Axis.X);
            case Y -> state.setValue(TURNED, !state.getValue(TURNED));
        };
    }

    /** A beam framed into an open side: none, or one whose flanges face along this beam's length or across it. */
    public enum Joint implements StringRepresentable {
        NONE("none"),
        ALONG("along"),
        ACROSS("across");

        private final String name;

        Joint(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }
}
