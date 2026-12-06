package dev.nooktech.power;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;

/**
 * The Battery: a steel cabinet, its charge on a gauge in front. Each other face takes power in, gives it out, or
 * neither ({@link #FACES}), and the terminal on the face shows which. Set down, its back gives out and its other faces
 * take in.
 * <p>
 * Nookworks' Wrench works it as it works Nookworks' pipes: a click turns the battery, its faces' settings going round
 * with it; a sneak-click on a face goes through that face's three (in, out, off), wearing the Wrench a point and naming
 * the face. The faces are kept as the battery's own - back, left, right, top, bottom - not as north or east, so a
 * battery turned, or set down turned or mirrored in a structure, keeps each setting on the face it was set on, and no
 * way of setting one down can put a terminal on its gauge. A comparator reads its charge: nothing when empty, at least
 * one for any charge, fifteen full.
 */
public class BatteryBlock extends TecMachineBlock {
    /** A battery's faces other than its front (its gauge), as one standing before the gauge names them. */
    public enum Side implements StringRepresentable {
        BACK, LEFT, RIGHT, TOP, BOTTOM;

        /** Which of the battery's faces looks {@code world} when its front looks {@code facing}; null for the front. */
        public static @Nullable Side of(Direction facing, Direction world) {
            if (world == Direction.UP) {
                return TOP;
            }
            if (world == Direction.DOWN) {
                return BOTTOM;
            }
            // seen from in front, looking at the gauge: the viewer's left is the front's clockwise turn
            return world == facing ? null : world == facing.getOpposite() ? BACK : world == facing.getClockWise() ? LEFT : RIGHT;
        }

        /** The way this face looks in the world when the battery's front looks {@code facing}. */
        public Direction toward(Direction facing) {
            return switch (this) {
                case BACK -> facing.getOpposite();
                case LEFT -> facing.getClockWise();
                case RIGHT -> facing.getCounterClockWise();
                case TOP -> Direction.UP;
                case BOTTOM -> Direction.DOWN;
            };
        }

        /** Its name in the words of the screen, Jade and the Wrench's message. */
        public Component displayName() {
            return Component.translatable("gui.nooktech.battery.side." + this.getSerializedName());
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Map<Side, EnumProperty<FaceMode>> FACES = new EnumMap<>(Side.class);
    /** How much of the gauge glows: six segments, one lit for any charge at all. */
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 6);

    static {
        for (Side side : Side.values()) {
            FACES.put(side, EnumProperty.create(side.getSerializedName() + "_face", FaceMode.class));
        }
    }

    public BatteryBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // set down however - by hand, /setblock, a structure - its back gives out and the rest take in
        BlockState state = this.defaultBlockState().setValue(CHARGE, 0);
        for (Side side : Side.values()) {
            state = state.setValue(FACES.get(side), side == Side.BACK ? FaceMode.OUTPUT : FaceMode.INPUT);
        }
        this.registerDefaultState(state);
    }

