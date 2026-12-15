package dev.nooktech.hopper;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecMenus;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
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

/** An intake's screen: its five buffer slots, the speed gear's fitting, its redstone mode in the Settings tab and how its line stands. */
public class IntakeMenu extends AbstractContainerMenu implements TabbedMenu {
    public static final int BUTTON_REDSTONE = 0;
    public static final int WIDTH = 176;
    public static final int BAY_TOP = 16;
    public static final int BAY_BOTTOM = 46;
    public static final int STATUS_Y = 49;
    public static final int INVENTORY_Y = 76;
    public static final int HEIGHT = INVENTORY_Y + 83;
    // under the title's middle, as vanilla's hopper has its five (r21 review, L-gui14-2: pushed left, a gap before the gear)
    public static final int BUFFER_X = 44;
    public static final int SLOT_Y = 23;
    public static final int GEAR_X = 148;

    private final @Nullable LongHopperIntakeBlockEntity intake;
    private final ContainerData data;
    /** Nookworks' machine tabs: Settings, its redstone mode in it. */
    private final MenuTabs tabs = new MenuTabs(WIDTH);

    public static IntakeMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new IntakeMenu(containerId, inventory, null, new SimpleContainer(LongHopperIntakeBlockEntity.BUFFER), new SimpleContainer(1),
                new SimpleContainerData(4));
    }

    IntakeMenu(int containerId, Inventory inventory, LongHopperIntakeBlockEntity intake) {
        this(containerId, inventory, intake, intake, intake.gearSlot(), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> intake.status().ordinal();
                    case 1 -> intake.outlets();
                    case 2 -> intake.inTransit();
                    default -> intake.redstoneMode().ordinal();
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 4;
            }
        });
    }

    private IntakeMenu(int containerId, Inventory inventory, @Nullable LongHopperIntakeBlockEntity intake, Container buffer,
            Container gear, ContainerData data) {
        super(TecMenus.INTAKE.get(), containerId);
        this.intake = intake;
        this.data = data;
        for (int i = 0; i < LongHopperIntakeBlockEntity.BUFFER; i++) {
            this.addSlot(new Slot(buffer, i, BUFFER_X + i * 18, SLOT_Y, Slot.Section.CONTAINER));
        }
        this.addSlot(new Slot(gear, 0, GEAR_X, SLOT_Y, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SpeedGear.of(stack) != null;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                TecTriggers.fitted(inventory.player, this.getItem(), intake);
            }
        });
        this.addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        this.addDataSlots(data);
        this.tabs.enable(MachineTab.SETTINGS);
    }

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    public HopperStatus status() {
        return HopperStatus.byId(this.data.get(0));
    }

    public int outlets() {
        return this.data.get(1);
    }

    public int inTransit() {
        return this.data.get(2);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(3));
    }

    /** The speed gear in its fitting, as the client sees it. */
    public ItemStack gear() {
        return this.slots.get(LongHopperIntakeBlockEntity.BUFFER).getItem();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id)) {
            return true;
        }
        if (id == BUTTON_REDSTONE && this.intake != null) {
            this.intake.setRedstoneMode(this.intake.redstoneMode().next());
            return true;
        }
        return false;
    }

    /**
     * A shift-click out of the intake goes to the inventory; one from the inventory fits a single speed gear while the
     * fitting is empty and then returns nothing moved, as the machines' fittings do (MachineMenuMixin): vanilla's
     * shift-click goes on calling while the stack clicked is still there, and the rest of the gears went into the buffer,
     * to be sent down the line. Anything else goes into the buffer.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int own = LongHopperIntakeBlockEntity.BUFFER + 1;
        if (index < own) {
            if (!this.moveItemStackTo(stack, own, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            Slot gear = this.slots.get(LongHopperIntakeBlockEntity.BUFFER);
            if (!gear.hasItem() && gear.mayPlace(stack)) {
                gear.setByPlayer(stack.split(1));
                if (stack.isEmpty()) {
                    slot.setByPlayer(ItemStack.EMPTY);
                } else {
                    slot.setChanged();
                }
                return ItemStack.EMPTY;
            }
            if (!this.moveItemStackTo(stack, 0, LongHopperIntakeBlockEntity.BUFFER, false)) {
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
        return this.intake == null || Container.stillValidBlockEntity(this.intake, player);
    }
}
