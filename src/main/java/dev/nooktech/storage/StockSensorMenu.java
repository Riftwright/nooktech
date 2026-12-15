package dev.nooktech.storage;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
 * A Stock Sensor's screen: its item, a ghost slot as Nookworks' Sorter's filter is (an item clicked onto it sets a copy of
 * one, the item staying in hand; an empty hand clears it), the player's inventory to pick it from, and the sensor's
 * figures as data - how many its network holds, its count, its mode, the signal it gives, the containers it counts in and
 * how it stands. The count comes back typed, in a packet of its own (StoragePayloads.SensorCount); the mode and what
 * counts as its item (StockMatch) are buttons.
 */
public class StockSensorMenu extends AbstractContainerMenu implements dev.nooktech.GhostSlots {
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_MATCH = 1;
    public static final int FILTER_X = 12;
    public static final int FILTER_Y = 24;
    public static final int INVENTORY_Y = 115;

    private static final int HELD = 0;      // two halves
    private static final int COUNT = 2;     // two halves
    private static final int MODE = 4;
    private static final int SIGNAL = 5;
    private static final int CONTAINERS = 6;
    private static final int STATE = 7;
    private static final int MATCH = 8;
    private static final int DATA_COUNT = 9;

    private final @Nullable StockSensorBlockEntity sensor;
    private final BlockPos pos;
    private final ContainerData data;

    public static StockSensorMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new StockSensorMenu(containerId, inventory, new SimpleContainer(1), new SimpleContainerData(DATA_COUNT), null, buf.readBlockPos());
    }

    public StockSensorMenu(int containerId, Inventory inventory, StockSensorBlockEntity sensor) {
        this(containerId, inventory, sensor.filterSlot(), data(sensor), sensor, sensor.getBlockPos());
    }

    private StockSensorMenu(int containerId, Inventory inventory, Container filter, ContainerData data, @Nullable StockSensorBlockEntity sensor,
            BlockPos pos) {
        super(TecMenus.STOCK_SENSOR.get(), containerId);
        this.sensor = sensor;
        this.pos = pos;
        this.data = data;
        this.addSlot(new Slot(filter, 0, FILTER_X, FILTER_Y, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPickup(Player player) {
                return false;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, INVENTORY_Y + row * 18, Slot.Section.INVENTORY));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, 8 + column * 18, INVENTORY_Y + 58, Slot.Section.HOTBAR));
        }
        this.addDataSlots(data);
    }

    /** The sensor's figures, read live as the menu syncs; the long ones in 16-bit halves, as a menu's data goes across. */
    private static ContainerData data(StockSensorBlockEntity sensor) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                long held = Math.min(sensor.held(), 0xFFFF_FFFFL);
                return switch (index) {
                    case HELD -> (int) (held & 0xFFFF);
                    case HELD + 1 -> (int) (held >>> 16);
                    case COUNT -> sensor.count() & 0xFFFF;
                    case COUNT + 1 -> sensor.count() >>> 16;
                    case MODE -> sensor.mode().ordinal();
                    case SIGNAL -> sensor.signal();
                    case CONTAINERS -> sensor.containers();
                    case STATE -> sensor.state().ordinal();
                    case MATCH -> sensor.match().id();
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

    private long wide(int index) {
        return (this.data.get(index) & 0xFFFFL) | (this.data.get(index + 1) & 0xFFFFL) << 16;
    }

    public long held() {
        return this.wide(HELD);
    }

    public int count() {
        return (int) this.wide(COUNT);
    }

    public StockSensorBlockEntity.Mode mode() {
        return StockSensorBlockEntity.Mode.byId(this.data.get(MODE));
    }

    public int signal() {
        return this.data.get(SIGNAL);
    }

    public StockMatch match() {
        return StockMatch.byId(this.data.get(MATCH));
    }

    public int containers() {
        return this.data.get(CONTAINERS);
    }

    public StockSensorBlockEntity.State state() {
        return StockSensorBlockEntity.State.byId(this.data.get(STATE));
    }

    public ItemStack filter() {
        return this.slots.get(0).getItem();
    }

    public BlockPos pos() {
        return this.pos;
    }

    /** On the server, the count a player typed on this screen. */
    public void setCount(int count) {
        if (this.sensor != null) {
            this.sensor.setCount(count);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_MODE && this.sensor != null) {
            this.sensor.setMode(this.sensor.mode() == StockSensorBlockEntity.Mode.BELOW ? StockSensorBlockEntity.Mode.PROPORTION
                    : StockSensorBlockEntity.Mode.BELOW);
            return true;
        }
        if (id == BUTTON_MATCH && this.sensor != null) {
            this.sensor.setMatch(this.sensor.match().next());
            return true;
        }
        return false;
    }

    /**
     * A plain click on its item's slot sets it to a copy of one of what is held, or clears it with an empty hand, on both
     * sides alike; any other click on it does nothing, as on Nookworks' Sorter.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex == 0) {
            if (input == ContainerInput.PICKUP) {
                ItemStack carried = this.getCarried();
                this.slots.get(0).set(dev.nooktech.GhostSlots.of(carried, player.level().registryAccess()));
            }
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /** An item dragged from JEI onto its item's slot (TecNetwork.Ghost) sets it, as a click with it in hand does. */
    @Override
    public boolean setGhost(int slot, ItemStack stack) {
        if (slot != 0 || stack.isEmpty()) {
            return false;
        }
        this.slots.get(0).set(stack.copyWithCount(1));
        return true;
    }

    /** A shift-click on a stack in the inventory sets the item to it; nothing is ever moved. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index > 0 && index < this.slots.size() && this.slots.get(index).hasItem()) {
            this.slots.get(0).set(dev.nooktech.GhostSlots.of(this.slots.get(index).getItem(), player.level().registryAccess()));
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.sensor == null || Container.stillValidBlockEntity(this.sensor, player);
    }
}
