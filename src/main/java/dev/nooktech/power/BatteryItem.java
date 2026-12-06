package dev.nooktech.power;

import java.util.List;

import dev.nooktech.machine.TecText;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** A battery as an item: the charge it keeps, shown as a bar under it (as a tool's wear is). */
public class BatteryItem extends BlockItem {
    /** Nookworks' line under any machine's item that keeps power ("%s FE stored", its HeldFluidTooltips). */
    static final String HELD_ENERGY_LINE = "tooltip.nookworks.held_energy";
    /** The battery's hint line (TecHintTooltips), under which its charge stands. */
    static final String HINT_LINE = "tooltip.nooktech.hint.battery";

    private final int capacity;

    public BatteryItem(Block block, Properties properties, int capacity) {
        super(block, properties);
        this.capacity = capacity;
    }

    public static int charge(ItemStack stack) {
        Integer held = stack.get(ModDataComponents.HELD_ENERGY.get());
        return held == null ? 0 : held;
    }

    /**
     * Puts the battery's charge, of its capacity, into its tooltip {@code lines}, once: in place of the line Nookworks adds
     * under any machine's item that keeps power, so the charge is not said twice, under the battery's hint wherever the
     * two mods' lines came in, and there empty too (when Nookworks adds none). Called last, after both are in.
     */
    public static void chargeLine(List<Component> lines, ItemStack stack) {
        if (!(stack.getItem() instanceof BatteryItem battery)) {
            return;
        }
        lines.removeIf(line -> isLine(line, HELD_ENERGY_LINE));
        int at = Math.min(1, lines.size());
        for (int i = 0; i < lines.size(); i++) {
            if (isLine(lines.get(i), HINT_LINE)) {
                at = i + 1;
            }
        }
        lines.add(at, Component.translatable("tooltip.nooktech.battery.charge", TecText.number(charge(stack)), TecText.number(battery.capacity))
                .withStyle(ChatFormatting.GRAY));
    }

    private static boolean isLine(Component line, String key) {
        return line.getContents() instanceof TranslatableContents t && t.getKey().equals(key);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return charge(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * Math.min(1.0F, (float) charge(stack) / this.capacity));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.15F + 0.2F * Math.min(1.0F, (float) charge(stack) / this.capacity), 0.7F, 1.0F);
    }

    /** Held full, it is the quest book's "power to carry" for whoever carries it, looked at once a second. */
    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity owner,
            net.minecraft.world.entity.@org.jspecify.annotations.Nullable EquipmentSlot slot) {
        super.inventoryTick(stack, level, owner, slot);
        if (owner instanceof net.minecraft.world.entity.player.Player player && level.getGameTime() % 20 == 0 && charge(stack) >= this.capacity) {
            dev.nooktech.advancement.TecTriggers.did(player, dev.nooktech.advancement.TecTriggers.BATTERY_FULL);
        }
    }

    public int capacity() {
        return this.capacity;
    }
}
