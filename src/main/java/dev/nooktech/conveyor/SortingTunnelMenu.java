package dev.nooktech.conveyor;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecMenus;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import dev.nookworks.sorter.SorterSettings;
import dev.nookworks.sorter.SorterTags;
import dev.nookworks.sorter.SorterTier;
import dev.nookworks.sorter.TagPicker;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A Sorting Tunnel's screen: its two lists - the left one on the screen's left, the right one on its right, as the
 * tunnel puts things out looking the way it carries - ghost slots as a Nookworks sorter's filter: an item clicked in
 * registers a copy, an empty hand clears, nothing is ever moved in or out. Each holds nine, three by three - the Item
 * Sorter's filter (SortingTunnelBlockEntity#LIST says why not the Precision Sorter's eighteen). The Precision Sorting
 * Tunnel adds the Precision Sorter's Exact switch and its Tags button in a row under the lists, and the Precision
 * Sorter's own tag picker (Nookworks' TagPicker, shared so the two never drift apart): a ghost sample slot, the sample's
 * mod and its tags to tick, and a Register button for each list - the left first, as the screen shows them - which puts
 * a mod or tag entry in it for each one ticked. Shift-clicked from the inventory, an item is registered in the right
 * list, or the left with the right full - unless either has it already; with the picker open, it is the sample.
 * <p>
 * On its right edge Nookworks' machine tabs: Settings, its redstone mode in it - nothing for a Liquid or Add-on tab. An
 * item dragged from JEI's list onto an entry sets it as a click with it would, and onto the picker's sample while it is
 * open makes it the sample ({@link #setGhost}).
 */
public class SortingTunnelMenu extends AbstractContainerMenu implements TabbedMenu, dev.nooktech.GhostSlots {
    public static final int BUTTON_REDSTONE = 0;
    public static final int BUTTON_EXACT = 1;
    /** Its lists' Exclude switches, the left's and the right's (both tunnels). */
    public static final int BUTTON_EXCLUDE_LEFT = 2;
    public static final int BUTTON_EXCLUDE_RIGHT = 3;
    /** The tag picker's first button id, clear of the tabs' 20-39 and the add-on's 100-119 (TagPicker's ids follow it). */
    public static final int BUTTON_PICKER = 200;
    /** Its buttons, as a player presses them (TagPicker's): opened, closed, Register into the left list or the right, the mod ticked, a tag. */
    public static final int BUTTON_PICKER_OPEN = BUTTON_PICKER + TagPicker.OPEN;
    public static final int BUTTON_PICKER_CLOSE = BUTTON_PICKER + TagPicker.CLOSE;
    public static final int BUTTON_REGISTER_LEFT = BUTTON_PICKER + TagPicker.REGISTER;
    public static final int BUTTON_REGISTER_RIGHT = BUTTON_PICKER + TagPicker.REGISTER + 1;
    public static final int BUTTON_CHOOSE_MOD = BUTTON_PICKER + TagPicker.MOD;
    public static final int BUTTON_CHOOSE = BUTTON_PICKER + TagPicker.TICKS;

    public static final int WIDTH = 176;
    public static final int COLUMNS = 3;
    /** The left list's first slot, and the right list's: each three columns, their frames in the bay's edges. */
    public static final int LEFT_X = 8;
    public static final int RIGHT_X = 116;
    /** The lists' first row, under their captions. */
    public static final int LIST_Y = 30;
    /** The tag picker's sample slot (the Precision Sorter's place for it). */
    public static final int SAMPLE_X = 8;
    public static final int SAMPLE_Y = 22;
    /** Where what waits at its entrance is shown: the right end of the inventory's caption row, as Nookworks' sorter shows what it holds. */
    public static final int WAITING_X = 152;

    /** Its figures: its redstone mode, its Exact switch, why its entrance is shut, whether it runs. */
    private static final int REDSTONE = 0;
    private static final int EXACT = 1;
    private static final int HOLD = 2;
    private static final int RUNNING = 3;
    /** Its Exclude switches: 1 the right list's, 2 the left's. */
    private static final int EXCLUDE = 4;
    private static final int DATA = 5;

    private final SorterTier tier;
    private final BlockPos pos;
    private final Container right;
    private final Container left;
    private final ContainerData data;
    private final @Nullable SortingTunnelBlockEntity tunnel;
    private final MenuTabs tabs = new MenuTabs(WIDTH);
    /** The tag picker: the left list, then the right, as its Register buttons stand. Opened only on the Precision tier. */
    private final TagPicker picker;

    /** Client side: its tier comes with the menu, as the screen's shape depends on it. */
    public static SortingTunnelMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        SorterTier tier = buf.readEnum(SorterTier.class);
        BlockPos pos = buf.readBlockPos();
        return new SortingTunnelMenu(containerId, inventory, tier, pos, new SimpleContainer(SortingTunnelBlockEntity.LIST),
                new SimpleContainer(SortingTunnelBlockEntity.LIST), new SimpleContainer(1), new SimpleContainerData(DATA), null);
    }

    /** The server's menu, on {@code tunnel} itself (public for the GameTests, which press its buttons as a player would). */
    public SortingTunnelMenu(int containerId, Inventory inventory, SortingTunnelBlockEntity tunnel) {
        this(containerId, inventory, tunnel.tier(), tunnel.getBlockPos(), tunnel.rightList(), tunnel.leftList(), waiting(tunnel), data(tunnel), tunnel);
    }

    private SortingTunnelMenu(int containerId, Inventory inventory, SorterTier tier, BlockPos pos, Container right, Container left,
            Container waiting, ContainerData data, @Nullable SortingTunnelBlockEntity tunnel) {
        super(TecMenus.SORTING_TUNNEL.get(), containerId);
        this.tier = tier;
        this.pos = pos;
        this.right = right;
        this.left = left;
        this.data = data;
        this.tunnel = tunnel;
        this.tabs.enable(MachineTab.SETTINGS);
        int size = SortingTunnelBlockEntity.LIST;
        this.picker = new TagPicker(BUTTON_PICKER, List.of(
                new TagPicker.Destination(left, size, () -> Component.translatable("message.nooktech.sorting_tunnel.list_full")),
                new TagPicker.Destination(right, size, () -> Component.translatable("message.nooktech.sorting_tunnel.list_full"))));
        for (int i = 0; i < size; i++) {
            this.addSlot(new Ghost(right, i, RIGHT_X + (i % COLUMNS) * 18, LIST_Y + (i / COLUMNS) * 18));
        }
        for (int i = 0; i < size; i++) {
            this.addSlot(new Ghost(left, i, LEFT_X + (i % COLUMNS) * 18, LIST_Y + (i / COLUMNS) * 18));
        }
        this.addSlot(this.picker.sampleSlot(SAMPLE_X + 1, SAMPLE_Y + 1));
        // what waits at its entrance: shown, never clicked (the screen draws it over the inventory's caption)
        this.addSlot(new Slot(waiting, 0, WAITING_X, inventoryY(tier) - 17, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPickup(Player player) {
                return false;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean isActive() {
                return false;
            }
        });
        this.addStandardInventorySlots(inventory, 8, inventoryY(tier));
        this.addDataSlots(data);
    }

    /** A list's slot: a ghost, set and cleared by clicks ({@link #clicked}), hidden while the picker covers the lists. */
    private final class Ghost extends Slot {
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

        @Override
        public boolean isActive() {
            return !SortingTunnelMenu.this.picker.open();
        }
    }

    /** What waits at its entrance, read live: a copy of one, for the screen. */
    private static Container waiting(SortingTunnelBlockEntity tunnel) {
        return new SimpleContainer(1) {
            @Override
            public ItemStack getItem(int slot) {
                return tunnel.waiting();
            }
        };
    }

    private static ContainerData data(SortingTunnelBlockEntity tunnel) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case REDSTONE -> tunnel.redstoneMode().ordinal();
                    case EXACT -> tunnel.exact() ? 1 : 0;
                    case HOLD -> tunnel.hold().ordinal();
                    case EXCLUDE -> (tunnel.excludes(true) ? 1 : 0) | (tunnel.excludes(false) ? 2 : 0);
                    default -> tunnel.running() ? 1 : 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        };
    }

    // ---- its shape ----

    /** Rows in each list: three. */
    public static int rows(SorterTier tier) {
        return SortingTunnelBlockEntity.LIST / COLUMNS;
    }

    /** The Precision's Exact switch and Tags button, in a row under the lists. */
    public static final int BUTTONS_Y = LIST_Y + 3 * 18 + 6;

    /**
     * Where the bay ends: four pixels under the lists' last row; on the Precision Sorting Tunnel under its switch's row,
     * room for its tag picker's list, its two Register buttons and Back.
     */
    public static int bayBottom(SorterTier tier) {
        return tier.configurable ? BUTTONS_Y + 18 + 4 : LIST_Y + rows(tier) * 18 + 4;
    }

    /** The status display, under the bay. */
    public static int statusY(SorterTier tier) {
        return bayBottom(tier) + 3;
    }

    /** The player's inventory, under the status display with its caption over it, as the machines' screens have it. */
    public static int inventoryY(SorterTier tier) {
        return statusY(tier) + 27;
    }

    public static int height(SorterTier tier) {
        return inventoryY(tier) + 83;
    }

    /** The first of the player's inventory's slots in the menu. */
    public int inventoryStart() {
        return 2 * SortingTunnelBlockEntity.LIST + 2;
    }

    /** The sample slot's index. */
    public int sampleSlot() {
        return 2 * SortingTunnelBlockEntity.LIST;
    }

    /** What waits at its entrance's display slot. */
    public int waitingSlot() {
        return 2 * SortingTunnelBlockEntity.LIST + 1;
    }

    // ---- read by the screen ----

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    public SorterTier tier() {
        return this.tier;
    }

    public BlockPos pos() {
        return this.pos;
    }

    public Container rightList() {
        return this.right;
    }

    public Container leftList() {
        return this.left;
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(REDSTONE));
    }

    public boolean exact() {
        return this.data.get(EXACT) != 0;
    }

    /** Whether its right list, or its left, is set to Exclude, as last sent. */
    public boolean excludes(boolean right) {
        return (this.data.get(EXCLUDE) & (right ? 1 : 2)) != 0;
    }

    public SortingTunnelBlockEntity.Hold hold() {
        SortingTunnelBlockEntity.Hold[] holds = SortingTunnelBlockEntity.Hold.values();
        return holds[Math.clamp(this.data.get(HOLD), 0, holds.length - 1)];
    }

    public boolean running() {
        return this.data.get(RUNNING) != 0;
    }

    /** What waits at its entrance, as last sent. */
    public ItemStack waiting() {
        return this.slots.get(this.waitingSlot()).getItem();
    }

    // ---- the tag picker ----

    /** Nookworks' tag picker, which the screen draws (TagPickerView) and the GameTests read. */
    public TagPicker picker() {
        return this.picker;
    }

    public boolean picking() {
        return this.picker.open();
    }

    public ItemStack sample() {
        return this.picker.sample();
    }

    /** Slots still free in {@code list}. */
    public int free(Container list) {
        int free = 0;
        for (int i = 0; i < SortingTunnelBlockEntity.LIST; i++) {
            free += list.getItem(i).isEmpty() ? 1 : 0;
        }
        return free;
    }

    /**
     * The picker's buttons, as the client applies them to its own copy as it sends them to the server; returns whether the
     * id is the picker's. The Precision Sorting Tunnel's only.
     */
    public boolean pickerButton(Player player, int id) {
        return this.tier.configurable && this.picker.button(player, id);
    }

    /**
     * An item dragged from JEI (TecNetwork.Ghost) onto a list's entry, set there as a click with it would set it, or onto
     * the picker's sample while it is open, the sample then (a copy of one, its ticks cleared; Nookworks' TagPicker).
     */
    @Override
    public boolean setGhost(int slot, ItemStack stack) {
        if (this.tier.configurable && this.picker.ghost(slot, stack)) {
            return true;
        }
        if (slot < 0 || slot >= 2 * SortingTunnelBlockEntity.LIST || stack.isEmpty() || this.picker.open()) {
            return false;
        }
        this.slots.get(slot).set(stack.copyWithCount(1));
        return true;
    }

    // ---- clicks ----

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < 2 * SortingTunnelBlockEntity.LIST) {
            if (input != ContainerInput.PICKUP || this.picker.open()) {
                return; // shift, number keys, Q, double-click: none of them register or clear an entry
            }
            ItemStack carried = this.getCarried();
            Slot slot = this.slots.get(slotIndex);
            slot.container.setItem(slot.getContainerSlot(), carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
            return;
        }
        if (this.picker.clicked(this, slotIndex, input)) {
            return; // the sample: a copy of what is carried, the item staying in hand
        }
        if (slotIndex == this.waitingSlot()) {
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /**
     * Shift-click in the player's inventory: with the picker open, the item becomes the sample; otherwise it is registered
     * in the first free slot of the right list, else of the left - unless either list has it already, as the tunnel would
     * match it (a tag or mod entry is not the item itself, as on Nookworks' sorter). Nothing is ever moved.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < this.inventoryStart()) {
            return ItemStack.EMPTY;
        }
        ItemStack tabbed = this.tabs.quickMove(this.slots.get(index), this.inventoryStart(), this::moveItemStackTo);
        if (tabbed != null) {
            return tabbed;
        }
        ItemStack stack = this.slots.get(index).getItem();
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (this.picker.quickMove(stack)) {
            return ItemStack.EMPTY;
        }
        boolean components = this.tunnel != null ? this.tunnel.exact() : this.exact();
        for (Container list : List.of(this.right, this.left)) {
            for (int i = 0; i < SortingTunnelBlockEntity.LIST; i++) {
                ItemStack registered = list.getItem(i);
                if (registered.isEmpty() || SorterTags.of(registered) != null || SorterTags.modOf(registered) != null) {
                    continue;
                }
                if (components ? ItemStack.isSameItemSameComponents(stack, registered) : ItemStack.isSameItem(stack, registered)) {
                    return ItemStack.EMPTY;
                }
            }
        }
        for (Container list : List.of(this.right, this.left)) {
            for (int i = 0; i < SortingTunnelBlockEntity.LIST; i++) {
                if (list.getItem(i).isEmpty()) {
                    list.setItem(i, stack.copyWithCount(1));
                    return ItemStack.EMPTY;
                }
            }
        }
        if (!player.level().isClientSide()) {
            player.sendOverlayMessage(Component.translatable("message.nooktech.sorting_tunnel.list_full"));
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id) || this.pickerButton(player, id)) {
            return true;
        }
        if (this.tunnel == null) {
            return false;
        }
        if (id == BUTTON_REDSTONE) {
            this.tunnel.setRedstoneMode(this.tunnel.redstoneMode().next());
            return true;
        }
        if (id == BUTTON_EXACT && this.tier.configurable) {
            this.tunnel.toggleExact();
            return true;
        }
        if (id == BUTTON_EXCLUDE_LEFT || id == BUTTON_EXCLUDE_RIGHT) {
            this.tunnel.toggleExclude(id == BUTTON_EXCLUDE_RIGHT);
            return true;
        }
        return false;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.tabs.removed(player);
    }

    /**
     * On the server, the tunnel the screen was opened on, still there and in reach: one broken, or broken and set down
     * again, closes the screen, as Nookworks' sorter's does.
     */
    @Override
    public boolean stillValid(Player player) {
        if (this.tunnel != null) {
            return player.level().getBlockEntity(this.pos) == this.tunnel && Container.stillValidBlockEntity(this.tunnel, player);
        }
        return player.distanceToSqr(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5) <= 64.0;
    }

    /** The settings it follows for an entry's look in the screen (its Exact switch, as sent). */
    public SorterSettings shownSettings() {
        SorterSettings shown = new SorterSettings();
        if (this.exact()) {
            shown.toggle(SorterSettings.MATCH_COMPONENTS);
        }
        return shown;
    }
}
