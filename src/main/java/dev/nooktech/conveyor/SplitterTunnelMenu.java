package dev.nooktech.conveyor;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecMenus;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import dev.nookworks.sorter.SorterTier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * A Splitter Tunnel's screen: three upright sliders, left, straight on and right, their shares in percent always making
 * 100, a lock under each (the user's drawing, 2026-11-25), and what waits at its entrance at the right of the
 * inventory's caption, as the Sorting Tunnel's. On its right edge Nookworks' Settings tab: its redstone mode, and on the
 * Precision Splitter Tunnel how it deals (at random or in turn) and how many go one way at a time (1 to 64).
 * <p>
 * Its buttons: the redstone mode; a share set ({@link #BUTTON_SHARE} + way x 128 + percent); a lock pressed
 * ({@link #BUTTON_LOCK} + way); dealing at random or in turn ({@link #BUTTON_IN_TURN} + 0 or 1); a run's length
 * ({@link #BUTTON_BATCH} + 1 to 64); the shares split evenly ({@link #BUTTON_EVEN}: SplitterTunnelBlockEntity#even).
 */
public class SplitterTunnelMenu extends AbstractContainerMenu implements TabbedMenu {
    public static final int BUTTON_REDSTONE = 0;
    public static final int BUTTON_SHARE = 1000;
    public static final int BUTTON_LOCK = 2000;
    public static final int BUTTON_IN_TURN = 3000;
    public static final int BUTTON_BATCH = 4000;
    public static final int BUTTON_EVEN = 5000;
    /** The even split's button: at the right of the locks' row, the size of a lock. */
    public static final int EVEN_X = 152;

    public static final int WIDTH = 176;
    /** The three sliders' middles across the panel: left, straight on, right. */
    public static final int[] COLUMN_X = {40, 88, 136};
    /** A share's figure over its slider; the slider's track, top (100 %) to foot (0 %); the lock under it. */
    public static final int LABEL_Y = 20;
    public static final int TRACK_TOP = 33;
    public static final int TRACK_BOTTOM = 77;
    public static final int LOCK_Y = 81;
    public static final int LOCK_SIZE = 14;
    public static final int BAY_BOTTOM = LOCK_Y + LOCK_SIZE + 4;
    public static final int STATUS_Y = BAY_BOTTOM + 3;
    public static final int INVENTORY_Y = STATUS_Y + 27;
    public static final int HEIGHT = INVENTORY_Y + 83;
    public static final int WAITING_X = 152;

    private static final int SHARE = 0; // three of them
    private static final int LOCK = 3;
    private static final int IN_TURN = 4;
    private static final int BATCH = 5;
    private static final int HOLD = 6;
    private static final int RUNNING = 7;
    private static final int REDSTONE = 8;
    private static final int DATA = 9;

    private final SorterTier tier;
    private final BlockPos pos;
    private final ContainerData data;
    private final @Nullable SplitterTunnelBlockEntity tunnel;
    private final MenuTabs tabs = new MenuTabs(WIDTH);

    public static SplitterTunnelMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        SorterTier tier = buf.readEnum(SorterTier.class);
        BlockPos pos = buf.readBlockPos();
        return new SplitterTunnelMenu(containerId, inventory, tier, pos, new SimpleContainer(1), new SimpleContainerData(DATA), null);
    }

    /** The server's menu, on {@code tunnel} itself (public for the GameTests, which press its buttons as a player would). */
    public SplitterTunnelMenu(int containerId, Inventory inventory, SplitterTunnelBlockEntity tunnel) {
        this(containerId, inventory, tunnel.tier(), tunnel.getBlockPos(), waiting(tunnel), data(tunnel), tunnel);
    }

    private SplitterTunnelMenu(int containerId, Inventory inventory, SorterTier tier, BlockPos pos, Container waiting, ContainerData data,
            @Nullable SplitterTunnelBlockEntity tunnel) {
        super(TecMenus.SPLITTER_TUNNEL.get(), containerId);
        this.tier = tier;
        this.pos = pos;
        this.data = data;
        this.tunnel = tunnel;
        this.tabs.enable(MachineTab.SETTINGS);
        // what waits at its entrance: shown, never clicked
        this.addSlot(new Slot(waiting, 0, WAITING_X, INVENTORY_Y - 17, Slot.Section.CONTAINER) {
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
        this.addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        this.addDataSlots(data);
    }

    private static Container waiting(SplitterTunnelBlockEntity tunnel) {
        return new SimpleContainer(1) {
            @Override
            public ItemStack getItem(int slot) {
                return tunnel.waiting();
            }
        };
    }

    private static ContainerData data(SplitterTunnelBlockEntity tunnel) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case SHARE, SHARE + 1, SHARE + 2 -> tunnel.share(index - SHARE);
                    case LOCK -> tunnel.lock();
                    case IN_TURN -> tunnel.inTurn() ? 1 : 0;
                    case BATCH -> tunnel.batch();
                    case HOLD -> tunnel.hold().ordinal();
                    case RUNNING -> tunnel.running() ? 1 : 0;
                    default -> tunnel.redstoneMode().ordinal();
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

    public int[] shares() {
        int[] shares = {this.data.get(SHARE), this.data.get(SHARE + 1), this.data.get(SHARE + 2)};
        // before the first figures come, straight on takes all, as a tunnel set down does
        return shares[0] + shares[1] + shares[2] == 100 ? shares : new int[] {0, 100, 0};
    }

    public int lock() {
        int lock = this.data.get(LOCK);
        return lock < 0 || lock > 2 ? SplitterTunnelBlockEntity.NO_LOCK : lock;
    }

    public boolean inTurn() {
        return this.data.get(IN_TURN) != 0;
    }

    public int batch() {
        return Math.max(1, this.data.get(BATCH));
    }

    public SortingTunnelBlockEntity.Hold hold() {
        SortingTunnelBlockEntity.Hold[] holds = SortingTunnelBlockEntity.Hold.values();
        return holds[Math.clamp(this.data.get(HOLD), 0, holds.length - 1)];
    }

    public boolean running() {
        return this.data.get(RUNNING) != 0;
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(REDSTONE));
    }

    public ItemStack waiting() {
        return this.slots.get(0).getItem();
    }

    // ---- clicks ----

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        ItemStack tabbed = this.tabs.quickMove(slot, 1, this::moveItemStackTo);
        if (tabbed != null) {
            return tabbed;
        }
        if (index < 1 || !slot.hasItem()) {
            return ItemStack.EMPTY; // the stack waiting in the tunnel is shown, not taken
        }
        // between the inventory and the hotbar, as on the other screens (the user, 2026-11-06: 「ぜひバニラと合わせて」)
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int hotbar = 1 + Inventory.INVENTORY_SIZE - Inventory.SELECTION_SIZE;
        if (!(index < hotbar ? this.moveItemStackTo(stack, hotbar, 1 + Inventory.INVENTORY_SIZE, false) : this.moveItemStackTo(stack, 1, hotbar, false))) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id)) {
            return true;
        }
        if (this.tunnel == null) {
            return false;
        }
        if (id == BUTTON_REDSTONE) {
            this.tunnel.setRedstoneMode(this.tunnel.redstoneMode().next());
            return true;
        }
        if (id >= BUTTON_SHARE && id < BUTTON_SHARE + 3 * 128) {
            int way = (id - BUTTON_SHARE) / 128;
            int value = (id - BUTTON_SHARE) % 128;
            if (value <= 100) {
                this.tunnel.setShare(way, value);
                return true;
            }
            return false;
        }
        if (id == BUTTON_EVEN) {
            this.tunnel.setEven();
            return true;
        }
        if (id >= BUTTON_LOCK && id < BUTTON_LOCK + 3) {
            this.tunnel.pressLock(id - BUTTON_LOCK);
            return true;
        }
        if ((id == BUTTON_IN_TURN || id == BUTTON_IN_TURN + 1) && this.tier.configurable) {
            this.tunnel.setInTurn(id == BUTTON_IN_TURN + 1);
            return true;
        }
        if (id > BUTTON_BATCH && id <= BUTTON_BATCH + SplitterTunnelBlockEntity.MOST_BATCH && this.tier.configurable) {
            this.tunnel.setBatch(id - BUTTON_BATCH);
            return true;
        }
        return false;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.tabs.removed(player);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.tunnel != null) {
            return player.level().getBlockEntity(this.pos) == this.tunnel && Container.stillValidBlockEntity(this.tunnel, player);
        }
        return player.distanceToSqr(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5) <= 64.0;
    }
}
