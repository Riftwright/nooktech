package dev.nooktech.tank;

import java.util.function.Consumer;

import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.registry.ModDataComponents;
import dev.nooktech.machine.TecText;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * A Large Experience Tank as an item: what it still holds, as Nookworks' Copper Tank says its own - a tank broken keeps
 * its contents, so the line tells a full one from an empty one in a chest.
 */
public class LargeExperienceTankItem extends BlockItem {
    public LargeExperienceTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        SimpleFluidContent held = stack.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY);
        builder.accept((held.isEmpty()
                ? Component.translatable("tooltip.nooktech.large_experience_tank.empty", TecText.number(LargeExperienceTankBlockEntity.CAPACITY))
                : Component.translatable("tooltip.nooktech.large_experience_tank.holds", TecText.number(held.getAmount()),
                        TecText.number(LargeExperienceTankBlockEntity.CAPACITY), TecText.number(ExperienceFluids.points(held.getAmount())))).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("tooltip.nooktech.large_experience_tank.keeps").withStyle(ChatFormatting.DARK_GRAY));
    }
}
