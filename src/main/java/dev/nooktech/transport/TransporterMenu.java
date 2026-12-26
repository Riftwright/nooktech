package dev.nooktech.transport;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecMenus;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * A Coordinate Transporter's screen: its mode, its nine slots, its power and liquid, and its coordinates - each with what
 * may go to it (a ghost slot: an item clicked onto it names it, an empty hand clears it), which way its exit faces, a
 * button to turn it and one to delete it - and a line to type a coordinate into. What the screen shows of the coordinates
 * comes as numbers ({@link #DATA}): each its offset's three axes and its facing and status, four to a coordinate (a data
 * slot goes as a short: a 64-block reach packed whole would not fit one).
 * <p>
 * Its redstone mode and its filters' switch are in Nookworks' Settings tab, as every machine's settings are (the user,
 * 2026-12-11: 「他の機械と揃えて、調整タブつけて」).
 * <p>
 * Buttons: {@link #REDSTONE}; {@link #EXACT}; {@link #MODE} + a mode; {@link #DELETE} + a coordinate; {@link #TURN} + a
 * coordinate; {@link #ADD} + an offset packed times six + a facing; {@link #MOVE} + (a coordinate times every offset
 * there is + its new offset packed) times six + a facing. The tabs' own (Nookworks' MenuTabs: 20 to 23, 30 on) are kept
 * clear of.
 */
public class TransporterMenu extends AbstractContainerMenu implements TabbedMenu {
    public static final int REDSTONE = 0;
    /** Its filters switched between the item alone and exactly (CoordinateTransporterBlockEntity#exactFilters). */
    public static final int EXACT = 1;
    public static final int MODE = 10;
    public static final int DELETE = 40;
    public static final int TURN = 50;
    public static final int ADD = 1000;
    private static final int SIDE = 2 * CoordinateTransporterBlockEntity.RANGE + 1;
    private static final int OFFSETS = SIDE * SIDE * SIDE;
    public static final int MOVE = ADD + OFFSETS * 6;
    public static final int WIDTH = 176;
    /** Energy (in two halves of fifteen bits: a data slot is sent as a short), liquid, its id, mode, redstone mode, status, the count of coordinates, then four a coordinate. */
    public static final int HEAD = 9;
    private static final int PER = 4;
    public static final int DATA = HEAD + PER * CoordinateTransporterBlockEntity.TARGETS;
    public static final int SLOTS_Y = 38;
    public static final int ROWS_Y = 57;
    public static final int ROW_H = 18;
    /** Coordinates shown at once: one page of four, the other four on the second (the screen's page buttons). */
    public static final int PAGE = 4;
    /** The page after the coordinates' two: where a new one is set, on three sliders (the screen's "+" button). */
    public static final int ADD_PAGE = CoordinateTransporterBlockEntity.TARGETS / PAGE;
    public static final int INVENTORY_Y = 158;
    public static final int GHOST_START = CoordinateTransporterBlockEntity.SLOTS;
    public static final int INVENTORY_START = GHOST_START + CoordinateTransporterBlockEntity.TARGETS;

    private final @Nullable CoordinateTransporterBlockEntity transporter;
    private final BlockPos pos;
    private final Container filters;
    private final ContainerData data;
    private final MenuTabs tabs = new MenuTabs(WIDTH);
    /** The page of coordinates the screen shows (client only): which ghost slots are there to click. */
    public int page;

