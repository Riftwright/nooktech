package dev.nooktech.machine;

import org.jspecify.annotations.Nullable;

import dev.nookworks.block.MachineBlock;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineIO;
import dev.nooktech.registry.TecBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;

/**
 * A machine of the add-on: faces the player who set it down, opens its screen on a click, carries Nookworks' status lamp
 * ({@link MachineBlockEntity#RUNNING}; a battery has none, {@link #hasLamp}), and reads to a comparator by its slots. It does what Nookworks' MachineBlock does
 * for its machines (the add-on's cannot extend it: its use and screen are Nookworks' own): set down or taken away it has
 * the energy networks round it looked at again and the comparators reading it told, it sounds now and then while it
 * works ({@link #workSound}), and Nookworks' Wrench turns it.
 */
public abstract class TecMachineBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /**
     * Whether a Loading Arm stands on it, on a machine whose lid is under the block's top ({@link #carriesArm}): its
     * frame is carried up to the top then (each machine its own, round what stands on its lid), so the arm stands on it
     * (the user, 2026-11-23: an arm on a low machine stood in the air, and legs down to the lid sank into the Enchanter's
     * book - 「ちゃんと一個ずつ丁寧にみて」).
     */
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");

    protected TecMachineBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(this.facing(), Direction.NORTH);
        state = state.hasProperty(MachineBlockEntity.RUNNING) ? state.setValue(MachineBlockEntity.RUNNING, false) : state;
        this.registerDefaultState(state.hasProperty(ARMED) ? state.setValue(ARMED, false) : state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(this.facing());
        if (this.hasLamp()) {
            builder.add(MachineBlockEntity.RUNNING);
        }
        if (this.carriesArm()) {
            builder.add(ARMED);
        }
    }

    /**
     * Whether it is a machine on a lower cabinet, its frame carried up to the block's top under a Loading Arm standing
     * on it ({@link #ARMED}). Asked while the block is being built, so it answers a constant.
     */
    protected boolean carriesArm() {
        return false;
    }

    /** Whether a Loading Arm stands on the block at {@code pos}. */
    private static boolean armOn(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.above()).is(TecBlocks.LOADING_ARM.get());
    }

    /** Its frame carried up as an arm is set on it, and taken down as one is taken off. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState shaped = super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
        return direction == Direction.UP && shaped.hasProperty(ARMED) ? shaped.setValue(ARMED, neighbour.is(TecBlocks.LOADING_ARM.get())) : shaped;
    }

    /**
     * Whether it carries Nookworks' status lamp ({@link MachineBlockEntity#RUNNING}): every machine that works does; a
     * battery, which never lights one, does not, as a property no model reads doubled its block states for nothing. Asked
     * while the block is being built, before a subclass's fields are set, so it answers a constant.
     */
    protected boolean hasLamp() {
        return true;
    }

    /**
     * The property its front is kept in: {@link #FACING}, the four ways round, for a cabinet that stands on the floor; a
     * machine that works on the block in front of it (the Block Breaker, the Block Placer) or passes power through (the
     * Power Meter) points all six ways, as vanilla's dispenser and Nookworks' Motor. Asked while the block is being built,
     * so it answers a constant.
     */
    public EnumProperty<Direction> facing() {
        return FACING;
    }

    /** Which way the front of a machine standing as {@code state} faces. */
    public static Direction front(BlockState state) {
        return state.getBlock() instanceof TecMachineBlock machine ? state.getValue(machine.facing())
                : state.getOptionalValue(FACING).orElse(Direction.NORTH);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return state.hasProperty(ARMED) ? state.setValue(ARMED, armOn(context.getLevel(), context.getClickedPos())) : state;
    }

    /** What the machine sounds of now and then while it works, as its block state shows; null while it stands. */
    public @Nullable SoundEvent workSound(BlockState state) {
        return null;
    }

    /** Whether its sound keeps one pitch, as a motor's (Nookworks' MachineBlock#steadyPitch). */
    protected boolean steadyPitch() {
        return false;
    }

    /**
     * Whether its work sound comes now and then at a random moment ({@link #animateTick}): yes, unless the machine plays
     * it in time with a moving part its players see (the Auto Crafter's ram, the Pumpkin Carver's knife): its client ticker
     * plays it when the part gets there, timed from the block event that set it going (TecMachineBlockEntity#playCue).
     */
    protected boolean soundsAtRandom(BlockState state, Level level, BlockPos pos) {
        return true;
    }

    /** Its work sound now and then, at the rate Nookworks' machines sound ({@link MachineBlock#WORK_SOUND_CHANCE}). */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (this.soundsAtRandom(state, level, pos)) {
            MachineBlock.soundNowAndThen(level, pos, random, this.workSound(state), this.steadyPitch());
        }
    }

    /**
     * Set down, the energy networks round it are looked at again at once: a generator set against it (with no cable
     * between, whose own change would do it) kept the reach it had found without it for up to two seconds.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock())) {
            MachineIO.networkChanged(level, pos);
        }
        // set down by a command or a mod (no placing asked) under an arm, it carries its frame up as it is set
        if (state.hasProperty(ARMED) && state.getValue(ARMED) != armOn(level, pos)) {
            level.setBlock(pos, state.setValue(ARMED, !state.getValue(ARMED)), Block.UPDATE_CLIENTS);
        }
    }

    /** Taken away, the same; and a comparator reading it through a block is told, as vanilla's furnace tells it. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Containers.updateNeighboursAfterDestroy(state, level, pos);
        MachineIO.networkChanged(level, pos);
    }

    /**
     * A plain click opens the machine's screen whatever is held (the click rules agreed with Nookworks, 2026-11-05: 「基本的に
     * は何か入れる時はGUI開いて入れる、もしくはホッパーなどの物流経由で入れる」): nothing goes in by a click - its work's
     * slots and its fittings alike are filled in its screen, or by hoppers, pipes and belts. Only a wrench is let by, so
     * Nookworks' Wrench turns the machine as it turns Nookworks' own (a sneak-click turns it back); a machine's own use of
     * a held thing (a bucket into its tank) is its subclass's, before this.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        return stack.is(Tags.Items.TOOLS_WRENCH) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(this.machineAt(state, pos)) instanceof TecMachineBlockEntity machine) {
            machine.openScreen(player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Where the machine's block entity is for a click at {@code pos}: there, unless a part of it has none (a tall one's upper half). */
    protected BlockPos machineAt(BlockState state, BlockPos pos) {
        return pos;
    }

    /** No way through for a mob: a cabinet, or a built structure's piece of its machine, which is no full block. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(this.facing(), rotation.rotate(state.getValue(this.facing())));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(this.facing())));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(this.machineAt(state, pos)) instanceof TecMachineBlockEntity machine ? machine.comparatorSignal() : 0;
    }
}
