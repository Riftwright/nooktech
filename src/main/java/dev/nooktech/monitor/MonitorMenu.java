package dev.nooktech.monitor;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecMenus;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Monitor Controller's screen: its nine photo places in a row, the player's inventory, its eight stock items (ghost
 * slots, as Nookworks' Sorter's filter is: an item clicked onto one sets a copy of one, the item staying in hand; a right
 * click with an empty hand clears it; nothing is ever moved into or out of them), and the controller's figures sent as
 * data (its power, its screen's size, what it is doing, the photo up now). Its settings are sent as the screen opens and
 * come back whole, as the player changes them, in a packet of their own (MonitorNetwork); the redstone mode is a button
 * press, in the Settings tab. The photo places are shown only on the photo page, the stock items only on the stock page, the inventory on
 * either ({@link #photosShown}, {@link #stockShown}, the client's alone).
 */
public class MonitorMenu extends AbstractContainerMenu implements dev.nooktech.GhostSlots, TabbedMenu {
    public static final int BUTTON_REDSTONE = 0;
    /** The panel's width. */
    public static final int PANEL_W = 176;
    /** The photo places' row: under the page buttons, in the inventory's columns. */
    public static final int SLOT_X = 8;
    public static final int SLOT_Y = 110;
    /** The inventory, low enough for the photo page's row over it and high enough that the screen fits 240 (MonitorScreen). */
    public static final int INVENTORY_Y = 154;

    private static final int ENERGY = 0;
    private static final int CAPACITY = 2;
    private static final int RATE = 4;
    private static final int WIDTH = 5;
    private static final int HEIGHT = 6;
    private static final int STATE = 7;
    private static final int REDSTONE = 8;
    private static final int SLIDE_SLOT = 9;
    private static final int DATA_COUNT = 10;

    /** The first stock ghost slot: after the photo places and the inventory. */
    public static final int STOCK_SLOT = MonitorControllerBlockEntity.SLOTS + 36;

    private final ContainerData data;
    /** Nookworks' machine tabs: Settings, its redstone mode in it. */
    private final MenuTabs tabs = new MenuTabs(PANEL_W);
    private final @Nullable MonitorControllerBlockEntity controller;
    private final BlockPos pos;
    private MonitorSettings settings;
    /** On the client, whether the photo page is open: the photo places and the inventory shown and in use. */
    public boolean photosShown = true;
    /** On the client, whether the camera's photos are listed over the inventory (the photo page's camera button). */
    public boolean cameraShown;
    /** On the client, whether the stock page is open: the stock items and the inventory shown and in use. */
    public boolean stockShown;

    /** The server's menu on {@code controller}, as {@link #open} opens it. Public for tests. */
    public static MonitorMenu server(int containerId, Inventory inventory, MonitorControllerBlockEntity controller) {
        return new MonitorMenu(containerId, inventory, controller, controller.stockSlots(), data(controller), controller, controller.getBlockPos(),
                controller.settings());
    }

    /** Opens the screen of {@code controller} for {@code player}. */
    public static void open(Player player, MonitorControllerBlockEntity controller) {
        Component title = controller.getName();
        BlockPos pos = controller.getBlockPos();
        MonitorSettings settings = controller.settings();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, controller), title), buf -> {
                    buf.writeBlockPos(pos);
                    MonitorSettings.STREAM_CODEC.encode(buf, settings);
                });
    }

    public static MonitorMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        MonitorSettings settings = MonitorSettings.STREAM_CODEC.decode(buf);
        Container slots = new SimpleContainer(MonitorControllerBlockEntity.SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return MonitorControllerBlockEntity.photoOf(stack) > 0;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
        return new MonitorMenu(containerId, inventory, slots, new SimpleContainer(MonitorSettings.STOCK_LINES), new SimpleContainerData(DATA_COUNT),
                null, pos, settings);
    }

    private MonitorMenu(int containerId, Inventory inventory, Container slots, Container stock, ContainerData data,
            @Nullable MonitorControllerBlockEntity controller, BlockPos pos, MonitorSettings settings) {
        super(TecMenus.MONITOR_CONTROLLER.get(), containerId);
        this.data = data;
        this.controller = controller;
        this.pos = pos;
        this.settings = settings;
        this.tabs.enable(MachineTab.SETTINGS);
        for (int i = 0; i < MonitorControllerBlockEntity.SLOTS; i++) {
            this.addSlot(new Slot(slots, i, SLOT_X + i * 18, SLOT_Y, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return MonitorControllerBlockEntity.photoOf(stack) > 0 && !MonitorControllerBlockEntity.isScreenCopy(stack);
                }

                /** A camera photo's screen copy is never taken into a hand: clicked, it is taken off the screen (#clicked). */
                @Override
                public boolean mayPickup(Player player) {
                    return !MonitorControllerBlockEntity.isScreenCopy(this.getItem());
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean isActive() {
                    return MonitorMenu.this.photosShown;
                }
            });
        }
        // the player's inventory, as a menu's always is (its 27, then its hotbar), put away with the photo places
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(this.inventorySlot(inventory, column + row * 9 + 9, 8 + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(this.inventorySlot(inventory, column, 8 + column * 18, INVENTORY_Y + 58));
        }
        // the stock page's items, in the photo places' row: ghosts, shown only on that page
        for (int i = 0; i < MonitorSettings.STOCK_LINES; i++) {
            this.addSlot(new Slot(stock, i, SLOT_X + i * 18, SLOT_Y, Slot.Section.CONTAINER) {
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
                    return MonitorMenu.this.stockShown;
                }
            });
        }
        this.addDataSlots(data);
    }

    private Slot inventorySlot(Inventory inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y, index < 9 ? Slot.Section.HOTBAR : Slot.Section.INVENTORY) {
            @Override
            public boolean isActive() {
                return MonitorMenu.this.photosShown && !MonitorMenu.this.cameraShown || MonitorMenu.this.stockShown;
            }
        };
    }

    /** Stock line {@code line}'s item, empty for none. */
    public ItemStack stockItem(int line) {
        return this.slots.get(STOCK_SLOT + line).getItem();
    }

    /** The controller's figures, read live as the menu syncs; FE in two halves each, so a full store gets across. */
    private static ContainerData data(MonitorControllerBlockEntity controller) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case ENERGY -> controller.energyStored() & 0xFFFF;
                    case ENERGY + 1 -> controller.energyStored() >>> 16;
                    case CAPACITY -> MonitorControllerBlockEntity.CAPACITY & 0xFFFF;
                    case CAPACITY + 1 -> MonitorControllerBlockEntity.CAPACITY >>> 16;
                    case RATE -> MonitorControllerBlockEntity.cost(controller.rect().panels());
                    case WIDTH -> controller.rect().width();
                    case HEIGHT -> controller.rect().height();
                    case STATE -> controller.state().ordinal();
                    case REDSTONE -> controller.redstoneMode().ordinal();
                    case SLIDE_SLOT -> controller.currentSlot() + 1;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    private int wide(int index) {
        return (this.data.get(index) & 0xFFFF) | (this.data.get(index + 1) & 0xFFFF) << 16;
    }

    public int energy() {
        return this.wide(ENERGY);
    }

    public int energyCapacity() {
        return this.wide(CAPACITY);
    }

    /** What its screen draws (or would) a tick. */
    public int rate() {
        return this.data.get(RATE);
    }

    public MonitorLayout.Rect rect() {
        return new MonitorLayout.Rect(this.data.get(WIDTH), this.data.get(HEIGHT));
    }

    public MonitorControllerBlockEntity.State state() {
        return MonitorControllerBlockEntity.State.byId(this.data.get(STATE));
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(REDSTONE));
    }

    /** The slot of the photo up now, or -1 for none. */
    public int slideSlot() {
        return this.data.get(SLIDE_SLOT) - 1;
    }

    public BlockPos pos() {
        return this.pos;
    }

    public MonitorSettings settings() {
        return this.settings;
    }

    /** On the client, the settings as the player has just set them, shown at once (and sent: MonitorNetwork). */
    public void setSettingsLocally(MonitorSettings settings) {
        this.settings = settings.sanitized();
    }

    /** On the server, the settings a player sent from this screen: given to the controller. */
    public void apply(MonitorSettings settings) {
        this.settings = settings.sanitized();
        if (this.controller != null) {
            this.controller.setSettings(this.settings);
        }
    }

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id)) {
            return true;
        }
        if (id == BUTTON_REDSTONE && this.controller != null) {
            this.controller.setRedstoneMode(this.controller.redstoneMode().next());
            return true;
        }
        if (id >= BUTTON_CAMERA && id < BUTTON_CAMERA + MonitorControllerBlockEntity.CAMERA_SHOWN && this.controller != null
                && player instanceof ServerPlayer server) {
            List<Integer> photos = MonitorControllerBlockEntity.cameraPhotos(player);
            return id - BUTTON_CAMERA < photos.size() && this.controller.takeFromCamera(server, photos.get(id - BUTTON_CAMERA));
        }
        if (id >= BUTTON_CLEAR_STOCK && id < BUTTON_CLEAR_STOCK + MonitorSettings.STOCK_LINES && this.controller != null) {
            this.controller.setStockItem(id - BUTTON_CLEAR_STOCK, ItemStack.EMPTY);
            return true;
        }
        return false;
    }

    /**
     * A plain click on a stock item's slot with something in hand sets it to a copy of one of that, a right click with an
     * empty hand clears it, on both sides alike (a left click with an empty hand only chooses the line, on the screen);
     * any other click on it does nothing.
     */
    @Override
    public void clicked(int slotIndex, int button, net.minecraft.world.inventory.ContainerInput input, Player player) {
        if (slotIndex >= STOCK_SLOT && slotIndex < STOCK_SLOT + MonitorSettings.STOCK_LINES) {
            if (input == net.minecraft.world.inventory.ContainerInput.PICKUP) {
                ItemStack carried = this.getCarried();
                if (!carried.isEmpty()) {
                    this.slots.get(slotIndex).set(dev.nooktech.GhostSlots.of(carried, player.level().registryAccess()));
                } else if (button == 1) {
                    this.slots.get(slotIndex).set(ItemStack.EMPTY);
                }
            }
            return;
        }
        // a camera photo on the screen: a plain click takes it off (there is no print to hand back); nothing else moves it
        if (slotIndex >= 0 && slotIndex < MonitorControllerBlockEntity.SLOTS && MonitorControllerBlockEntity.isScreenCopy(this.slots.get(slotIndex).getItem())) {
            if (input == net.minecraft.world.inventory.ContainerInput.PICKUP) {
                this.slots.get(slotIndex).set(ItemStack.EMPTY);
            }
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /** An item dragged from JEI onto a stock line's slot (TecNetwork.Ghost) sets that line, as a click with it in hand does. */
    @Override
    public boolean setGhost(int slot, ItemStack stack) {
        if (slot < STOCK_SLOT || slot >= STOCK_SLOT + MonitorSettings.STOCK_LINES || stack.isEmpty()) {
            return false;
        }
        this.slots.get(slot).set(stack.copyWithCount(1));
        return true;
    }

    /** Clears stock line {@code line}'s item (the screen's clear button, through a menu button). */
    public static final int BUTTON_CLEAR_STOCK = 10;
    /** Puts the {@code n}th of the photos in the player's cameras on the screen (MonitorControllerBlockEntity#cameraPhotos). */
    public static final int BUTTON_CAMERA = 100;

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || index >= STOCK_SLOT) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int photos = MonitorControllerBlockEntity.SLOTS;
        // on the stock page, a stack shift-clicked in the inventory is set as the first stock line with nothing in it
        // the controller's page, not the one this screen was opened on: another player may have turned it since (the
        // review of 2026-12-05)
        MonitorSettings now = this.controller != null ? this.controller.settings() : this.settings;
        if (index >= photos && now.mode() == MonitorSettings.STOCK) {
            for (int i = 0; i < MonitorSettings.STOCK_LINES; i++) {
                Slot line = this.slots.get(STOCK_SLOT + i);
                if (!line.hasItem()) {
                    line.set(dev.nooktech.GhostSlots.of(stack, player.level().registryAccess()));
                    break;
                }
            }
            return ItemStack.EMPTY;
        }
        if (index < photos) {
            if (!this.moveItemStackTo(stack, photos, STOCK_SLOT, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (MonitorControllerBlockEntity.photoOf(stack) <= 0) {
                // no photo: between the inventory and the hotbar, as at vanilla's furnace (the user, 2026-11-06: 「ぜひバニラと合わせて」)
                int hotbar = photos + Inventory.INVENTORY_SIZE - Inventory.SELECTION_SIZE;
                if (!(index < hotbar ? this.moveItemStackTo(stack, hotbar, STOCK_SLOT, false) : this.moveItemStackTo(stack, photos, hotbar, false))) {
                    return ItemStack.EMPTY;
                }
                if (stack.isEmpty()) {
                    slot.setByPlayer(ItemStack.EMPTY);
                } else {
                    slot.setChanged();
                }
                return original;
            }
            boolean moved = false;
            for (int i = 0; i < photos && !stack.isEmpty(); i++) {
                Slot target = this.slots.get(i);
                if (!target.hasItem()) {
                    target.setByPlayer(stack.split(1));
                    moved = true;
                }
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.controller == null || Container.stillValidBlockEntity(this.controller, player);
    }
}
