package dev.nooktech.power;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;

/**
 * The Large Battery: two blocks high, as a door stands; its store in the lower half, the upper one passing on to it.
 * Each half has its own terminal on each side - back, left and right - set apart, so one half of a face can give out while
 * the other takes in (the user, 2026-12-04: 「同じ面の上が出力・下が入力みたいなことができない。出来たほうが便利」; until
 * then a side was set on both halves at once); its top (on the upper half) and bottom (on the lower) one each.
 * To Nookworks' power it is one machine ({@link MachineIO.Part}): power drawn from or given to its upper half is asked of
 * claims as the lower half's owner's, not as nobody's. Nookworks' Wrench leaves a two-high block alone (a door's halves
 * would come apart), so this one turns itself on a Wrench's click, both halves together, as the Wrench turns a block.
 */
public class LargeBatteryBlock extends BatteryBlock implements MachineIO.Part {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public LargeBatteryBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(HALF, DoubleBlockHalf.LOWER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        boolean towardOther = dir == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
        if (towardOther && !(neighbourState.is(this) && neighbourState.getValue(HALF) != half)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
    }

    /**
     * Broken from the top in survival, the lower half (which drops the battery, with its charge) goes with it, as a
     * door's does; in creative, without a drop. It is a keeper, dropping to any hand: broken from the top or the bottom,
     * the same battery comes back.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState lower = level.getBlockState(below);
            if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
                if (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(lower)) {
                    level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                } else {
                    level.destroyBlock(below, true, player);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A Wrench's click (not sneaking: that sets the face clicked) turns the whole battery a quarter clockwise. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (stack.is(Tags.Items.TOOLS_WRENCH) && !player.isShiftKeyDown()) {
            return this.turn(stack, state, level, pos, player, hand, hit.getDirection());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /**
     * Turns both halves a quarter clockwise, their faces' settings with them, as Nookworks' Wrench turns a block: asked
     * as it asks (adventure mode, spawn protection, and the claim mods that hang off those) of both halves, with the
     * Wrench's sound and a point of its wear. (Not by Nookworks' place-event asking, which takes the cell asked about
     * away for a moment - and with it the lower half's block entity, put back as a new one.)
     */
    private InteractionResult turn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            Direction face) {
        BlockPos lower = this.storeAt(state, pos);
        for (BlockPos half : List.of(lower, lower.above())) {
            if (!level.mayInteract(player, half) || !player.mayUseItemAt(half, face, stack)) {
                return InteractionResult.FAIL;
            }
        }
        if (!level.isClientSide()) {
            for (BlockPos half : List.of(lower, lower.above())) {
                BlockState there = level.getBlockState(half);
                if (there.is(this)) {
                    level.setBlock(half, there.rotate(Rotation.CLOCKWISE_90), Block.UPDATE_ALL);
                }
            }
            level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.hurtAndBreak(1, player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void setFace(Level level, BlockPos pos, BlockState state, Direction face, FaceMode mode) {
        if (face.getAxis() != Direction.Axis.Y) {
            // a side's terminal is its half's own
            level.setBlock(pos, withMode(state, face, mode), Block.UPDATE_ALL);
            return;
        }
        // the top and the bottom, kept on both halves alike as before
        BlockPos lower = this.storeAt(state, pos);
        for (BlockPos half : List.of(lower, lower.above())) {
            BlockState there = level.getBlockState(half);
            if (there.is(this)) {
                level.setBlock(half, withMode(there, face, mode), Block.UPDATE_ALL);
            }
        }
    }

    /** A side's name with its half, "Back (upper)"; the top and the bottom as they are, one each. */
    @Override
    public Component faceName(BlockState state, Side side) {
        if (side == Side.TOP || side == Side.BOTTOM) {
            return side.displayName();
        }
        return Component.translatable("gui.nooktech.battery.side_half", side.displayName(), halfName(state.getValue(HALF)));
    }

    /** "upper" or "lower", as a side's name carries it. */
    public static Component halfName(DoubleBlockHalf half) {
        return Component.translatable(half == DoubleBlockHalf.UPPER ? "gui.nooktech.battery.half.upper" : "gui.nooktech.battery.half.lower");
    }

    @Override
    public void showCharge(Level level, BlockPos pos, int charge) {
        super.showCharge(level, pos, charge);
        super.showCharge(level, pos.above(), charge);
    }

    @Override
    public List<BlockPos> faceBlocks(BlockState state, BlockPos pos, Direction face) {
        BlockPos lower = this.storeAt(state, pos);
        return face == Direction.UP ? List.of(lower.above()) : face == Direction.DOWN ? List.of(lower) : List.of(lower, lower.above());
    }

    @Override
    public List<BlockPos> blocks(BlockState state, BlockPos pos) {
        BlockPos lower = this.storeAt(state, pos);
        return List.of(lower, lower.above());
    }

    @Override
    public BlockPos storeAt(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    /** The lower half, whose block entity answers for the whole battery (always in the same chunk column). */
    @Override
    public BlockPos body(BlockState state, BlockPos pos) {
        return this.storeAt(state, pos);
    }

    /** The lower half's holds the battery; the upper's holds nothing (UpperPartBlockEntity), answering claims as the lower. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new BatteryBlockEntity(pos, state)
                : dev.nooktech.machine.UpperPartBlockEntity.of(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? super.getTicker(level, state, type) : null;
    }
}
