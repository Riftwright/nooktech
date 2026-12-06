package dev.nooktech.shaft;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;

/**
 * A piece of shaft with a shift lever on it (the Clutch, the Reversing Gear): the lever thrown over ({@link #POWERED},
 * as vanilla's lever has it) or not - by hand, a click throwing it over or back, or by a redstone
 * signal as it comes and goes ({@link #TRIGGERED}, the signal it has, as vanilla's dispenser marks it): a signal coming
 * throws it over, its going throws it back, as a door follows a hand and a signal alike (the user, 2026-10-31: its lever
 * is there already, so a hand works it; a signal still throws it, the lever moving with it).
 */
public abstract class LeveredShaftBlock extends ShaftBlock {
    /** Its lever thrown over: the piece shifted (a Clutch apart, a Reversing Gear straight through). */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** The redstone signal it has, as last seen: its lever thrown when one comes, back when it goes. */
    public static final BooleanProperty TRIGGERED = BlockStateProperties.TRIGGERED;

    protected LeveredShaftBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(POWERED, false).setValue(TRIGGERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED, TRIGGERED);
    }

    /** Set down where a signal is, its lever thrown by it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean signal = context.getLevel().hasNeighborSignal(context.getClickedPos());
        return super.getStateForPlacement(context).setValue(POWERED, signal).setValue(TRIGGERED, signal);
    }

    /**
     * A click throws its lever over, or back, whatever is held - a block too - as vanilla's lever (the user, 2026-11-05:
     * 「レバーと一緒にしてほしい。ブロック持ってても普通に切り替えられる」), and says over the hotbar what the piece does
     * now. A block is set on against it sneaking - but a Shaft without (「電動軸だけは例外的にスニークしなくてもおける方が
     * 便利」), as a line is built on through it, from the off hand too with the main hand empty - and Nookworks' Wrench is
     * let by to turn it.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (stack.is(Tags.Items.TOOLS_WRENCH) || stack.is(TecItems.SHAFT.get())
                || stack.isEmpty() && player.getOffhandItem().is(TecItems.SHAFT.get())) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            this.thrown(state.cycle(POWERED), level, pos, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            this.thrown(state.cycle(POWERED), level, pos, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** A signal coming throws its lever over, its going throws it back: what a hand did since, the signal undoes. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation,
            boolean movedByPiston) {
        boolean signal = level.hasNeighborSignal(pos);
        if (signal == state.getValue(TRIGGERED)) {
            return;
        }
        BlockState next = state.setValue(TRIGGERED, signal);
        if (next.getValue(POWERED) != signal) {
            this.thrown(next.setValue(POWERED, signal), level, pos, null);
        } else {
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Set to {@code state}, its lever just thrown: the lever's click, the piece's own sound as it shifts, and a hand that
     * threw it told what it does now ({@link #leverLine}) - a signal's throw tells no one.
     */
    private void thrown(BlockState state, Level level, BlockPos pos, @Nullable Player player) {
        boolean over = state.getValue(POWERED);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, over ? 0.6F : 0.5F);
        this.shifted(level, pos, over);
        level.gameEvent(player, over ? GameEvent.BLOCK_ACTIVATE : GameEvent.BLOCK_DEACTIVATE, pos);
        if (player != null) {
            player.sendOverlayMessage(this.leverLine(state));
        }
    }

    /** The sound of the piece shifting as its lever is thrown {@code over} or back. */
    protected abstract void shifted(Level level, BlockPos pos, boolean over);

    /**
     * What the piece does with its lever as {@code state} has it, in a word and its tone's colour: Jade's first line for
     * it (ShaftBlockEntity), and what a hand that throws the lever is told over the hotbar.
     */
    public abstract Component leverLine(BlockState state);
}