    public static void open(Player player, CoordinateTransporterBlockEntity transporter) {
        Component title = transporter.getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, transporter), title),
                buf -> buf.writeBlockPos(transporter.getBlockPos()));
    }

    /** Its server side, on {@code transporter} itself. */
    public static TransporterMenu server(int containerId, Inventory inventory, CoordinateTransporterBlockEntity transporter) {
        return new TransporterMenu(containerId, inventory, transporter, transporter, transporter.filters(), data(transporter),
                transporter.getBlockPos());
    }

    public static TransporterMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new TransporterMenu(containerId, inventory, null, new SimpleContainer(CoordinateTransporterBlockEntity.SLOTS),
                new SimpleContainer(CoordinateTransporterBlockEntity.TARGETS), new SimpleContainerData(DATA), buf.readBlockPos());
    }

    /** Its coordinate's offset as one number (a button's): each axis's -RANGE..RANGE as 0..2 RANGE. */
    public static int pack(BlockPos offset) {
        int r = CoordinateTransporterBlockEntity.RANGE;
        return offset.getX() + r + SIDE * (offset.getY() + r) + SIDE * SIDE * (offset.getZ() + r);
    }

    public static BlockPos unpack(int packed) {
        int r = CoordinateTransporterBlockEntity.RANGE;
        return new BlockPos(packed % SIDE - r, packed / SIDE % SIDE - r, packed / (SIDE * SIDE) - r);
    }

    private static ContainerData data(CoordinateTransporterBlockEntity t) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                switch (index) {
                    case 0: return t.energyStored() & 0x7FFF;
                    case 1: return t.energyStored() >>> 15;
                    case 2: return t.tank().getAmountAsInt(0);
                    case 3: return t.tank().getResource(0).isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(t.tank().getResource(0).getFluid());
                    case 4: return t.mode().ordinal();
                    case 5: return t.redstoneMode().ordinal();
                    case 6: return t.machineStatus().ordinal();
                    case 7: return t.targets().size();
                    case 8: return t.exactFilters() ? 1 : 0;
                    default:
                        int i = (index - HEAD) / PER;
                        List<CoordinateTransporterBlockEntity.Target> targets = t.targets();
                        if (i >= targets.size()) {
                            return 0;
                        }
                        CoordinateTransporterBlockEntity.Target target = targets.get(i);
                        int r = CoordinateTransporterBlockEntity.RANGE;
                        return switch ((index - HEAD) % PER) {
                            case 0 -> target.offset().getX() + r;
                            case 1 -> target.offset().getY() + r;
                            case 2 -> target.offset().getZ() + r;
                            default -> target.facing().get3DDataValue() + 6 * target.status().ordinal();
                        };
                }
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        };
    }

    private TransporterMenu(int containerId, Inventory inventory, @Nullable CoordinateTransporterBlockEntity transporter, Container slots,
            Container filters, ContainerData data, BlockPos pos) {
        super(TecMenus.COORDINATE_TRANSPORTER.get(), containerId);
        this.transporter = transporter;
        this.pos = pos;
        this.filters = filters;
        this.data = data;
        for (int i = 0; i < CoordinateTransporterBlockEntity.SLOTS; i++) {
            this.addSlot(new Slot(slots, i, 8 + i * 18, SLOTS_Y, Slot.Section.CONTAINER));
        }
        for (int i = 0; i < CoordinateTransporterBlockEntity.TARGETS; i++) {
            this.addSlot(new Ghost(filters, i, rowX(i), rowY(i)));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18, Slot.Section.INVENTORY));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58, Slot.Section.HOTBAR));
        }
        this.addDataSlots(data);
        this.tabs.enable(MachineTab.SETTINGS);
    }

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    /** The button that moves coordinate {@code index} to {@code offset}, its exit facing {@code facing}. */
    public static int moveButton(int index, BlockPos offset, Direction facing) {
        return MOVE + (index * OFFSETS + pack(offset)) * 6 + facing.get3DDataValue();
    }

    /** Where coordinate {@code i}'s row begins: four rows down the screen, a page of them ({@link #PAGE}) at a time. */
    public static int rowX(int i) {
        return 8;
    }

    public static int rowY(int i) {
        return ROWS_Y + i % PAGE * ROW_H;
    }

    /** A coordinate's ghost slot: what goes to it, set by a click with that in hand; nothing ever taken from it. */
    public class Ghost extends Slot {
        Ghost(Container container, int slot, int x, int y) {
            super(container, slot, x, y, Slot.Section.CONTAINER);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        /** Shown only for a coordinate there is, on the page shown. */
        @Override
        public boolean isActive() {
            return this.getContainerSlot() < TransporterMenu.this.count() && this.getContainerSlot() / PAGE == TransporterMenu.this.page;
        }
    }

    /**
     * A plain click on a row's slot sets it to one of what is held, or clears it with an empty hand; nothing else does
     * anything, as on every other ghost of ours. It answered every kind of click: the pointer over a set row and a
     * hotbar's number key, the swap key or the drop key cleared it (a reading of 2026-12-24; the user: mend it).
     */
    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (slotId >= GHOST_START && slotId < INVENTORY_START) {
            int i = slotId - GHOST_START;
            if (clickType == ContainerInput.PICKUP && i < this.count() && this.mayChange(player)) {
                ItemStack carried = this.getCarried();
                this.filters.setItem(i, dev.nooktech.GhostSlots.of(carried, player.level().registryAccess()));
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot instanceof Ghost || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack was = stack.copy();
        if (index < GHOST_START) {
            if (!this.moveItemStackTo(stack, INVENTORY_START, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, 0, GHOST_START, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return was;
    }

    /**
     * Whether {@code player} may change its settings - mode, coordinates, filters, redstone: its owner, anyone for one
     * with none, or an operator, as its Wrench asks (TransporterLinking#mayUse). Its slots are open to anyone who can open
     * it, as every machine's; but its coordinates open exits with its owner's rights, so only they set where.
     */
    private boolean mayChange(Player player) {
        return this.transporter == null || TransporterLinking.mayUse(player, this.transporter);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id)) {
            return true; // a tab opened or shut: anyone's, as it changes nothing
        }
        CoordinateTransporterBlockEntity t = this.transporter;
        if (t == null) {
            return false;
        }
        if (!this.mayChange(player)) {
            player.sendOverlayMessage(Component.translatable("message.nooktech.transporter.not_yours").withStyle(net.minecraft.ChatFormatting.RED));
            return false;
        }
        if (id == REDSTONE) {
            t.setRedstoneMode(t.redstoneMode().next());
            return true;
        }
        if (id == EXACT) {
            t.setExactFilters(!t.exactFilters());
            return true;
        }
        if (id >= MODE && id < MODE + TransporterMode.values().length) {
            t.setMode(TransporterMode.byId(id - MODE));
            return true;
        }
        if (id >= DELETE && id < DELETE + CoordinateTransporterBlockEntity.TARGETS) {
            t.remove(id - DELETE);
            return true;
        }
        if (id >= TURN && id < TURN + CoordinateTransporterBlockEntity.TARGETS) {
            t.turn(id - TURN);
            return true;
        }
        if (id >= ADD && id < MOVE) {
            int value = id - ADD;
            refused(player, t.add(unpack(value / 6), Direction.from3DDataValue(value % 6)));
            return true;
        }
        if (id >= MOVE && id < MOVE + CoordinateTransporterBlockEntity.TARGETS * OFFSETS * 6) {
            int value = id - MOVE;
            int at = value / 6;
            refused(player, t.move(at / OFFSETS, unpack(at % OFFSETS), Direction.from3DDataValue(value % 6)));
            return true;
        }
        return false;
    }

    /** Tells {@code player} why a coordinate was not set there, if it was not. */
    private static void refused(Player player, CoordinateTransporterBlockEntity.Refusal refusal) {
        if (refusal != CoordinateTransporterBlockEntity.Refusal.NONE) {
            player.sendOverlayMessage(Component.translatable("message.nooktech.transporter.refused." + refusal.name().toLowerCase(java.util.Locale.ROOT),
                    CoordinateTransporterBlockEntity.RANGE).withStyle(net.minecraft.ChatFormatting.RED));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return this.transporter == null || Container.stillValidBlockEntity(this.transporter, player);
    }

    // ---- for the screen

    public BlockPos pos() {
        return this.pos;
    }

    public int energy() {
        return this.data.get(0) & 0x7FFF | this.data.get(1) << 15;
    }

    public int liquid() {
        return this.data.get(2);
    }

    public Fluid fluid() {
        Fluid fluid = BuiltInRegistries.FLUID.byId(this.data.get(3));
        return fluid == null ? Fluids.EMPTY : fluid;
    }

    public TransporterMode mode() {
        return TransporterMode.byId(this.data.get(4));
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(5));
    }

    public TecStatus status() {
        TecStatus[] all = TecStatus.values();
        int i = this.data.get(6);
        return i >= 0 && i < all.length ? all[i] : TecStatus.IDLE;
    }

    /** Whether its filters match exactly. */
    public boolean exact() {
        return this.data.get(8) != 0;
    }

    public int count() {
        return Math.min(this.data.get(7), CoordinateTransporterBlockEntity.TARGETS);
    }

    public BlockPos offset(int i) {
        int r = CoordinateTransporterBlockEntity.RANGE;
        return new BlockPos(this.data.get(HEAD + PER * i) - r, this.data.get(HEAD + PER * i + 1) - r, this.data.get(HEAD + PER * i + 2) - r);
    }

    public Direction facing(int i) {
        return Direction.from3DDataValue(this.data.get(HEAD + PER * i + 3) % 6);
    }

    public CoordinateTransporterBlockEntity.Status targetStatus(int i) {
        CoordinateTransporterBlockEntity.Status[] all = CoordinateTransporterBlockEntity.Status.values();
        int s = this.data.get(HEAD + PER * i + 3) / 6;
        return s >= 0 && s < all.length ? all[s] : CoordinateTransporterBlockEntity.Status.WAITING;
    }

    public ItemStack filter(int i) {
        return this.filters.getItem(i);
    }
}
