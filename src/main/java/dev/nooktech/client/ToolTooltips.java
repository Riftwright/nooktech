package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The Heavy Hammer's reach, under its name. The Reinforced Mob Bottle's own line went: Nookworks says it itself now, its
 * empty bottle's line following MobBottleItem#anyHealthWhen, where the two lines said opposite things (r21 review, D14-1).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ToolTooltips {
    private ToolTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        var lines = event.getToolTip();
        if (event.getItemStack().is(TecItems.HEAVY_HAMMER.get())) {
            lines.add(Math.min(1, lines.size()), Component.translatable("tooltip.nooktech.heavy_hammer").withStyle(ChatFormatting.GRAY));
        }
    }
}
