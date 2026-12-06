package dev.nooktech.client.databank;

import dev.nooktech.NookTech;
import dev.nooktech.databank.MobData;
import dev.nooktech.registry.TecItems;
import net.minecraft.world.level.Level;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * A Mob Data Bank's item carrying a book (broken, it keeps it) says how many mobs it holds, under its name; every one says
 * that ten hours without power wipe all its data, bosses included, and one with data how long it is kept still - an item
 * has no power, and its hours count in a chest as they would standing (the user, 2026-11-03: told plainly, so nobody loses
 * it unknowingly).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class DataBankTooltip {
    private DataBankTooltip() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(TecItems.MOB_DATA_BANK.get())) {
            return;
        }
        MobData data = event.getItemStack().get(TecComponents.MOB_DATA.get());
        var lines = event.getToolTip();
        if (data != null && !data.book().isEmpty()) {
            lines.add(Math.min(1, lines.size()),
                    Component.translatable("gui.nooktech.mob_data_bank.item_count", TecText.number(data.book().size())).withStyle(ChatFormatting.AQUA));
        }
        // and the enchantments it has learnt for an Enchanter, as its Jade readout counts them (r21 round 3, T4-3)
        if (data != null && !data.enchantments().isEmpty()) {
            lines.add(Math.min(data.book().isEmpty() ? 1 : 2, lines.size()),
                    Component.translatable("gui.nooktech.mob_data_bank.enchantments", TecText.number(data.enchantments().size())).withStyle(ChatFormatting.AQUA));
        }
        lines.add(DataBankPage.oneLine(Component.translatable("gui.nooktech.mob_data_bank.rule")).withStyle(ChatFormatting.GRAY));
        Level level = net.minecraft.client.Minecraft.getInstance().level;
        Component life = data == null || level == null ? null : data.lifeLine(level.getGameTime());
        if (life != null) {
            lines.add(life);
        }
    }
}
