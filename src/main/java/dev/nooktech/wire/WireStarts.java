package dev.nooktech.wire;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

/**
 * A wire, a zipline's cable or a ropeway's started and its coils put away: the start is let go. It is kept on the stack
 * and let go as its player carries it (WireCoilItem#inventoryTick), and a stack shift-clicked from the hand into a chest
 * or thrown never came to that: it kept a start no one saw, and stacked with no other coil (the review of 2026-12-14).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class WireStarts {
    private WireStarts() {}

    @SubscribeEvent
    static void closed(PlayerContainerEvent.Close event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        for (Slot slot : event.getContainer().slots) {
            if (!(slot.container instanceof Inventory) && letGo(slot.getItem())) {
                slot.setChanged();
            }
        }
    }

    @SubscribeEvent
    static void thrown(ItemTossEvent event) {
        letGo(event.getEntity().getItem());
    }

    private static boolean letGo(ItemStack stack) {
        return !stack.isEmpty() && stack.remove(TecComponents.WIRE_START.get()) != null;
    }
}
