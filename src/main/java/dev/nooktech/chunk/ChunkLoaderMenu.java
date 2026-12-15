package dev.nooktech.chunk;

import java.util.BitSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecServerConfig;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;

/**
 * The Chunk Loader's screen: the add-on's machine screen ({@link TecLayout#CHUNK_LOADER}: its power, status, redstone
 * mode and its speed gear's fitting) and its chunk map, the cells chosen, the chunks kept and how far it reaches sent as
 * numbers beside the machine's. A cell is chosen or cleared by a button press of its own ({@link #CHOOSE} or
 * {@link #CLEAR} + its number), taken only from its owner - or from anyone while it has none, who then owns it; and every
 * cell within reach chosen, or every cell let go, by its All on and All off ({@link #ALL_ON}, {@link #ALL_OFF}). Its
 * owner's name, and whether this player may choose, are told as it opens.
 */
public class ChunkLoaderMenu extends TecMachineMenu {
    public static final int CHOOSE = 200;
    public static final int CLEAR = 400;
    public static final int ALL_ON = 600;
    public static final int ALL_OFF = 601;
    /** Only the chunks within reach that hold a player's machine (ChunkLoaderBlockEntity#chooseMachines). */
    public static final int MACHINES = 602;
    /** Sixteen cells a number: a map's cells in this many. */
    private static final int PIECES = (ChunkLoaderBlockEntity.CELLS + 15) / 16;
    private static final int CHOSEN = 0;
    private static final int KEPT = CHOSEN + PIECES;
    private static final int OWNER_KEPT = KEPT + PIECES;
    private static final int ALLOWANCE = OWNER_KEPT + 1;
    private static final int REACH = ALLOWANCE + 1;
    private static final int MAP_DATA = REACH + 1;

    private final ContainerData map;
    private final @Nullable ChunkLoaderBlockEntity loader;
    private final String ownerName;
    private final boolean mayChange;

