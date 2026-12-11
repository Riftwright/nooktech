package dev.nooktech.client;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.TooltipLines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The add-on's items' tooltips kept right of the pointer in an inventory, as the game's short ones are: broken to the
 * room there ({@link TooltipLines}; the user, 2026-11-26: 「クリエタブの説明が右に出たり左に出たりして目障り」). Only over the
 * screen's own panel - the creative inventory, a machine's screen; beside it (JEI's list at the screen's edge) a tooltip
 * stands where the game sets it. Nookworks does the same for its own items, so the two read alike in one tab.
 * <p>
 * And since 26.4, when the game breaks an item's tooltip lines at 170 px between any two Japanese or Chinese characters
 * (a closing bracket on a line of its own), ours that are wider are broken there between words first
 * ({@link TooltipLines#breakForVanilla}), as Nookworks breaks its own.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class TooltipRoom {
    private TooltipRoom() {}

    /**
     * Last of the tooltip's handlers, after every line of ours is in; on the render thread over an open inventory only, as
     * the creative search reads tooltips too, off that thread (as Nookworks' TooltipRoom#onItemTooltip): our lines broken
     * to the room right of the pointer over the panel ({@link TooltipLines#forItem}), else for the game's 170 px.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onItemTooltip(ItemTooltipEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ours(event.getItemStack()) || !minecraft.isSameThread() || !(minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        // over the panel, the room right of the pointer: 26.4 draws a slot's tooltip from lines already broken and asks no
        // GatherComponents of them (onGather below), so they are broken to that room here, before the game breaks them at
        // its 170 px - or the tooltip flips left of the pointer again where the room is less (the 26.4 review, 2026-12-09)
        int mouseX = (int) Math.floor(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()));
        int room = mouseX >= screen.getLeftPos() && mouseX < screen.getLeftPos() + screen.getImageWidth()
                ? TooltipLines.room(minecraft.getWindow().getGuiScaledWidth(), mouseX) : TooltipLines.VANILLA_WIDTH;
        // the name kept the first line, its pieces joined by line breaks (TooltipLines#forItem): the creative screen puts the
        // tab's name second and draws the first as the title
        List<Component> broken = TooltipLines.forItem(event.getToolTip(), room, (text, style) -> minecraft.font.width(FormattedText.of(text, style)));
        if (broken != null) {
            event.getToolTip().clear();
            event.getToolTip().addAll(broken);
        }
    }

    private static boolean ours(ItemStack stack) {
        return !stack.isEmpty() && NookTech.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }

    @SubscribeEvent
    static void onGather(RenderTooltipEvent.GatherComponents event) {
        if (!ours(event.getItemStack())) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        int mouseX = (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        if (mouseX < screen.getLeftPos() || mouseX >= screen.getLeftPos() + screen.getImageWidth()) {
            return;
        }
        TooltipLines.fit(event.getTooltipElements(), TooltipLines.room(event.getScreenWidth(), mouseX),
                (text, style) -> minecraft.font.width(FormattedText.of(text, style)));
    }
}
