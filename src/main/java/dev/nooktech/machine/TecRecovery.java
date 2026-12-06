package dev.nooktech.machine;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.ropeway.RopewayStationBlock;
import dev.nooktech.wire.UtilityPoleBlock;
import dev.nooktech.zipline.ZiplineAnchorBlock;
import dev.nookworks.feature.WrenchRecovery;
import dev.nookworks.item.WrenchItem;
import dev.nookworks.item.WrenchMode;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Nookworks' Wrench in its Recover mode (its WrenchRecovery) on the add-on's blocks that need more than it does by itself,
 * taken up here before the Wrench's own turn (its onItemUseFirst). On the client the click is let go with a swing; the
 * server decides, as the Wrench's own click is. From the review of 2026-12-05:
 * <ul>
 * <li>One of the add-on's tall things clicked above its foot - a Ropeway Station, a Zipline Anchor, a Utility Pole, a Large
 * Battery's top - is taken up from its foot, as if that were clicked, its item with its power and what it holds going
 * into the inventory. A station or an anchor struck above its foot was let go of with nothing given back, the Wrench
 * being no pickaxe for the foot; a pole's item fell at its foot, out of the Wrench's reach.</li>
 * <li>A Large Quarry holding what it dug and a Packed Storage Barrel give themselves to a creative player broken by hand
 * (their loot table gives nothing then); taken up by the Wrench, which hands a creative player the loot table's drop all
 * the same, they give nothing more ({@link #recovering}) - each came back twice.</li>
 * </ul>
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class TecRecovery {
    /** Server thread only: whether a block is being taken up here now. */
    private static boolean recovering;

    private TecRecovery() {}

    /** Whether the Wrench is taking a block up here now: a block's own drop for a creative player is not given then. */
    public static boolean recovering() {
        return recovering;
    }

    @SubscribeEvent
    static void clickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.WRENCH.get()) || WrenchItem.mode(stack) != WrenchMode.RECOVER) {
            return;
        }
        BlockState state = event.getLevel().getBlockState(event.getPos());
        BlockPos at = footOf(state, event.getPos());
        if (at == null && (state.getBlock() instanceof dev.nooktech.quarry.LargeQuarryBlock || state.getBlock() instanceof dev.nooktech.packing.PackedBarrelBlock)) {
            at = event.getPos();
        }
        if (at == null) {
            return;
        }
        event.setCanceled(true);
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ServerPlayer player) {
            boolean was = recovering;
            recovering = true;
            try {
                event.setCancellationResult(WrenchRecovery.recover(level, at, player, event.getHand()));
            } finally {
                recovering = was;
            }
        } else {
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** The foot of the tall thing of ours {@code state} at {@code pos} is a block of, when that is not {@code pos}; else null. */
    public static @Nullable BlockPos footOf(BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof RopewayStationBlock && state.getValue(RopewayStationBlock.PART) > 0) {
            return RopewayStationBlock.footOf(state, pos);
        }
        if (state.getBlock() instanceof ZiplineAnchorBlock && state.getValue(ZiplineAnchorBlock.PART) > 0) {
            return ZiplineAnchorBlock.footOf(state, pos);
        }
        if (state.getBlock() instanceof UtilityPoleBlock && state.getValue(UtilityPoleBlock.PART) > 0) {
            return pos.below(state.getValue(UtilityPoleBlock.PART));
        }
        if (state.getBlock() instanceof LargeBatteryBlock && state.getValue(LargeBatteryBlock.HALF) == DoubleBlockHalf.UPPER) {
            return pos.below();
        }
        return null;
    }
}