    /** Opens the screen of {@code loader} for {@code player}. */
    public static void open(Player player, ChunkLoaderBlockEntity loader) {
        Component title = loader.getName();
        String name = player.level() instanceof ServerLevel level ? loader.ownerName(level.getServer()) : "";
        boolean may = loader.mayChange(player);
        BlockPos pos = loader.getBlockPos();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, loader, name, may), title), buf -> {
                    TecMachineMenu.write(buf, TecLayout.CHUNK_LOADER, pos);
                    buf.writeUtf(name);
                    buf.writeBoolean(may);
                });
    }

    /** The server's menu of {@code loader}, its owner named {@code ownerName}, for a player who may choose or not. */
    public static ChunkLoaderMenu server(int containerId, Inventory inventory, ChunkLoaderBlockEntity loader, String ownerName, boolean mayChange) {
        return new ChunkLoaderMenu(containerId, inventory, TecMachineMenu.data(loader), map(loader), loader, loader.getBlockPos(), ownerName, mayChange);
    }

    public static ChunkLoaderMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        String name = buf.readUtf();
        boolean may = buf.readBoolean();
        SimpleContainerData map = new SimpleContainerData(MAP_DATA);
        map.set(REACH, ChunkLoaderBlockEntity.BARE_REACH);
        return new ChunkLoaderMenu(containerId, inventory, TecMachineMenu.clientData(), map, null, pos, name, may);
    }

    private ChunkLoaderMenu(int containerId, Inventory inventory, ContainerData data, ContainerData map, @Nullable ChunkLoaderBlockEntity loader,
            BlockPos pos, String ownerName, boolean mayChange) {
        super(TecMenus.CHUNK_LOADER.get(), containerId, inventory, TecLayout.CHUNK_LOADER,
                loader != null ? loader : TecMachineMenu.clientSlots(TecLayout.CHUNK_LOADER, inventory.player.level().recipeAccess()), data,
                loader, pos, List.of());
        this.map = map;
        this.loader = loader;
        this.ownerName = ownerName;
        this.mayChange = mayChange;
        this.addDataSlots(map);
    }

    /**
     * The loader's map, read live as the menu syncs: the cells chosen and the cells kept, each in sixteen-bit pieces; its
     * owner's chunks (all their loaders', each once), the allowance, and its reach.
     */
    private static ContainerData map(ChunkLoaderBlockEntity loader) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index < OWNER_KEPT) {
                    BitSet cells = index < KEPT ? loader.chosenCells() : loader.keptCells();
                    int start = (index < KEPT ? index - CHOSEN : index - KEPT) * 16;
                    long[] words = cells.get(start, start + 16).toLongArray();
                    return words.length == 0 ? 0 : (int) (words[0] & 0xFFFF);
                }
                return switch (index) {
                    case OWNER_KEPT -> loader.ownerKept();
                    case ALLOWANCE -> TecServerConfig.chunksPerPlayer();
                    default -> loader.reach();
                };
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
        return cell >= 0 && cell < ChunkLoaderBlockEntity.CELLS && (this.map.get(start + cell / 16) >>> cell % 16 & 1) != 0;
    }

    /** Whether cell {@code cell} is chosen (beyond its reach too). */
    public boolean chosen(int cell) {
        return this.bit(CHOSEN, cell);
    }

    public boolean kept(int cell) {
        return this.bit(KEPT, cell);
    }

    /** How many chunks out from its own each way it reaches now, by its gear. */
    public int reach() {
        return Math.clamp(this.map.get(REACH), ChunkLoaderBlockEntity.BARE_REACH, ChunkLoaderBlockEntity.RADIUS);
    }

    /** Whether cell {@code cell} lies within its reach now. */
    public boolean inReach(int cell) {
        return ChunkLoaderBlockEntity.ring(cell) <= this.reach();
    }

    /** The chunks chosen within its reach: those it would keep. */
    public int chosenCount() {
        int count = 0;
        for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
            if (this.chosen(cell) && this.inReach(cell)) {
                count++;
            }
        }
        return count;
    }

    public int keptCount() {
        int count = 0;
        for (int cell = 0; cell < ChunkLoaderBlockEntity.CELLS; cell++) {
            if (this.kept(cell)) {
                count++;
            }
        }
        return count;
    }

    /** The chunks its owner's loaders keep, this one with the others, a chunk they share once. */
    public int ownerKept() {
        return this.map.get(OWNER_KEPT);
    }

    /** The chunks one player's loaders may keep, by the server's setting. */
    public int allowance() {
        return this.map.get(ALLOWANCE);
    }

    /** Its owner's name; empty for none. */
    public String ownerName() {
        return this.ownerName;
    }

    /** Whether this player may choose its chunks. */
    public boolean mayChange() {
        return this.mayChange;
    }

    /** On the client, a cell just chosen or cleared, shown at once rather than a round trip later. */
    public void predict(int cell, boolean keep) {
        if (this.loader == null) {
            int index = CHOSEN + cell / 16;
            int bit = 1 << cell % 16;
            int now = this.map.get(index) & 0xFFFF;
            this.map.set(index, keep ? now | bit : now & ~bit);
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        boolean choose = id >= CHOOSE && id < CHOOSE + ChunkLoaderBlockEntity.CELLS || id == ALL_ON || id == MACHINES;
        boolean clear = id >= CLEAR && id < CLEAR + ChunkLoaderBlockEntity.CELLS || id == ALL_OFF;
        if (!choose && !clear) {
            if (id == BUTTON_REDSTONE && (this.loader == null || !this.loader.mayChange(player))) {
                // its redstone mode its owner's too, as the quarries' are: turned by another, it let every chunk go
                return this.loader != null && this.refused();
            }
            return super.clickMenuButton(player, id);
        }
        if (this.loader == null || !this.loader.mayChange(player)) {
            return this.refused();
        }
        boolean changed;
        boolean chose;
        if (id == MACHINES) {
            dev.nooktech.chunk.PlayerMachines.Picked picked = player.level() instanceof net.minecraft.server.level.ServerLevel server
                    ? this.loader.chooseMachines(server) : dev.nooktech.chunk.PlayerMachines.Picked.NOTHING;
            changed = picked != dev.nooktech.chunk.PlayerMachines.Picked.NOTHING;
            chose = picked == dev.nooktech.chunk.PlayerMachines.Picked.CHOSE;
        } else {
            changed = id == ALL_ON ? this.loader.chooseAll() : id == ALL_OFF ? this.loader.clearAll()
                    : this.loader.choose(id - (choose ? CHOOSE : CLEAR), choose);
            chose = changed && choose;
        }
        if (chose) {
            // one of no owner is the first chooser's - only a choice that chose something: All off, or All on with
            // nothing left to choose, pressed on one of no owner claims nothing (the self-review of 2026-11-14)
            if (this.loader.owner() == null) {
                this.loader.setOwner(DrawRights.ownerOf(player));
            }
            TecTriggers.did(player, TecTriggers.CHUNK_CHOSEN);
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
        if (this.loader != null) {
            this.sendAllDataToRemote();
        }
        return false;
    }
}
