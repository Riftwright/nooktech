package dev.nooktech.quarry;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.level.block.Block;

/**
 * The Large Quarry's screen, as the Quarry's ({@link QuarryMenu}): its power and status
 * ({@link TecLayout#LARGE_QUARRY}), its discard filter's six ghosts, and its 65 x 65 map - each chunk chosen, cleared,
 * skipped for a claim, and the one it digs - sent as sixteen-bit pieces beside the machine's numbers. Chunks are chosen
 * or let go a rectangle at a time ({@link #rect}: a click is a rectangle of one), every one by All on and All off, every
 * one with no player's machine in it; Start and Stop - its owner's alone, and not while it digs.
 */
public class LargeQuarryMenu extends TecMachineMenu {
    public static final int START = 400;
    public static final int STOP = 401;
    public static final int ALL_ON = 500;
    public static final int ALL_OFF = 501;
    public static final int CLEAR_OF_MACHINES = 502;
    /** Its drops set to the next way: plain, Silk Touch, Fortune V (its settings tab). */
    public static final int NEXT_DROPS = 503;
    /** Its seal set to the next one: the stone it digs, Fine Glass (its settings tab; in creative mode only). */
    public static final int NEXT_SEAL = 504;
    /** A rectangle of the map chosen or let go: this, its two corners' columns and rows six bits each, and whether to dig. */
    /** A rectangle of the map: this bit, the dig bit 28, and its corners' columns and rows seven bits each (a 65 x 65 map). */
    public static final int RECT = 1 << 30;
    /** The discard filter's first ghost slot's place, the slots 18 apart, two in a row, three rows. */
    public static final int DISCARD_X = 131;
    public static final int DISCARD_Y = 28;
    public static final int DISCARD_SLOT = 0;
    private static final int WORDS = (LargeQuarryBlockEntity.CELLS + 15) / 16;
    private static final int CHOSEN = 0;
    private static final int DONE = CHOSEN + WORDS;
    private static final int DENIED = DONE + WORDS;
    private static final int WORKING = DENIED + WORDS;
    private static final int STARTED = WORKING + 1;
    private static final int LET_GO = STARTED + 1;
    private static final int GO_ON_AT = LET_GO + 1;
    /** The round over its cleared chunks it is on (low byte), and 256 while one is due. */
    private static final int SWEEP = GO_ON_AT + 2;
    /** How its drops are set (LargeQuarryBlockEntity.Drops' ordinal). */
    private static final int DROPS = SWEEP + 1;
    /** What it seals with (LargeQuarryBlockEntity.Seal's ordinal). */
    private static final int SEAL = DROPS + 1;
    /** The block it seals with now, its dimension's stone as the server works it out: its id, low and high sixteen bits. */
    private static final int SEAL_BLOCK = SEAL + 1;
    /** The items it holds for want of room, in two sixteen-bit pieces (at most what an int holds): under "Done" its screen says them. */
    private static final int HELD = SEAL_BLOCK + 2;
    private static final int MAP_DATA = HELD + 2;

    private final ContainerData map;
    private final @Nullable LargeQuarryBlockEntity quarry;
    private final String ownerName;
    private final boolean mayChange;

