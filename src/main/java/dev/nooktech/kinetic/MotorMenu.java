package dev.nooktech.kinetic;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecStartupConfig;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.upgrade.UpgradeContainer;
import dev.nooktech.upgrade.UpgradeSlot;
import dev.nooktech.upgrade.Upgrades;
import dev.nooktech.mixin.MachineBlockEntityAccess;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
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
 * The screen the add-on gives a Nookworks Motor (it has none of its own): the way it is set to turn
 * ({@link MotorDrive.Turn}: auto, forward, reverse), with what it turns now: its way, its speed, and whether it stands
 * stalled against another Motor or shares a run's load with others; its store of power. On its right edge Nookworks'
 * machine tabs, as every machine screen has them since its next version: Settings with its redstone mode (Nookworks' own
 * setting, saved as its machines save it), and - with machine upgrades on - Add-on with its speed gear's fitting (still
 * the menu's first slot, shown and shift-clicked into only while the tab is open).
 */
public class MotorMenu extends AbstractContainerMenu implements TabbedMenu {
    public static final int BUTTON_TURN = 0;
    public static final int BUTTON_REDSTONE = 1;
    public static final int WIDTH = 176;
    /** The bay deep enough for the button and its two lines under it, the second clear of the bay's rim by two pixels. */
    public static final int BAY_BOTTOM = 64;
    public static final int STATUS_Y = 67;
    public static final int INVENTORY_Y = 94;
    public static final int HEIGHT = INVENTORY_Y + 83;
    /**
     * Its figures, by slot: its setting, the way and speed it turns, its status, stalled, how many share its run; its
     * redstone mode, its power and its store's size (a Motor holds 10,000 FE, which a synced short carries whole),
     * whether it turns now, and whether a Hand Quern at its side is why it turns nothing.
     */
    private static final int REDSTONE = 6;
    private static final int ENERGY = 7;
    private static final int CAPACITY = 8;
    private static final int TURNING = 9;
    private static final int QUERN = 10;
    private static final int DATA = 11;

    private final @Nullable MotorBlockEntity motor;
    private final ContainerData data;
    private final boolean geared;
    private final MenuTabs tabs = new MenuTabs(WIDTH);

