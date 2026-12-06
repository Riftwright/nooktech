package dev.nooktech.packing;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The Packing Wrap (梱包材): kraft paper and steel strapping, used on a Nookworks Storage Barrel to pack it where it
 * stands, everything in it - the barrel a Packed Storage Barrel block there, facing its packer, to break and carry
 * ({@link Packing}) - one wrap a barrel, used up. Asked before the barrel is (a click with it on a barrel would open the
 * barrel, or put the wrap in it); on anything else it does nothing.
 */
public class PackingWrapItem extends Item {
    public PackingWrapItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        if (!Packing.packs(level.getBlockState(context.getClickedPos()))) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        // packed in place, nothing handed over: a creative player's full inventory deletes nothing (r1 T1-COD-004 was the
        // packed item dropped beside one); facing its packer, else the way the barrel faced
        Direction toward = player != null ? context.getHorizontalDirection().getOpposite()
                : level.getBlockState(context.getClickedPos()).getOptionalValue(BlockStateProperties.FACING).orElse(Direction.NORTH);
        if (!Packing.pack(server, context.getClickedPos(), context.getClickedFace(), toward, player)) {
            return InteractionResult.FAIL;
        }
        if (player == null || !player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        server.gameEvent(player, GameEvent.BLOCK_CHANGE, context.getClickedPos());
        return InteractionResult.SUCCESS;
    }
}
