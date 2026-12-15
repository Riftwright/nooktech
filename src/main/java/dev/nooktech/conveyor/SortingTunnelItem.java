package dev.nooktech.conveyor;


import org.jspecify.annotations.Nullable;

import dev.nookworks.block.BlockSounds;
import dev.nookworks.feature.Permission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * A Sorting Tunnel's item. Clicked onto the top of a plain, straight Conveyor Belt, it is laid over that belt in its
 * line, facing as the belt did, and covers it - broken, it comes off and leaves the belt where it was (the user,
 * 2026-11-14; until then the belt was given back and a broken tunnel left a gap in the line) - so a tunnel goes into a
 * running line where it is wanted, which is how one is mostly laid; sneaking, it is set as any block is. Clicked on a belt's front end it lays the run's next belt
 * as the Conveyor Belt's item does (ConveyorBeltItem); anywhere else it is set facing away from its player, as a belt.
 */
public class SortingTunnelItem extends ConveyorBeltItem {
    public SortingTunnelItem(Block block, Properties properties) {
        super(block, properties);
    }

    /**
     * The tunnel that clicking the belt at {@code hit} on its {@code face} with {@code tunnel} sets in that belt's place: a
     * plain flat belt, not a corner, clicked on its top, facing as it does; null for anything else.
     */
    public static @Nullable BlockState replacing(Level level, BlockPos hit, Direction face, Block tunnel) {
        BlockState belt = level.getBlockState(hit);
        if (face != Direction.UP || !(belt.getBlock() instanceof ConveyorBeltBlock) || belt.getBlock() instanceof SortingTunnelBlock
                || belt.getValue(ConveyorBeltBlock.SLOPE) != ConveyorBeltBlock.Slope.FLAT || belt.getValue(ConveyorBeltBlock.CORNER) != ConveyorBeltBlock.Corner.NONE) {
            return null;
        }
        BlockState state = tunnel.defaultBlockState().setValue(ConveyorBeltBlock.FACING, belt.getValue(ConveyorBeltBlock.FACING))
                .setValue(ConveyorBeltBlock.RUNNING, belt.getValue(ConveyorBeltBlock.RUNNING));
        return ConveyorBeltBlock.shaped(state, level, hit);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = player != null && player.isSecondaryUseActive() ? null : replacing(level, pos, context.getClickedFace(), this.getBlock());
        if (state == null) {
            return super.useOn(context);
        }
        ItemStack stack = context.getItemInHand();
        if (player != null && (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), stack))) {
            return InteractionResult.FAIL;
        }
        // Claims asked before anything changes, as carrying a block asks them: the belt taken up as one who could break it,
        // the tunnel set as one who may place it (r1 T1-CMP-003: a claim that let a stranger use and not break, swapped).
        // Asked after, by NeoForge's place event alone, a refusal put the belt and the tunnel back but left the belt given
        // back in hand: one more belt each time (T1-COD-005).
        if (player != null && level instanceof ServerLevel server && (!Permission.mayTake(server, pos, player)
                || !Permission.mayPlace(server, pos, context.getClickedFace(), player, state))) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            // it covers the belt, which stays its own: broken, it comes off and the belt is left (a place event refused
            // after puts the belt back and this block entity with it)
            if (level.getBlockEntity(pos) instanceof SortingTunnelBlockEntity tunnel) {
                tunnel.setOverBelt(true);
                tunnel.applyComponentsFromItemStack(stack); // the name it was given at an anvil, as a block set down has it
                tunnel.setChanged();
            }
            BlockSoundSet sound = state.getSounds(level, pos, player);
            BlockSounds.play(level, null, pos, sound.placeSound(), SoundSource.BLOCKS, (sound.volume() + 1.0F) / 2.0F, sound.pitch() * 0.8F);
            level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
            if (player == null || !player.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
