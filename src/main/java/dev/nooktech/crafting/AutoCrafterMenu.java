package dev.nooktech.crafting;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Auto Crafter's screen: the add-on's machine screen ({@link TecLayout#AUTO_CRAFTER}: its stock, result slots and gear),
 * and its pattern - nine ghost slots, 3x3, as Nookworks' Sorter's filter is: an item clicked onto a cell registers a copy
 * of one (the item stays in hand), an empty hand clears it; nothing is ever moved into or out of them. After them, out of
 * sight, what the pattern makes, sent to the client for the screen to show (the client has no recipes to work it out).
 * A shift-clicked stack goes into the stock spread over the cells that take it, as a hopper fills them.
 */
public class AutoCrafterMenu extends TecMachineMenu {
    /** The pattern's top-left cell: a slot's item spot, the cells 18 apart. */
    public static final int PATTERN_X = 24;
    public static final int PATTERN_Y = 19;
    /** The pattern's first ghost slot, after the machine's; what it makes after the nine. */
    public static final int PATTERN_SLOT = AutoCrafterBlockEntity.SLOTS;
    public static final int MADE_SLOT = PATTERN_SLOT + AutoCrafterBlockEntity.STOCK;

    private final Container pattern;
    private final @Nullable AutoCrafterBlockEntity crafter;

    /** Opens the screen of {@code crafter} for {@code player}. */
    public static void open(Player player, AutoCrafterBlockEntity crafter) {
        Component title = crafter.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> new AutoCrafterMenu(id, inventory, crafter, crafter.pattern(),
                crafter.made(), TecMachineMenu.data(crafter), crafter, crafter.getBlockPos()), title),
                buf -> TecMachineMenu.write(buf, TecLayout.AUTO_CRAFTER, crafter.getBlockPos()));
    }

    /**
     * The client's: stand-ins for the machine's slots, its pattern and what it makes, filled by the server's sync. Its
     * stock knows the pattern as the machine does, so a shift-click lands where the server puts it.
     */
    public static AutoCrafterMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        SimpleContainer pattern = new SimpleContainer(AutoCrafterBlockEntity.STOCK);
        Container slots = new SimpleContainer(TecLayout.AUTO_CRAFTER.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return AutoCrafterBlockEntity.takes(slot, stack, pattern);
            }
        };
        return new AutoCrafterMenu(containerId, inventory, slots, pattern, new SimpleContainer(1), TecMachineMenu.clientData(), null, pos);
    }

    public AutoCrafterMenu(int containerId, Inventory inventory, Container slots, Container pattern, Container made, ContainerData data,
            @Nullable AutoCrafterBlockEntity crafter, @Nullable BlockPos pos) {
        super(TecMenus.AUTO_CRAFTER.get(), containerId, inventory, TecLayout.AUTO_CRAFTER, slots, data, crafter, pos, ghosts(pattern, made));
        this.pattern = pattern;
        this.crafter = crafter;
    }

    private static List<Slot> ghosts(Container pattern, Container made) {
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            slots.add(new Ghost(pattern, i, PATTERN_X + i % 3 * 18, PATTERN_Y + i / 3 * 18));
        }
        TecLayout.Spot output = TecLayout.AUTO_CRAFTER.spots().get(AutoCrafterBlockEntity.OUTPUT);
        slots.add(new Ghost(made, 0, output.x(), output.y()) {
            @Override
            public boolean isActive() {
                return false; // shown by the screen, faded in the empty output; never clicked
            }
        });
        return slots;
    }

    /** A slot that shows what it holds and takes nothing in or out: a pattern's cell, or what the pattern makes. */
    private static class Ghost extends Slot {
        Ghost(Container container, int slot, int x, int y) {
            super(container, slot, x, y, Slot.Section.CONTAINER);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    /** The pattern's cell {@code cell}: what it takes, empty for none. */
    public ItemStack cell(int cell) {
        return this.pattern.getItem(cell);
    }

    /**
     * {@code player} set the pattern, a cell of it or the whole: on the server, a pattern that makes something earns them
     * the Auto Crafter's advancement.
     */
    public void patternSetBy(Player player) {
        if (this.crafter != null && !this.crafter.result().isEmpty()) {
            TecTriggers.did(player, TecTriggers.PATTERN_SET);
        }
    }

    /** What the pattern makes, as the server last said; empty for nothing. */
    public ItemStack made() {
        return this.slots.get(MADE_SLOT).getItem();
    }

    /** Sets the whole pattern (JEI's +, through TecNetwork.Pattern): on the server, the machine's; on the client, its copy. */
    public void setPattern(List<ItemStack> cells) {
        if (this.crafter != null) {
            this.crafter.setPattern(cells);
            return;
        }
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            ItemStack cell = i < cells.size() ? cells.get(i) : ItemStack.EMPTY;
            this.pattern.setItem(i, cell.isEmpty() ? ItemStack.EMPTY : cell.copyWithCount(1));
        }
    }

    /**
     * A plain click on a cell sets it to a copy of one of what is held, or clears it with an empty hand, on both sides
     * alike; any other click on it (shift, a number key, a throw, a double-click) does nothing, as on Nookworks' Sorter. What
     * the pattern makes is only shown.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= PATTERN_SLOT && slotIndex < MADE_SLOT) {
            if (input == ContainerInput.PICKUP) {
                ItemStack carried = this.getCarried();
                this.pattern.setItem(slotIndex - PATTERN_SLOT, carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
                this.patternSetBy(player);
            }
            return;
        }
        if (slotIndex == MADE_SLOT) {
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /**
     * Shift-clicked from the player's inventory, what the pattern takes goes into its stock one at a time into the least
     * stocked cell that takes it, so a stack of nine nuggets' pattern fills a set; a gear into its fitting while the Add-on
     * tab is open (the tabs are asked first); anything else nowhere. The rest as on every machine's screen.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack tabbed = this.tabsQuickMove(index); // the tabs first: a gear into the open Add-on tab, before the stock
        if (tabbed != null) {
            return tabbed;
        }
        if (index < this.inventoryStart() || index >= this.inventoryStart() + Inventory.INVENTORY_SIZE) {
            return super.quickMoveStack(player, index);
        }
        Slot from = this.slots.get(index);
        ItemStack stack = from.getItem();
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack original = stack.copy();
        int moved = 0;
        while (!stack.isEmpty()) {
            Slot best = null;
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                Slot cell = this.slots.get(i);
                ItemStack held = cell.getItem();
                if (cell.mayPlace(stack) && (held.isEmpty() || ItemStack.isSameItemSameComponents(held, stack))
                        && held.getCount() < cell.getMaxStackSize(stack) && (best == null || held.getCount() < best.getItem().getCount())) {
                    best = cell;
                }
            }
            if (best == null) {
                break;
            }
            if (best.hasItem()) {
                best.getItem().grow(1);
                best.setChanged();
            } else {
                best.setByPlayer(stack.copyWithCount(1));
            }
            stack.shrink(1);
            moved++;
        }
        if (moved == 0) {
            return super.quickMoveStack(player, index); // nowhere: between the inventory and the hotbar
        }
        if (stack.isEmpty()) {
            from.setByPlayer(ItemStack.EMPTY);
        } else {
            from.setChanged();
        }
        return original;
    }
}
