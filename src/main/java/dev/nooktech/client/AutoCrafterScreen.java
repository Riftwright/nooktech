package dev.nooktech.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Auto Crafter's screen: the add-on's machine screen, its pattern 3x3 at the left in brass-edged slots as Nookworks'
 * Sorter frames its filter (what sits in them is a pattern, not stored), the arrow to what it makes - shown faded in the
 * empty output - and its stock in a row under the bay, on the panel's steel as the inventory's rows are (nine slots
 * across left the bay's walls a pixel's margin); a stock slot whose cell is empty is veiled, as nothing goes in it. On hover an empty cell says how to set it, its status what it is waiting for.
 */
public class AutoCrafterScreen extends TecMachineScreen<AutoCrafterMenu> {
    /** The veil over a stock slot whose cell the pattern leaves empty. */
    private static final int UNUSED = 0x9A1B1D21;

    public AutoCrafterScreen(AutoCrafterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** Where the screen stands, for JEI's drag onto a cell. */
    public int left() {
        return this.leftPos;
    }

    public int top() {
        return this.topPos;
    }

    private boolean isCell(Slot slot) {
        return slot.index >= AutoCrafterMenu.PATTERN_SLOT && slot.index < AutoCrafterMenu.MADE_SLOT;
    }

    private boolean isStock(Slot slot) {
        return slot.index < AutoCrafterBlockEntity.STOCK;
    }

    /** The pattern's cells are framed in brass, as a filter is, beside its fittings. */
    @Override
    protected boolean isFitting(Slot slot) {
        return this.isCell(slot) || super.isFitting(slot);
    }

    /** The bay ends where every machine's does: the stock row stands under it, on the steel. */
    @Override
    protected int bayHeight() {
        return TecLayout.BAY_BOTTOM - 16;
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            Slot slot = this.menu.slots.get(i);
            if (this.menu.cell(i).isEmpty() && !slot.hasItem()) {
                g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, UNUSED);
            }
        }
    }

    /** "Makes" what the pattern makes, over the empty output it is shown faded in; "Takes" a cell's item over its stock. */
    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        if (slot.index == AutoCrafterBlockEntity.OUTPUT) {
            return AutoCrafterBlockEntity.makes(hint).withStyle(ChatFormatting.GRAY);
        }
        return super.takes(slot, hint);
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        super.tooltip(lines, mouseX, mouseY);
        Slot slot = this.getRawHoveredSlot();
        if (!lines.isEmpty() || slot == null || slot.hasItem()) {
            return;
        }
        if (this.isCell(slot)) {
            lines.add(Component.translatable("gui.nooktech.auto_crafter.cell"));
            lines.add(Component.translatable("gui.nooktech.auto_crafter.cell.hint").withStyle(ChatFormatting.GRAY));
        } else if (this.isStock(slot) && this.menu.cell(slot.index).isEmpty()) {
            lines.add(Component.translatable("gui.nooktech.auto_crafter.unused").withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * Waiting for a set, it names what is missing from it in Nookworks' words, as its Retort does: the cells' items with
     * none in stock, the same one in several cells once, counted ("Copper Ingot ×2").
     */
    @Override
    protected @Nullable Component statusDetail() {
        if (this.menu.status() != TecStatus.MISSING_INGREDIENTS) {
            return super.statusDetail();
        }
        List<ItemStack> missing = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            ItemStack cell = this.menu.cell(i);
            if (cell.isEmpty() || this.menu.slots.get(i).hasItem()) {
                continue;
            }
            int at = -1;
            for (int m = 0; m < missing.size() && at < 0; m++) {
                at = ItemStack.isSameItemSameComponents(missing.get(m), cell) ? m : -1;
            }
            if (at < 0) {
                missing.add(cell);
                counts.add(1);
            } else {
                counts.set(at, counts.get(at) + 1);
            }
        }
        if (missing.isEmpty()) {
            return null; // a sync behind: the set it waited for has just come in
        }
        MutableComponent names = null;
        for (int m = 0; m < missing.size(); m++) {
            MutableComponent name = missing.get(m).getHoverName().copy();
            if (counts.get(m) > 1) {
                name.append(" ×" + counts.get(m));
            }
            names = names == null ? name : names.append(Component.translatable("nookworks.list.separator")).append(name);
        }
        return Component.translatable("gui.nookworks.machine.status.no_reagent.detail", names);
    }
}
