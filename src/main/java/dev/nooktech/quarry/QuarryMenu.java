package dev.nooktech.quarry;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Quarry's screen: the add-on's machine screen ({@link TecLayout#QUARRY}: its power, status, redstone mode and its
 * unit and speed gear in the Add-on tab), its chunk map as the Chunk Loader's - each chunk chosen, cleared, skipped for a claim, and how far
 * along, sent as numbers beside the machine's - and its discard filter: six ghost slots after the machine's, set by
 * clicking an item on one (the item stays in hand), cleared by an empty hand, as Nookworks' Sorter's filter. A cell is
 * chosen or cleared by a button press of its own ({@link #CHOOSE} or {@link #CLEAR} + its number), taken only from its
 * owner - or from anyone while it has none, who then owns it - and not while it digs; every chunk chosen, or every one let
 * go, by its All on and All off ({@link #ALL_ON}, {@link #ALL_OFF}), the same. Its Start and Stop ({@link #START},
 * {@link #STOP}) are its owner's too. Whether it has let its chunks go waiting, and what power takes them again, are sent
 * for its status's hover.
 */
public class QuarryMenu extends TecMachineMenu {
    public static final int CHOOSE = 200;
    public static final int CLEAR = 300;
    public static final int START = 400;
    public static final int STOP = 401;
    public static final int ALL_ON = 500;
    public static final int ALL_OFF = 501;
    /** Every chunk with no player's machine in it (QuarryBlockEntity#chooseClear). */
    public static final int CLEAR_OF_MACHINES = 502;
    /** The discard filter's first ghost slot's place, the slots 18 apart, three in a row, two rows. */
    public static final int DISCARD_X = 104;
    public static final int DISCARD_Y = 58;
    /** The discard filter's first ghost slot in the menu, after the machine's. */
    public static final int DISCARD_SLOT = QuarryBlockEntity.SLOTS;
    private static final int CHOSEN = 0;
    private static final int DONE = 4;
    private static final int DENIED = 8;
    private static final int LAYER = 12;
    private static final int WORKING = 13;
    private static final int LEFT = 14;
    private static final int STARTED = LEFT + QuarryBlockEntity.CELLS * 2;
    /** Whether it let its chunks go waiting, and the power it takes them again with, in two sixteen-bit pieces. */
    private static final int LET_GO = STARTED + 1;
    private static final int GO_ON_AT = LET_GO + 1;
    /** The items it holds back for want of room, in two sixteen-bit pieces: under "Done" its screen says them. */
    private static final int HELD = GO_ON_AT + 2;
    private static final int MAP_DATA = HELD + 2;

    private final ContainerData map;
    private final @Nullable QuarryBlockEntity quarry;
    private final String ownerName;
    private final boolean mayChange;

    public static void open(Player player, QuarryBlockEntity quarry) {
        Component title = quarry.getName();
        String name = player.level() instanceof ServerLevel level ? quarry.ownerName(level.getServer()) : "";
        boolean may = quarry.mayChange(player);
        BlockPos pos = quarry.getBlockPos();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, quarry, name, may), title), buf -> {
                    TecMachineMenu.write(buf, TecLayout.QUARRY, pos);
                    buf.writeUtf(name);
                    buf.writeBoolean(may);
                });
    }

    /** The server's, on {@code quarry} itself, for a player who is {@code mayChange} its owner. Public for GameTests. */
    public static QuarryMenu server(int containerId, Inventory inventory, QuarryBlockEntity quarry, String ownerName, boolean mayChange) {
        return new QuarryMenu(containerId, inventory, quarry, quarry.discard(), TecMachineMenu.data(quarry), map(quarry), quarry,
                quarry.getBlockPos(), ownerName, mayChange);
    }

    /** The client's: stand-ins for its unit and gear (taking them as the machine does), filter and map. */
    public static QuarryMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        String name = buf.readUtf();
        boolean may = buf.readBoolean();
        Container parts = new SimpleContainer(QuarryBlockEntity.SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return QuarryBlockEntity.takes(slot, stack);
            }
        };
        return new QuarryMenu(containerId, inventory, parts, new SimpleContainer(QuarryBlockEntity.DISCARDS), TecMachineMenu.clientData(),
                new SimpleContainerData(MAP_DATA), null, pos, name, may);
    }

    private QuarryMenu(int containerId, Inventory inventory, Container parts, Container discard, ContainerData data, ContainerData map,
            @Nullable QuarryBlockEntity quarry, BlockPos pos, String ownerName, boolean mayChange) {
        super(TecMenus.QUARRY.get(), containerId, inventory, TecLayout.QUARRY, parts, data, quarry, pos, ghosts(discard));
        this.map = map;
        this.quarry = quarry;
        this.ownerName = ownerName;
        this.mayChange = mayChange;
        this.addDataSlots(map);
    }

    private static List<Slot> ghosts(Container discard) {
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < QuarryBlockEntity.DISCARDS; i++) {
            slots.add(new Slot(discard, i, DISCARD_X + i % 3 * 18, DISCARD_Y + i / 3 * 18, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        return slots;
    }

    /** The quarry's map, read live as the menu syncs: masks in sixteen-bit pieces, the layer, the cell it digs, what is left. */
    private static ContainerData map(QuarryBlockEntity quarry) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index < LAYER) {
                    long cells = index < DONE ? quarry.chosenCells() : index < DENIED ? quarry.doneCells() : quarry.deniedCells();
                    return (int) (cells >>> 16 * (index % 4) & 0xFFFF);
                }
                if (index == LAYER) {
                    return quarry.layer() == Integer.MIN_VALUE ? Short.MIN_VALUE & 0xFFFF : quarry.layer() & 0xFFFF;
                }
                if (index == WORKING) {
                    return quarry.workingCell() & 0xFFFF;
                }
                if (index == STARTED) {
                    return quarry.started() ? 1 : 0;
                }
                if (index == LET_GO) {
                    return quarry.letGo() ? 1 : 0;
                }
                if (index == GO_ON_AT || index == GO_ON_AT + 1) {
                    return index == GO_ON_AT ? quarry.goOnAt() & 0xFFFF : quarry.goOnAt() >>> 16;
                }
                if (index == HELD || index == HELD + 1) {
                    return index == HELD ? quarry.unsent() & 0xFFFF : quarry.unsent() >>> 16;
                }
                int left = quarry.left((index - LEFT) / 2);
                return (index - LEFT) % 2 == 0 ? left & 0xFFFF : left >>> 16;
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return MAP_DATA;
            }
        };
    }

    private long mask(int start) {
        long cells = 0;
        for (int i = 0; i < 4; i++) {
            cells |= (long) (this.map.get(start + i) & 0xFFFF) << 16 * i;
        }
        return cells;
    }

    public boolean chosen(int cell) {
        return (this.mask(CHOSEN) >>> cell & 1L) != 0;
    }

    public boolean cleared(int cell) {
        return (this.mask(DONE) >>> cell & 1L) != 0 || this.chosen(cell) && this.left(cell) == 0 && this.working();
    }

    /** Skipped: a chunk its owner may not break blocks in. */
    public boolean denied(int cell) {
        return (this.mask(DENIED) >>> cell & 1L) != 0;
    }

    public int chosenCount() {
        return Long.bitCount(this.mask(CHOSEN));
    }

    public int clearedCount() {
        int count = 0;
        for (int cell = 0; cell < QuarryBlockEntity.CELLS; cell++) {
            if (this.chosen(cell) && this.cleared(cell)) {
                count++;
            }
        }
        return count;
    }

    /** Whether it has been started (its button says Stop, its map is held). */
    public boolean started() {
        return this.map.get(STARTED) != 0;
    }

    /** Whether it let its chunks go, kept waiting on power or room (its status's hover says what it waits for). */
    public boolean letGo() {
        return this.map.get(LET_GO) != 0;
    }

    /** Its chunks let go, the power it takes them again with. */
    public int goOnAt() {
        return (this.map.get(GO_ON_AT) & 0xFFFF) | (this.map.get(GO_ON_AT + 1) & 0xFFFF) << 16;
    }

    /** The items it holds back for want of room. */
    public int heldItems() {
        return (this.map.get(HELD) & 0xFFFF) | (this.map.get(HELD + 1) & 0xFFFF) << 16;
    }

    /** Whether it has chunks chosen left to dig. */
    public boolean workLeft() {
        return (this.mask(CHOSEN) & ~this.mask(DONE)) != 0;
    }

    /** Whether it has a job under way (a layer it is on). */
    public boolean working() {
        return this.layer() != Short.MIN_VALUE;
    }

    /** The layer it is on. */
    public int layer() {
        return (short) this.map.get(LAYER);
    }

    /** The cell it digs now; -1 for none. */
    public int workingCell() {
        return (short) this.map.get(WORKING);
    }

    /** Blocks left in cell {@code cell}; -1 not counted. */
    public int left(int cell) {
        return (this.map.get(LEFT + cell * 2) & 0xFFFF) | (this.map.get(LEFT + cell * 2 + 1) & 0xFFFF) << 16;
    }

    /** Blocks left in all the chunks it works. */
    public long leftInAll() {
        long left = 0;
        for (int cell = 0; cell < QuarryBlockEntity.CELLS; cell++) {
            if (this.chosen(cell) && !this.cleared(cell) && !this.denied(cell)) {
                left += Math.max(0, this.left(cell));
            }
        }
        return left;
    }

    /** How what it digs drops: as the unit in it says, its slot synced as any other. */
    public LargeQuarryBlockEntity.Drops drops() {
        return QuarryBlockEntity.dropsOf(this.slots.get(QuarryBlockEntity.UNIT).getItem());
    }

    public String ownerName() {
        return this.ownerName;
    }

    public boolean mayChange() {
        return this.mayChange;
    }

    /** The discard filter's slot {@code i}: what it voids, empty for none. */
    public ItemStack discard(int i) {
        return this.slots.get(DISCARD_SLOT + i).getItem();
    }

    public boolean isDiscard(Slot slot) {
        return slot.index >= DISCARD_SLOT && slot.index < DISCARD_SLOT + QuarryBlockEntity.DISCARDS;
    }

    /** On the client, a cell just chosen or cleared, shown at once rather than a round trip later. */
    public void predict(int cell, boolean dig) {
        if (this.quarry == null) {
            int bit = 1 << cell % 16;
            int index = CHOSEN + cell / 16;
            int now = this.map.get(index) & 0xFFFF;
            this.map.set(index, dig ? now | bit : now & ~bit);
            int done = DONE + cell / 16;
            this.map.set(done, this.map.get(done) & 0xFFFF & ~bit);
        }
    }

    /**
     * A plain click on a filter slot sets it to one of what is held, or clears it with an empty hand; nothing else does
     * anything - and by its owner only, as the map and Start and Stop: what it marks is thrown away as dug, and anyone who
     * could open it voided its owner's ores (r21 review, T10-5).
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= DISCARD_SLOT && slotIndex < DISCARD_SLOT + QuarryBlockEntity.DISCARDS) {
            if (input == ContainerInput.PICKUP && (this.quarry != null ? this.quarry.mayChange(player) : this.mayChange)) {
                ItemStack carried = this.getCarried();
                this.slots.get(slotIndex).set(dev.nooktech.GhostSlots.of(carried, player.level().registryAccess()));
            }
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /**
     * Start and Stop, and a chunk chosen or let go on the map - by its owner only. Its advancement is earned as it is
     * started digging, not as a chunk is chosen: a click on the map digs nothing.
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == START || id == STOP) {
            if (this.quarry == null || !this.quarry.mayChange(player)) {
                return false;
            }
            if (id == STOP) {
                return this.quarry.halt();
            }
            boolean started = this.quarry.start();
            if (started) {
                TecTriggers.did(player, TecTriggers.QUARRY_STARTED);
                if (this.quarry.drops() != LargeQuarryBlockEntity.Drops.PLAIN) {
                    TecTriggers.did(player, TecTriggers.QUARRY_ENCHANTED);
                }
            }
            return started;
        }
        boolean choose = id >= CHOOSE && id < CHOOSE + QuarryBlockEntity.CELLS || id == ALL_ON || id == CLEAR_OF_MACHINES;
        boolean clear = id >= CLEAR && id < CLEAR + QuarryBlockEntity.CELLS || id == ALL_OFF;
        if (!choose && !clear) {
            if (id == BUTTON_REDSTONE && (this.quarry == null || !this.quarry.mayChange(player))) {
                // its redstone mode its owner's too, as Start and Stop are (the 2026-12-04 review, of the Large Quarry's)
                return this.quarry != null && this.refused();
            }
            return super.clickMenuButton(player, id);
        }
        if (this.quarry == null || !this.quarry.mayChange(player)) {
            return this.refused();
        }
        boolean changed;
        boolean chose;
        if (id == CLEAR_OF_MACHINES) {
            dev.nooktech.chunk.PlayerMachines.Picked picked = player.level() instanceof net.minecraft.server.level.ServerLevel server
                    ? this.quarry.chooseClear(server) : dev.nooktech.chunk.PlayerMachines.Picked.NOTHING;
            changed = picked != dev.nooktech.chunk.PlayerMachines.Picked.NOTHING;
            chose = picked == dev.nooktech.chunk.PlayerMachines.Picked.CHOSE;
        } else {
            changed = id == ALL_ON ? this.quarry.chooseAll() : id == ALL_OFF ? this.quarry.clearAll()
                    : this.quarry.choose(id - (choose ? CHOOSE : CLEAR), choose);
            chose = changed && choose;
        }
        // one of no owner is the first chooser's - only a choice that chose something, as the Chunk Loader's
        if (chose && this.quarry.owner() == null) {
            this.quarry.setOwner(DrawRights.ownerOf(player));
        }
        return changed || this.refused();
    }

    /**
     * A click on the map the server did not take - its owner another by now, or nothing changed: what the client showed
     * at once of it ({@link #predict}) is put back as the server holds it. A refused click is never answered, and a value
     * is sent only as it changes on the server, so a cell shown chosen that never was stayed so (the self-check of
     * 2026-11-28).
     */
    private boolean refused() {
        if (this.quarry != null) {
            this.sendAllDataToRemote();
        }
        return false;
    }
}
