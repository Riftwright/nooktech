package dev.nooktech.power;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;

/**
 * See {@link PowerMeterBlockEntity}. A small framed box between two terminals - the blue-collared one power comes in at,
 * the amber-collared one it goes out of, as the batteries' faces are painted - with a lit readout window on its other
 * faces. Its front is its out side: set down, power goes out the way the player looks (its in side toward them), any of
 * the six ways; Nookworks' Wrench turns it, and sneaking, sets its two ends as it sets a battery's faces ({@link #set}).
 */
public class PowerMeterBlock extends TecMachineBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    public PowerMeterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public EnumProperty<Direction> facing() {
        return FACING;
    }

    /**
     * The state with {@code face} made its other end: the in side, and the out side if it is the in side already. The face
     * across from it is the other of the two, power going straight through.
     */
    public static BlockState set(BlockState state, Direction face) {
        boolean in = state.getValue(FACING) == face.getOpposite();
        return state.setValue(FACING, in ? face : face.getOpposite());
    }

    /**
     * Nookworks' Wrench, sneaking: the face clicked takes power in, and clicked again gives it out ({@link #set}) - a
     * battery's in and out, at the face the player points at, worn, heard and said alike (the user, 2026-12-12: a
     * sneak-click turned it back whole, whichever face was clicked, where it sets a battery's face). Not sneaking, the
     * Wrench is let by and turns it (TecMachineBlock).
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || !player.isShiftKeyDown()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        Direction face = hit.getDirection();
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, stack)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            BlockState next = set(state, face);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F, next.getValue(FACING) == face ? 0.9F : 1.0F);
            player.sendOverlayMessage(said(next, face));
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    /** What the Wrench says of {@code face}, one of its two ends on {@code state}: which way it looks, and that it is in or out. */
    public static Component said(BlockState state, Direction face) {
        return Component.translatable(state.getValue(FACING) == face ? "message.nooktech.power_meter.output" : "message.nooktech.power_meter.input",
                Component.translatable("direction.nookworks." + face.getSerializedName()));
    }

    /** No status lamp: its readout is its light. */
    @Override
    protected boolean hasLamp() {
        return false;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getNearestLookingDirection());
    }

    /**
     * Turned, its in and out sides move: what took power through them asks again (NeoForge's capability listeners, which
     * Nookworks' networks keep), and the networks round it are walked again.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (oldState.is(state.getBlock()) && oldState.getValue(FACING) != state.getValue(FACING)) {
            level.invalidateCapabilities(pos);
            MachineIO.networkChanged(level, pos);
        }
    }

    /**
     * How far its reading in its top window (and its bottom one) is turned about the up axis to read the right way up for
     * one looking from {@code dx}, {@code dz} off its middle, in quarter turns from as one south of it reads it: 0 from
     * the south, 1 from the east, 2 from the north, 3 from the west - whichever side the eye is furthest off to, so it
     * turns only as the eye crosses a diagonal, where the window is seen corner on either way (PowerMeterRenderer).
     */
    public static int topTurn(double dx, double dz) {
        if (Math.abs(dz) >= Math.abs(dx)) {
            return dz >= 0 ? 0 : 2;
        }
        return dx > 0 ? 1 : 3;
    }

    /**
     * Whether its reading in its top or bottom window, turned {@code turn} quarter turns ({@link #topTurn}), runs along
     * the window's long side: the window is the readout faces' (eight pixels by six), laid long across its axis as the
     * model turns it with its facing - read by one standing at a readout window, it runs along the short side, and is
     * drawn narrower.
     */
    public static boolean topRunsLong(Direction.Axis out, int turn) {
        return (turn % 2 == 0) == (out == Direction.Axis.Z);
    }

    /** A comparator reads its flow, on the scale chosen on its screen. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof PowerMeterBlockEntity meter ? meter.signal() : 0;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerMeterBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.POWER_METER.get(), PowerMeterBlockEntity::serverTick);
    }
}