    public static void open(Player player, LargeQuarryBlockEntity quarry) {
        Component title = quarry.getName();
        String name = player.level() instanceof ServerLevel level ? quarry.ownerName(level.getServer()) : "";
        boolean may = quarry.mayChange(player);
        BlockPos pos = quarry.getBlockPos();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, quarry, name, may), title), buf -> {
            TecMachineMenu.write(buf, TecLayout.LARGE_QUARRY, pos);
            buf.writeUtf(name);
            buf.writeBoolean(may);
        });
    }

    /** The server's, on {@code quarry} itself. Public for GameTests. */
    public static LargeQuarryMenu server(int containerId, Inventory inventory, LargeQuarryBlockEntity quarry, String ownerName, boolean mayChange) {
        return new LargeQuarryMenu(containerId, inventory, quarry, quarry.discard(), TecMachineMenu.data(quarry), map(quarry), quarry,
                quarry.getBlockPos(), ownerName, mayChange);
    }

    /** The client's: stand-ins for its filter and map (it has no slots). */
    public static LargeQuarryMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        String name = buf.readUtf();
        boolean may = buf.readBoolean();
        return new LargeQuarryMenu(containerId, inventory, new SimpleContainer(0), new SimpleContainer(LargeQuarryBlockEntity.DISCARDS), TecMachineMenu.clientData(),
                new SimpleContainerData(MAP_DATA), null, pos, name, may);
    }

    private LargeQuarryMenu(int containerId, Inventory inventory, Container none, Container discard, ContainerData data, ContainerData map,
            @Nullable LargeQuarryBlockEntity quarry, BlockPos pos, String ownerName, boolean mayChange) {
        super(TecMenus.LARGE_QUARRY.get(), containerId, inventory, TecLayout.LARGE_QUARRY, none, data, quarry, pos, ghosts(discard));
        this.map = map;
        this.quarry = quarry;
        this.ownerName = ownerName;
        this.mayChange = mayChange;
        this.addDataSlots(map);
    }

    private static List<Slot> ghosts(Container discard) {
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < LargeQuarryBlockEntity.DISCARDS; i++) {
            slots.add(new Slot(discard, i, DISCARD_X + i % 2 * 18, DISCARD_Y + i / 2 * 18, Slot.Section.CONTAINER) {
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

    /** The quarry's map, read live as the menu syncs. */
    private static ContainerData map(LargeQuarryBlockEntity quarry) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index < WORKING) {
                    int word = index % WORDS;
                    int bits = 0;
                    for (int i = 0; i < 16; i++) {
                        int cell = word * 16 + i;
                        if (cell < LargeQuarryBlockEntity.CELLS && (index < DONE ? quarry.chosen(cell) : index < DENIED ? quarry.cleared(cell)
                                : quarry.denied(cell))) {
                            bits |= 1 << i;
                        }
                    }
                    return bits;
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
                if (index == DROPS) {
                    return quarry.drops().ordinal();
                }
                if (index == SEAL) {
                    return quarry.seal().ordinal();
                }
                if (index == SEAL_BLOCK || index == SEAL_BLOCK + 1) {
                    int id = BuiltInRegistries.BLOCK.getId(quarry.sealState().getBlock());
                    return index == SEAL_BLOCK ? id & 0xFFFF : id >>> 16;
                }
                if (index == SWEEP) {
                    return Math.min(255, quarry.sweep()) | (quarry.sweepDue() ? 256 : 0);
                }
                if (index == HELD || index == HELD + 1) {
                    int held = (int) Math.min(Integer.MAX_VALUE, quarry.unsent());
                    return index == HELD ? held & 0xFFFF : held >>> 16;
                }
                return index == GO_ON_AT ? quarry.goOnAt() & 0xFFFF : quarry.goOnAt() >>> 16;
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return MAP_DATA;
            }
        };
    }

    private boolean bit(int start, int cell) {
        return cell >= 0 && cell < LargeQuarryBlockEntity.CELLS && (this.map.get(start + cell / 16) >>> cell % 16 & 1) != 0;
    }

    public boolean chosen(int cell) {
        return this.bit(CHOSEN, cell);
    }

    public boolean cleared(int cell) {
        return this.bit(DONE, cell);
    }

    public boolean denied(int cell) {
        return this.bit(DENIED, cell);
    }

    private int count(int start) {
        int count = 0;
        for (int i = 0; i < WORDS; i++) {
            count += Integer.bitCount(this.map.get(start + i) & 0xFFFF);
        }
        return count;
    }

    public int chosenCount() {
        return this.count(CHOSEN);
    }

    public int clearedCount() {
        int count = 0;
        for (int cell = 0; cell < LargeQuarryBlockEntity.CELLS; cell++) {
            if (this.chosen(cell) && this.cleared(cell)) {
                count++;
            }
        }
        return count;
    }

    public boolean started() {
        return this.map.get(STARTED) != 0;
    }

    public boolean letGo() {
        return this.map.get(LET_GO) != 0;
    }

    public int goOnAt() {
        return (this.map.get(GO_ON_AT) & 0xFFFF) | (this.map.get(GO_ON_AT + 1) & 0xFFFF) << 16;
    }

    /** The items it holds for want of room. */
    public int heldItems() {
        return (this.map.get(HELD) & 0xFFFF) | (this.map.get(HELD + 1) & 0xFFFF) << 16;
    }

    /** Whether it has work left: chunks chosen left to dig, or its cleared chunks to go over again. */
    public boolean workLeft() {
        for (int i = 0; i < WORDS; i++) {
            if ((this.map.get(CHOSEN + i) & ~this.map.get(DONE + i) & 0xFFFF) != 0) {
                return true;
            }
        }
        return (this.map.get(SWEEP) & 256) != 0;
    }

    /** The block it seals with now (its dimension's stone, or Fine Glass), as the server has it. */
    public Block sealBlock() {
        return BuiltInRegistries.BLOCK.byId((this.map.get(SEAL_BLOCK) & 0xFFFF) | (this.map.get(SEAL_BLOCK + 1) & 0xFFFF) << 16);
    }

    /** What it seals with. */
    public LargeQuarryBlockEntity.Seal seal() {
        LargeQuarryBlockEntity.Seal[] all = LargeQuarryBlockEntity.Seal.values();
        return all[Math.floorMod(this.map.get(SEAL), all.length)];
    }

    /** How its drops are set. */
    public LargeQuarryBlockEntity.Drops drops() {
        LargeQuarryBlockEntity.Drops[] all = LargeQuarryBlockEntity.Drops.values();
        return all[Math.floorMod(this.map.get(DROPS), all.length)];
    }

    /** The round over its cleared chunks it is on; 0 while it digs, or with none due. */
    public int sweep() {
        return this.map.get(SWEEP) & 0xFF;
    }

    /** The cell it digs now; -1 for none. */
    public int workingCell() {
        return (short) this.map.get(WORKING);
    }

    public String ownerName() {
        return this.ownerName;
    }

    public boolean mayChange() {
        return this.mayChange;
    }

    public boolean isDiscard(Slot slot) {
        return slot.index >= DISCARD_SLOT && slot.index < DISCARD_SLOT + LargeQuarryBlockEntity.DISCARDS;
    }

    /** The button that chooses (or lets go) the rectangle of the map between two cells. */
    public static int rect(int from, int to, boolean dig) {
        int side = LargeQuarryBlockEntity.SIDE;
        return RECT | (dig ? 1 << 28 : 0) | from % side << 21 | from / side << 14 | to % side << 7 | to / side;
    }

    /** On the client, a rectangle just chosen or let go, shown at once rather than a round trip later. */
    public void predict(int from, int to, boolean dig) {
        if (this.quarry != null) {
            return;
        }
        int side = LargeQuarryBlockEntity.SIDE;
        for (int z = Math.min(from / side, to / side); z <= Math.max(from / side, to / side); z++) {
            for (int x = Math.min(from % side, to % side); x <= Math.max(from % side, to % side); x++) {
                int cell = z * side + x;
                if (cell == LargeQuarryBlockEntity.CENTRE) {
                    continue;
                }
                int bit = 1 << cell % 16;
                int chosen = CHOSEN + cell / 16;
                int now = this.map.get(chosen) & 0xFFFF;
                if (((now & bit) != 0) == dig) {
                    // as the server has it, nothing changes: a chunk chosen and cleared stays shown cleared (the server
                    // sends nothing for it, its values unchanged, and it read "0 / 1,088" over 24 cleared)
                    continue;
                }
                this.map.set(chosen, dig ? now | bit : now & ~bit);
                int done = DONE + cell / 16;
                this.map.set(done, this.map.get(done) & 0xFFFF & ~bit);
            }
        }
    }

    /** A plain click on a filter slot sets it to one of what is held, or clears it; its owner's only, as the Quarry's. */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= DISCARD_SLOT && slotIndex < DISCARD_SLOT + LargeQuarryBlockEntity.DISCARDS) {
            // its owner's as the server has it now, not as when the screen was opened (one of no owner may be chosen since)
            if (input == ContainerInput.PICKUP && (this.quarry != null ? this.quarry.mayChange(player) : this.mayChange)) {
                ItemStack carried = this.getCarried();
                this.slots.get(slotIndex).set(dev.nooktech.GhostSlots.of(carried, player.level().registryAccess()));
            }
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    /** Start and Stop, and the map's choices - its owner's only. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == START || id == STOP) {
            if (this.quarry == null || !this.quarry.mayChange(player)) {
                return false;
            }
            return id == STOP ? this.quarry.halt() : this.quarry.start();
        }
        if (id == NEXT_DROPS) {
            // its owner's, at any time: the next block it digs is worked out the new way
            if (this.quarry == null || !this.quarry.mayChange(player)) {
                return this.quarry == null ? false : this.refused();
            }
            this.quarry.nextDrops();
            return true;
        }
        if (id == NEXT_SEAL) {
            // its owner's, and in creative mode only, either way: Fine Glass is a builder's finish, not a block a survival
            // player has from nothing (the user, 2026-12-09: 「クリエ限定でガラスも選べる」)
            if (this.quarry == null) {
                return false;
            }
            if (!this.quarry.mayChange(player) || !player.isCreative()) {
                return this.refused();
            }
            this.quarry.nextSeal();
            return true;
        }
        boolean rect = (id & RECT) != 0;
        boolean all = id == ALL_ON || id == ALL_OFF || id == CLEAR_OF_MACHINES;
        if (!rect && !all) {
            if (id == BUTTON_REDSTONE && (this.quarry == null || !this.quarry.mayChange(player))) {
                // its redstone mode its owner's too: another's click would hold its whole dig (the 2026-12-04 review)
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
            dev.nooktech.chunk.PlayerMachines.Picked picked = player.level() instanceof ServerLevel server
                    ? this.quarry.chooseClear(server) : dev.nooktech.chunk.PlayerMachines.Picked.NOTHING;
            changed = picked != dev.nooktech.chunk.PlayerMachines.Picked.NOTHING;
            chose = picked == dev.nooktech.chunk.PlayerMachines.Picked.CHOSE;
        } else if (rect) {
            boolean dig = (id >> 28 & 1) != 0;
            changed = this.quarry.chooseRect(id >> 21 & 127, id >> 14 & 127, id >> 7 & 127, id & 127, dig);
            chose = changed && dig;
        } else {
            changed = id == ALL_ON ? this.quarry.chooseAll() : this.quarry.clearAll();
            chose = changed && id == ALL_ON;
        }
        if (chose && this.quarry.owner() == null) {
            this.quarry.setOwner(DrawRights.ownerOf(player));
        }
        return changed || this.refused();
    }

    /** A click the server did not take: what the client showed at once is put back as the server holds it. */
    private boolean refused() {
        if (this.quarry != null) {
            this.sendAllDataToRemote();
        }
        return false;
    }
}