    /** A battery lights no lamp: its gauge says what it holds (and its block states are kept few). */
    @Override
    protected boolean hasLamp() {
        return false;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CHARGE);
        FACES.values().forEach(builder::add);
    }

    /** What the face looking {@code face} does: off for the gauge (and for a block that is no battery). */
    public static FaceMode mode(BlockState state, Direction face) {
        if (!state.hasProperty(FACING)) {
            return FaceMode.OFF;
        }
        return mode(state, Side.of(state.getValue(FACING), face));
    }

    /** What its face {@code side} does, whichever way it faces: off for the gauge (null) and for a block that is no battery. */
    public static FaceMode mode(BlockState state, @Nullable Side side) {
        return side == null || !state.hasProperty(FACES.get(side)) ? FaceMode.OFF : state.getValue(FACES.get(side));
    }

    /**
     * How many of its gauge's six segments a battery holding {@code stored} of {@code capacity} lights: none empty, one
     * for any charge at all, six full. Set down (CHARGE) and as an item (dev.nooktech.client.BatteryCharge), alike.
     */
    public static int segments(long stored, long capacity) {
        return stored <= 0 || capacity <= 0 ? 0 : (int) Math.min(6, Math.max(1, (stored * 6 + capacity - 1) / capacity));
    }

    /** The state with the face looking {@code face} set to {@code mode} (unchanged for the gauge). */
    public static BlockState withMode(BlockState state, Direction face, FaceMode mode) {
        Side side = Side.of(state.getValue(FACING), face);
        return side == null ? state : state.setValue(FACES.get(side), mode);
    }

    /** The blocks of a battery whose {@code face} is an outside face: the one block, or the halves of a tall one. */
    public List<BlockPos> faceBlocks(BlockState state, BlockPos pos, Direction face) {
        return List.of(pos);
    }

    /** Every block of the battery at {@code pos}: the one, or a tall one's two halves. */
    public List<BlockPos> blocks(BlockState state, BlockPos pos) {
        return List.of(pos);
    }

    /**
     * Mirrored (a structure set down mirrored), its front turns as any machine's does, and its left and right faces
     * change places: what was set on the face to one side is on the other side of it now.
     */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        EnumProperty<FaceMode> left = FACES.get(Side.LEFT);
        EnumProperty<FaceMode> right = FACES.get(Side.RIGHT);
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(left, state.getValue(right)).setValue(right, state.getValue(left));
    }

    /**
     * Nookworks' Wrench, sneaking: the face clicked goes on to its next setting - in, out, off - as a sneak-click sets a
     * pipe's side, asked as placing a block there would be, wearing the Wrench a point, and naming the face (the gauge
     * says it is the gauge). Not sneaking, the Wrench is let by and turns the battery (TecMachineBlock).
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || !player.isShiftKeyDown()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        Direction face = hit.getDirection();
        Side side = Side.of(state.getValue(FACING), face);
        if (side == null) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.nooktech.battery.gauge"));
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, stack)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            FaceMode next = mode(state, face).next();
            this.setFace(level, pos, state, face, next);
            // the Wrench's click a setting over, as on every machine's; a face set off lower, one set to give out between
            level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F,
                    next == FaceMode.OFF ? 0.8F : next == FaceMode.OUTPUT ? 0.9F : 1.0F);
            player.sendOverlayMessage(Component.translatable(next.translationKey(), this.faceName(state, side)));
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * The name of its face {@code side} on the block {@code state}, as the Wrench, Jade and its screen say it: the face's
     * own (a Large Battery's sides add their half).
     */
    public Component faceName(BlockState state, Side side) {
        return side.displayName();
    }

    /** Sets the face looking {@code face} to {@code mode}, on every block of the battery that wears it as one terminal. */
    protected void setFace(Level level, BlockPos pos, BlockState state, Direction face, FaceMode mode) {
        level.setBlock(pos, withMode(state, face, mode), Block.UPDATE_ALL);
    }

    /**
     * Set down, or its faces changed - set by the Wrench, turned, set down turned in a structure - whatever kept hold of
     * what it offers a side asks again, and the cable networks round it are walked again (an input face a network had not
     * found as one is found at once). Its gauge going up or down changes neither.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        boolean placed = !oldState.is(this);
        if (level instanceof ServerLevel && (placed || !sameFaces(oldState, state))) {
            level.invalidateCapabilities(pos);
            if (!placed) {
                MachineIO.networkChanged(level, pos); // set down, TecMachineBlock#onPlace has had it done
            }
        }
    }

    private static boolean sameFaces(BlockState a, BlockState b) {
        if (a.getValue(FACING) != b.getValue(FACING)) {
            return false;
        }
        for (EnumProperty<FaceMode> face : FACES.values()) {
            if (a.getValue(face) != b.getValue(face)) {
                return false;
            }
        }
        return true;
    }

    /** Taken away, what kept hold of its faces lets go (a tall one's upper half has no block entity to say so). */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        level.invalidateCapabilities(pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BatteryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.BATTERY.get(), BatteryBlockEntity::serverTick);
    }

    /** Shows {@code charge} segments on every block of the battery at {@code pos}. */
    public void showCharge(Level level, BlockPos pos, int charge) {
        BlockState state = level.getBlockState(pos);
        if (state.is(this) && state.getValue(CHARGE) != charge) {
            level.setBlock(pos, state.setValue(CHARGE, charge), Block.UPDATE_CLIENTS);
        }
    }

    /** Where the battery's store is, seen from one of its blocks: itself, or a tall one's lower half. */
    public BlockPos storeAt(BlockState state, BlockPos pos) {
        return pos;
    }

    /** A click anywhere on a battery reaches its store (the Large Battery's upper half has none of its own). */
    @Override
    protected BlockPos machineAt(BlockState state, BlockPos pos) {
        return this.storeAt(state, pos);
    }

    /** Its charge, from any block of it ({@link BatteryBlockEntity#comparatorSignal}). */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(this.storeAt(state, pos)) instanceof BatteryBlockEntity battery ? battery.comparatorSignal() : 0;
    }
}
