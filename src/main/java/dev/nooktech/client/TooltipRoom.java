package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.TooltipLines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

/**
 * The add-on's items' tooltips kept right of the pointer in an inventory, as the game's short ones are: broken to the
 * room there ({@link TooltipLines}; the user, 2026-11-26: 「クリエタブの説明が右に出たり左に出たりして目障り」). Only over the
 * screen's own panel - the creative inventory, a machine's screen; beside it (JEI's list at the screen's edge) a tooltip
 * stands where the game sets it. Nookworks does the same for its own items, so the two read alike in one tab.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class TooltipRoom {
    private TooltipRoom() {}

    @SubscribeEvent
    static void onGather(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !NookTech.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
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