    public static MotorMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        boolean geared = buf.readBoolean();
        return new MotorMenu(containerId, inventory, null, new SimpleContainer(1), new SimpleContainerData(DATA), geared);
    }

    /** The server's menu, on {@code motor} itself (public for the GameTests, which press its buttons as a player would). */
    public MotorMenu(int containerId, Inventory inventory, MotorBlockEntity motor) {
        this(containerId, inventory, motor, new UpgradeContainer(motor), new ContainerData() {
            @Override
            public int get(int index) {
                Kinetics.Net net = motor.getLevel() instanceof ServerLevel level ? Kinetics.netFor(level, motor) : null;
                return switch (index) {
                    case 0 -> Motors.turn(motor).ordinal();
                    case 1 -> Motors.drawnSense(motor);
                    case 2 -> Motors.speed(motor);
                    case 3 -> ((MachineBlockEntityAccess) motor).nooktech$status().ordinal();
                    case 4 -> net != null && net.jammed() ? 1 : 0;
                    case 5 -> net == null || !net.drivesRun() ? 1 : net.motors();
                    case REDSTONE -> motor.redstoneMode().ordinal();
                    case ENERGY -> Math.min(motor.energyStored(), Short.MAX_VALUE);
                    case CAPACITY -> Math.min(motor.guiEnergyCapacity(), Short.MAX_VALUE);
                    case QUERN -> KineticHooks.quernFromSide(motor) ? 1 : 0;
                    default -> KineticHooks.turning(motor) ? 1 : 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        }, TecStartupConfig.machineUpgrades());
    }

    private MotorMenu(int containerId, Inventory inventory, @Nullable MotorBlockEntity motor, Container gear, ContainerData data, boolean geared) {
        super(TecMenus.MOTOR.get(), containerId);
        this.motor = motor;
        this.data = data;
        this.geared = geared;
        this.tabs.enable(MachineTab.SETTINGS);
        if (geared) {
            int[] spot = this.tabs.nextAddonSpot();
            this.addSlot(this.tabs.add(new UpgradeSlot(this.tabs, gear, Upgrades.Kind.GEAR, spot[0], spot[1], motor == null ? null : inventory.player)));
        }
        this.addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        this.addDataSlots(data);
    }

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    /** Whether it has a gear fitting (machine upgrades on, as the server has them). */
    public boolean geared() {
        return this.geared;
    }

    public MotorDrive.Turn turn() {
        MotorDrive.Turn[] turns = MotorDrive.Turn.values();
        return turns[Math.clamp(this.data.get(0), 0, turns.length - 1)];
    }

    /** +1 turning forward (clockwise seen from its shaft's end), -1 reversed. */
    public int sense() {
        return this.data.get(1) < 0 ? -1 : 1;
    }

    public int speed() {
        return Math.max(1, this.data.get(2));
    }

    public MachineStatus status() {
        MachineStatus[] statuses = MachineStatus.values();
        return statuses[Math.clamp(this.data.get(3), 0, statuses.length - 1)];
    }

    /** Whether it stands stalled against another Motor through what they both turn. */
    public boolean jammed() {
        return this.data.get(4) != 0;
    }

    /** How many Motors share the run it turns (1 for it alone). */
    public int sharing() {
        return Math.max(1, this.data.get(5));
    }

    /** Its redstone mode, as its corner button shows it. */
    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(REDSTONE));
    }

    /** The power in its store, and how much the store holds. */
    public int energy() {
        return this.data.get(ENERGY);
    }

    public int energyCapacity() {
        return this.data.get(CAPACITY);
    }

    /**
     * Whether it turns now (KineticHooks#turning): powered, let by redstone and not stalled. Its screen's line under the
     * button gives its way and speed while it does, and says it stands while it does not.
     */
    public boolean turning() {
        return this.data.get(TURNING) != 0;
    }

    /** Whether it turns nothing because a Hand Quern stands at its side ({@link KineticHooks#quernFromSide}). */
    public boolean quernFromSide() {
        return this.data.get(QUERN) != 0;
    }

    /** The gear in its fitting, as the client sees it (empty without one). */
    public ItemStack gear() {
        return this.geared ? this.slots.get(0).getItem() : ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id)) {
            return true;
        }
        if (id == BUTTON_TURN && this.motor != null) {
            Motors.setTurn(this.motor, Motors.turn(this.motor).next());
            return true;
        }
        if (id == BUTTON_REDSTONE && this.motor != null) {
            this.motor.setRedstoneMode(this.motor.redstoneMode().next());
            return true;
        }
        return false;
    }

    /**
     * A shift-click as the tabs see it first (Nookworks' MenuTabs#quickMove): out of the fitting to the inventory; from
     * the inventory a single gear into it while the Add-on tab is open and the fitting empty, nothing more moved.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        int start = this.geared ? 1 : 0;
        ItemStack tabbed = this.tabs.quickMove(slot, start, this::moveItemStackTo);
        if (tabbed != null) {
            return tabbed;
        }
        ItemStack stack = slot.getItem();
        if (this.geared && this.tabs.isOpen(MachineTab.ADDON) && this.slots.get(0).mayPlace(stack)) {
            return ItemStack.EMPTY; // a gear it takes, the fitting full: left where it is
        }
        // what it does not take goes between the inventory and the hotbar, as at vanilla's furnace (the user, 2026-11-06:
        // 「ぜひバニラと合わせて」)
        ItemStack original = stack.copy();
        int hotbar = start + Inventory.INVENTORY_SIZE - Inventory.SELECTION_SIZE;
        if (!(index < hotbar ? this.moveItemStackTo(stack, hotbar, start + Inventory.INVENTORY_SIZE, false)
                : this.moveItemStackTo(stack, start, hotbar, false))) {
            return ItemStack.EMPTY;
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
        return this.motor == null || Container.stillValidBlockEntity(this.motor, player);
    }
}
