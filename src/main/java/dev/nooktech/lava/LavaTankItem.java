package dev.nooktech.lava;

import java.util.function.Consumer;

import dev.nooktech.machine.TecText;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * A Lava Tank as an item: what it still holds, as the Large Experience Tank and Nookworks' Copper Tank say their own - a
 * tank broken keeps its contents, so the line tells a full one from an empty one in a chest.
 */
public class LavaTankItem extends BlockItem {
    public LavaTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        SimpleFluidContent held = stack.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY);
        builder.accept((held.isEmpty()
                ? Component.translatable("tooltip.nooktech.lava_tank.empty", TecText.number(LavaTankBlockEntity.CAPACITY))
                : Component.translatable("tooltip.nooktech.lava_tank.holds", TecText.number(held.getAmount()),
                        TecText.number(LavaTankBlockEntity.CAPACITY))).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("tooltip.nooktech.lava_tank.keeps").withStyle(ChatFormatting.DARK_GRAY));
    }
}
