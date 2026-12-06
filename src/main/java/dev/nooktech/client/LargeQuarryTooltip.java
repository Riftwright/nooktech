package dev.nooktech.client;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.machine.TecText;
import dev.nooktech.quarry.HeldKind;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * A Large Quarry's item carrying what it dug and held for want of room (broken, it keeps it) says how many things it
 * holds, under its name, as a Mob Data Bank's says how many mobs: set down, it hands them on.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class LargeQuarryTooltip {
    private LargeQuarryTooltip() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(TecItems.LARGE_QUARRY.get())) {
            return;
        }
        List<HeldKind> held = event.getItemStack().get(TecComponents.LARGE_QUARRY_HELD.get());
        if (held == null || held.isEmpty()) {
            return;
        }
        long count = held.stream().mapToLong(HeldKind::count).sum();
        var lines = event.getToolTip();
        lines.add(Math.min(1, lines.size()), Component.translatable("gui.nooktech.large_quarry.item_held", TecText.number(count))
                .withStyle(ChatFormatting.AQUA));
    }
}
