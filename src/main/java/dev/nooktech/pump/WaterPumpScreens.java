package dev.nooktech.pump;

import dev.nooktech.NookTech;
import dev.nooktech.TecStartupConfig;
import dev.nookworks.fluid.WaterPumpBlock;
import dev.nookworks.fluid.WaterPumpBlockEntity;
import dev.nookworks.registry.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * A Nookworks Water Pump clicked opens the screen the add-on gives it ({@link WaterPumpMenu}), where Nookworks only said
 * its status in the action bar - which the screen says too - whatever is held, as its machines with a screen open
 * theirs (the click rules agreed with Nookworks for the Motor, 2026-11-05); crouching, or with a Wrench, as before. A
 * Copper Pipe or Copper Tank is set against it without a crouch, as before: they are what it pumps into, as every shaft
 * line starts at a Motor and a Shaft is set against one so. Only with machine upgrades on: the screen is for its gear
 * (the user, 2026-12-06), and with them off the pump is Nookworks' alone.
 * <p>
 * Opened in the block's turn of the click (NeoForge's UseItemOnBlockEvent, its BLOCK phase), as the Motor's: an item's
 * own use on a block goes first, and a claim that says no to the block's use is minded.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class WaterPumpScreens {
    private WaterPumpScreens() {}

    @SubscribeEvent
    static void use(UseItemOnBlockEvent event) {
        Player player = event.getPlayer();
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK || player == null || event.getHand() != InteractionHand.MAIN_HAND
                || !TecStartupConfig.machineUpgrades() || player.isSecondaryUseActive() || event.getItemStack().is(Tags.Items.TOOLS_WRENCH)
                || setAgainst(player, event.getItemStack())
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof WaterPumpBlock)
                || !(event.getLevel().getBlockEntity(event.getPos()) instanceof WaterPumpBlockEntity pump)) {
            return;
        }
        event.cancelWithResult(InteractionResult.SUCCESS);
        if (!event.getLevel().isClientSide()) {
            WaterPumpMenu.open(player, pump);
        }
    }

    /**
     * Whether {@code player} holds what is set against a pump (in the main hand, or the off hand with the main hand
     * empty): a Copper Pipe or a Copper Tank, which it pumps into.
     */
    private static boolean setAgainst(Player player, ItemStack held) {
        return pipeOrTank(held) || held.isEmpty() && pipeOrTank(player.getOffhandItem());
    }

    private static boolean pipeOrTank(ItemStack stack) {
        return stack.is(ModItems.COPPER_PIPE.get()) || stack.is(ModItems.COPPER_TANK.get());
    }
}
