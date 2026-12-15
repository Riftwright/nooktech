package dev.nooktech.machine;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.LiquidTab;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabSlot;
import dev.nookworks.menu.tab.TabbedMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.Nameable;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The screen of every machine of the add-on, built from its {@link TecLayout} as Nookworks' MachineMenu is from its own:
 * the layout's slots, the player's inventory, and the machine's numbers sent as data (each number in two halves, so
 * a battery's billion FE gets across). A heat machine's power setting is set by the buttons Nookworks' heat machines'
 * sliders send with the add-on ({@link UpgradeMenu#POWER_BUTTON} + step).
 * <p>
 * Its screen has Nookworks' machine tabs on its right edge (the user's design of 2026-11-08; dev.nookworks.menu.tab, the
 * same classes as Nookworks' own screens, so both mods' tabs look and work alike): Settings always (the redstone mode, a
 * heat machine's power), Liquid where the machine has tanks ({@link TecTanks}: a bucket or bottle filled or poured by
 * hand), Add-on where a part is fitted ({@link TecLayout.Spot#addon}: a speed gear, the Dye Works' copper). A part's slot
 * is still slot {@code i} of the machine's container, as every slot of the layout is - only where it shows moved - so
 * what an old world's machine holds there stays where it was. Menu ids 20-39 are the tabs'.
 */
public class TecMachineMenu extends AbstractContainerMenu implements TabbedMenu {
    public static final int BUTTON_REDSTONE = 0;
    /** Every layout, by the id the server sends. */
    public static final List<TecLayout> LAYOUTS = List.of(TecLayout.ELECTRIC_SIFTER, TecLayout.BATTERY, TecLayout.FISHING_MACHINE, TecLayout.AUTO_BREWER, TecLayout.ENCHANTER, TecLayout.FEEDER,
            TecLayout.WIRE_DRAWER, TecLayout.AUTO_CRAFTER, TecLayout.CHUNK_LOADER, TecLayout.QUARRY,
            TecLayout.ENCHANTMENT_EXTRACTOR, TecLayout.BLOCK_BREAKER, TecLayout.BLOCK_PLACER, TecLayout.POWER_METER,
            TecLayout.COKE_OVEN, TecLayout.BLAST_FURNACE, TecLayout.SINTER_MACHINE, TecLayout.CONVERTER, TecLayout.ARC_FURNACE,
            TecLayout.DESULFURIZER, TecLayout.TAR_STILL, TecLayout.PUMPKIN_CARVER, TecLayout.CENTRIFUGE,
            TecLayout.ROPEWAY_STATION, TecLayout.DYE_WORKS, TecLayout.BALER, TecLayout.WOODCUTTER,
            TecLayout.POWERED_SMITHING_TABLE, TecLayout.POWERED_LOOM, TecLayout.TAPE_DECK, TecLayout.LARGE_QUARRY,
            TecLayout.LIME_KILN);

    private static final int ENERGY = 0;
    private static final int CAPACITY = 1;
    private static final int RATE = 2;
    private static final int PROGRESS = 3;
    private static final int PROGRESS_MAX = 4;
    private static final int EXTRA = 5;
    private static final int TANKS = 6;
    public static final int MAX_TANKS = 4;
    private static final int WIDE = TANKS + MAX_TANKS * 2;
    private static final int STATUS = WIDE * 2;
    private static final int REDSTONE = STATUS + 1;
    private static final int KINDS = REDSTONE + 1;
    private static final int POWER = KINDS + MAX_TANKS;
    private static final int LEVEL = POWER + 1;
    private static final int DATA_COUNT = LEVEL + 1;

    private final TecLayout layout;
    private final ContainerData data;
    private final @Nullable BlockEntity machine;
    private final MenuTabs tabs = new MenuTabs(TecLayout.WIDTH);
    /** Where the machine stands: a battery's screen reads the faces it shows from the block there. */
    private final @Nullable BlockPos pos;
    /** The first of the player's inventory's slots: after the machine's, and after any of the menu's own (a pattern's ghosts). */
    private final int inventoryStart;

    /** Opens the screen of {@code machine} for {@code player}. */
    public static <T extends BlockEntity & TecMachineInfo & Nameable> void open(Player player, T machine) {
        TecLayout layout = machine.layout();
        Component title = machine.getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> new TecMachineMenu(id, inventory, layout, machine.slots(), data(machine),
                machine), title), buf -> write(buf, layout, machine.getBlockPos()));
    }

    /** What the client is sent to open the screen with: its layout, and where the machine stands ({@link #client}). */
    public static void write(RegistryFriendlyByteBuf buf, TecLayout layout, BlockPos pos) {
        buf.writeVarInt(LAYOUTS.indexOf(layout));
        buf.writeBlockPos(pos);
    }

    public static TecMachineMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        TecLayout layout = LAYOUTS.get(Math.clamp(buf.readVarInt(), 0, LAYOUTS.size() - 1));
        BlockPos pos = buf.readBlockPos();
        return new TecMachineMenu(containerId, inventory, layout, clientSlots(layout, inventory.player.level().recipeAccess()),
                new SimpleContainerData(DATA_COUNT), null, pos);
    }

    /**
     * The client's stand-in for the machine's slots, knowing each slot's rule as the machine does (SlotRules): a
     * shift-clicked gear goes into the gear's fitting and lapis under the Enchanter's item as the server will put them,
     * and the screen shows no move the next sync takes back.
     */
    public static Container clientSlots(TecLayout layout, RecipeAccess recipes) {
        return new SimpleContainer(layout.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return SlotRules.takes(layout, slot, stack, this.getItem(slot), recipes);
            }
        };
    }

    public TecMachineMenu(int containerId, Inventory inventory, TecLayout layout, Container container, ContainerData data,
            @Nullable BlockEntity machine) {
        this(containerId, inventory, layout, container, data, machine, machine == null ? null : machine.getBlockPos());
    }

    public TecMachineMenu(int containerId, Inventory inventory, TecLayout layout, Container container, ContainerData data,
            @Nullable BlockEntity machine, @Nullable BlockPos pos) {
        this(TecMenus.MACHINE.get(), containerId, inventory, layout, container, data, machine, pos, List.of());
    }

    /**
     * A machine's screen of a menu type of its own, with {@code extra} slots of the menu's own after the machine's and
     * before the player's inventory (the Auto Crafter's pattern: ghosts, never moved in or out), so the inventory stays
     * the last 36 slots, as a menu's is.
     */
    protected TecMachineMenu(MenuType<?> type, int containerId, Inventory inventory, TecLayout layout, Container container, ContainerData data,
            @Nullable BlockEntity machine, @Nullable BlockPos pos, List<Slot> extra) {
        super(type, containerId);
        this.layout = layout;
        this.data = data;
        this.machine = machine;
        this.pos = pos;
        // the tabs decided before any slot is placed under them: Settings always, Liquid with tanks, Add-on with a part
        this.tabs.enable(MachineTab.SETTINGS);
        if (layout.hasLiquids()) {
            this.tabs.enable(MachineTab.LIQUID);
        }
        for (int i = 0; i < layout.slotCount(); i++) {
            TecLayout.Spot spot = layout.spots().get(i);
            if (spot.addon()) {
                this.addSlot(this.tabs.add(new PartSlot(this.tabs, container, i, this.tabs.nextAddonSpot(), inventory.player, machine)));
                continue;
            }
            this.addSlot(new Slot(container, i, spot.x(), spot.y(), spot.output() ? Slot.Section.RESULT : Slot.Section.INPUT) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !spot.output() && this.container.canPlaceItem(this.getContainerSlot(), stack);
                }

                /** Shown unless the screen shows another page over the machine's (the Enchanter's Data Bank tab). */
                @Override
                public boolean isActive() {
                    return TecMachineMenu.this.machineSlotsShown();
                }

                /** A fitting holds one part, a bottle place one bottle (a stack of glass bottles is not three bottles' worth). */
                @Override
                public int getMaxStackSize() {
                    return spot.fitting() || spot.single() ? 1 : super.getMaxStackSize();
                }

                @Override
                public void setChanged() {
                    super.setChanged();
                    if (spot.fitting()) {
                        TecTriggers.fitted(inventory.player, this.getItem(), machine);
                    }
                }

                /** A potion taken out of the brewer's bottle place is brewed by the player, as one taken from a stand. */
                @Override
                public void onTake(Player player, ItemStack carried) {
                    if (layout == TecLayout.AUTO_BREWER && spot.single()) {
                        AutoBrewerBlockEntity.taken(player, carried);
                    }
                    super.onTake(player, carried);
                }
            });
        }
        extra.forEach(this::addSlot);
        this.inventoryStart = this.slots.size();
        if (layout.hasInventory()) {
            this.addStandardInventorySlots(inventory, 8, layout.inventoryY());
        }
        this.addDataSlots(data);
        // the Liquid tab's two slots after the player's inventory, as on Nookworks' screens
        if (layout.hasLiquids()) {
            LiquidTab.add(this.tabs, new TecTanks(this), this::addSlot, this::addDataSlot);
        }
    }

    /**
     * A part fitted in the Add-on tab (a speed gear, the Dye Works' copper): slot {@code slot} of the machine's container,
     * one part, what it takes as the machine says; shown and clicked only while the tab is open, framed in brass by the
     * tabs. What {@code player} (the screen's, on the server) fits counts for their advancements, as any fitting's.
     */
    private static final class PartSlot extends TabSlot {
        private final Player player;
        private final @Nullable BlockEntity machine;

        PartSlot(MenuTabs tabs, Container container, int slot, int[] at, Player player, @Nullable BlockEntity machine) {
            super(tabs, MachineTab.ADDON, container, slot, at[0], at[1]);
            this.player = player;
            this.machine = machine;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(this.getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TecTriggers.fitted(this.player, this.getItem(), this.machine);
        }
    }

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    /** The machine whose screen this is, or null on a client (which was not sent it). */
    public @Nullable BlockEntity machine() {
        return this.machine;
    }

    /**
     * What the machine says of itself to its screen - its buttons, its tanks worked by hand - or null on a client: the
     * machine, for the add-on's own; a stand-in for one of Nookworks' with a screen of the add-on's (the Water Pump's,
     * pump.WaterPumpMenu).
     */
    public @Nullable TecMachineInfo info() {
        return this.machine instanceof TecMachineInfo info ? info : null;
    }

    /** Whether the machine's slots are shown: false while a screen shows a page of its own over them (client side). */
    protected boolean machineSlotsShown() {
        return true;
    }

    /** The first of the player's inventory's slots in this menu. */
    protected int inventoryStart() {
        return this.inventoryStart;
    }

    /** The client's stand-in for the machine's numbers, filled by the server's sync. */
    public static ContainerData clientData() {
        return new SimpleContainerData(DATA_COUNT);
    }

    /** The machine's numbers, read live each time the menu syncs. */
    public static ContainerData data(TecMachineInfo info) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index < STATUS) {
                    int field = index / 2;
                    int value = switch (field) {
                        case ENERGY -> info.guiEnergy();
                        case CAPACITY -> info.guiEnergyCapacity();
                        case RATE -> info.guiEnergyRate();
                        case PROGRESS -> info.guiProgress();
                        case PROGRESS_MAX -> info.guiProgressMax();
                        case EXTRA -> info.guiExtra();
                        default -> {
                            int tank = (field - TANKS) / 2;
                            List<TecMachineInfo.TecTank> tanks = info.guiTanks();
                            yield tank >= tanks.size() ? 0 : (field - TANKS) % 2 == 0 ? tanks.get(tank).amount() : tanks.get(tank).capacity();
                        }
                    };
                    return index % 2 == 0 ? value & 0xFFFF : value >>> 16;
                }
                if (index == POWER) {
                    return info.powerStep();
                }
                if (index == LEVEL) {
                    return info.guiLevel();
                }
                if (index >= KINDS) {
                    List<TecMachineInfo.TecTank> tanks = info.guiTanks();
                    int tank = index - KINDS;
                    return tank < tanks.size() ? tanks.get(tank).kind().ordinal() : -1;
                }
                return index == STATUS ? info.machineStatus().ordinal() : info.redstoneMode().ordinal();
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    private int wide(int field) {
        return (this.data.get(field * 2) & 0xFFFF) | (this.data.get(field * 2 + 1) & 0xFFFF) << 16;
    }

    public TecLayout layout() {
        return this.layout;
    }

    /** Where the machine stands (a Large Battery's lower half, which carries every face); null if not told. */
    public @Nullable BlockPos pos() {
        return this.pos;
    }

    public int energy() {
        return this.wide(ENERGY);
    }

    public int energyCapacity() {
        return this.wide(CAPACITY);
    }

    public int energyRate() {
        return this.wide(RATE);
    }

    public int progress() {
        return this.wide(PROGRESS);
    }

    public int progressMax() {
        return this.wide(PROGRESS_MAX);
    }

    /** The machine's one more figure (TecMachineInfo#guiExtra). */
    public int extra() {
        return this.wide(EXTRA);
    }

    public int tankAmount(int i) {
        return this.wide(TANKS + i * 2);
    }

    public int tankCapacity(int i) {
        return this.wide(TANKS + i * 2 + 1);
    }

    public TankKind tankKind(int i) {
        return TankKind.byId(this.data.get(KINDS + i));
    }

    public TecStatus status() {
        return TecStatus.byId(this.data.get(STATUS));
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(REDSTONE));
    }

    /** The enchanting level its next job works at (TecMachineInfo#guiLevel). */
    public int level() {
        return this.data.get(LEVEL);
    }

    /** The power setting's step, 0 for x1 (as the server last said, or as the client has just set it). */
    public int powerStep() {
        return this.data.get(POWER);
    }

    /** On the client, the step just chosen on the slider, shown at once rather than a round trip later. */
    public void predictPowerStep(int step) {
        if (this.machine == null) {
            this.data.set(POWER, step);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id)) {
            return true;
        }
        TecMachineInfo info = this.info();
        if (id == BUTTON_REDSTONE && info != null) {
            info.setRedstoneMode(info.redstoneMode().next());
            return true;
        }
        int step = id - UpgradeMenu.POWER_BUTTON;
        if (this.layout.powerSetting() && step >= 0 && step < Upgrades.POWER_SPEED.length && info != null) {
            info.setPowerStep(step);
            TecTriggers.powerSet(player, step);
            return true;
        }
        return info != null && info.pressed(id);
    }

    /** The screen closed: what is left in the Liquid tab goes back to the player, as a crafting grid's does. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        this.tabs.removed(player);
    }

    /**
     * A shift-click as the tabs see it (Nookworks' MenuTabs#quickMove, as on its own screens): out of a tab's slot to the
     * inventory, hotbar first; from the inventory into the open tab's slots that take it, before the machine's own, and
     * there it stops. Null when the tabs have no say. The add-on's screens with shift-clicks of their own ask it first.
     */
    protected @Nullable ItemStack tabsQuickMove(int index) {
        if (index < 0 || index >= this.slots.size()) {
            return null;
        }
        return this.tabs.quickMove(this.slots.get(index), this.inventoryStart, this::moveItemStackTo);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack tabbed = this.tabsQuickMove(index);
        if (tabbed != null) {
            return tabbed;
        }
        if (index >= this.inventoryStart + Inventory.INVENTORY_SIZE) {
            return ItemStack.EMPTY; // a tab's slot the tabs did not move: nothing more is done with it
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int machineSlots = this.layout.slotCount();
        if (index < machineSlots) {
            if (!this.moveItemStackTo(stack, this.inventoryStart, this.inventoryStart + Inventory.INVENTORY_SIZE, true)) {
                return ItemStack.EMPTY;
            }
        } else if (index < this.inventoryStart) {
            return ItemStack.EMPTY; // the menu's own slots: nothing is moved in or out of them
        } else {
            boolean moved = false;
            boolean takes = false;
            for (int i = 0; i < machineSlots && !stack.isEmpty(); i++) {
                Slot target = this.slots.get(i);
                if (!target.isActive()) {
                    // hidden (the Enchanter's Data Bank tab, a part's slot in a shut Add-on tab): nothing goes where it
                    // cannot be seen - books and tools went into the Enchanter unseen, and it set to work on them (U8-2)
                    continue;
                }
                // takes it at all: would now, or holds the same already (a place of one, a fitting, full with it)
                takes |= target.mayPlace(stack) || ItemStack.isSameItemSameComponents(target.getItem(), stack);
                if (target.mayPlace(stack) && (!this.layout.spots().get(i).fitting() || !target.hasItem())) {
                    if (this.layout.spots().get(i).fitting()) {
                        target.setByPlayer(stack.split(1));
                        moved = true;
                    } else {
                        moved |= this.moveItemStackTo(stack, i, i + 1, false);
                    }
                }
            }
            if (!moved && takes) {
                // what it takes but has no room for stays where it is, as at vanilla's furnace: thrown to the hotbar, the
                // rest of a stack part taken went there on the shift-click's second call (U7-2)
                return ItemStack.EMPTY;
            }
            if (!moved) {
                // what the machine does not take goes between the inventory and the hotbar, as at vanilla's furnace: it
                // did nothing (r21 review, D09-9)
                int hotbar = this.inventoryStart + Inventory.INVENTORY_SIZE - Inventory.SELECTION_SIZE;
                moved = index < hotbar ? this.moveItemStackTo(stack, hotbar, this.inventoryStart + Inventory.INVENTORY_SIZE, false)
                        : this.moveItemStackTo(stack, this.inventoryStart, hotbar, false);
                if (!moved) {
                    return ItemStack.EMPTY;
                }
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (index < machineSlots) {
            // taken out, as a click takes it: a brewed potion counts as the player's, as one shift-clicked off a stand
            slot.onTake(player, original);
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.machine == null || Container.stillValidBlockEntity(this.machine, player);
    }
}
