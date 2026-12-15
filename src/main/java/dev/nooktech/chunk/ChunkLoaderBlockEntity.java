package dev.nooktech.chunk;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecServerConfig;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.NookworksConfig;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Chunk Loader (チャンクローダー): keeps loaded the chunks chosen on its screen, in a square round its own chunk as wide
 * as the speed gear fitted in it lets it reach ({@link #reachOf}: 3 x 3 with none, 5 x 5 gold, 7 x 7 diamond, 9 x 9
 * netherite, 11 x 11 velarium - its map always shows the whole 11 x 11, what lies beyond its reach dimmed), while it has
 * power - {@link TecServerConfig#energyPerChunk} a chunk a tick (5 FE by default, an eighth of Nookworks' Generator's 40
 * for each), its own chunk counted. Its own chunk is kept whenever it keeps any, so it is always there to let them go: when
 * its power runs out, redstone stops it, it is broken, or (by the server's setting) its owner leaves. Once it has let go
 * for want of power it starts again only with a second's worth stored, so a supply a little short of its draw does not
 * have it take and drop its chunks every other tick.
 * <p>
 * A chunk chosen beyond its reach (its gear taken out, or a smaller one fitted) stays chosen but is not kept, and is kept
 * again when a gear reaching it goes back in. The gear goes in and out by hand (its screen, or a click on it with the
 * gear), as the other machines' gears do: nothing through a face.
 * <p>
 * It is its owner's (who set it down, as Nookworks' machines are, DrawRights): only they choose its chunks, and its chunks
 * count against their allowance ({@link TecServerConfig#chunksPerPlayer}), all their loaders together. Over it, a loader
 * keeps the chunks nearest it that fit and says so. One with no owner (set down by a machine) keeps nothing until a player
 * chooses a chunk on its screen, and is theirs from then on.
 */
public class ChunkLoaderBlockEntity extends TecMachineBlockEntity implements dev.nookworks.carry.CarryAware {
    /** Chunks out from its own each way at the most (a velarium gear's reach): its map, {@link #SIDE} by {@link #SIDE}. */
    public static final int RADIUS = 5;
    public static final int SIDE = RADIUS * 2 + 1;
    public static final int CELLS = SIDE * SIDE;
    /** The cell of its own chunk, in the middle: always chosen. */
    public static final int CENTRE = CELLS / 2;
    /** Chunks out from its own each way with no gear fitted: 3 x 3. */
    public static final int BARE_REACH = 1;
    /** Its one slot: the speed gear's fitting. */
    public static final int GEAR = 0;
    public static final int CAPACITY = 100_000;
    /** What it takes in a tick: its whole square's draw at eight times the default cost, with room to fill its store. */
    public static final int MAX_INSERT = 5_000;
    /** The seconds' worth it must have stored to start keeping again after it let go for want of power. */
    public static final int START_TICKS = 20;
    private static final int[] NO_SLOTS = {};

    /** The cells chosen, bit {@code i} for cell {@code i} (row by row from the north-west); its own always among them. */
    private final BitSet chosen = only(CENTRE);
    /** The chunks it holds tickets for now. */
    private final LongSet granted = new LongOpenHashSet();
    /** Not yet ticked since it was loaded: its own chunk may hold a ticket its owner's coming back left to wake it. */
    private boolean fresh = true;
    private boolean asleep;
    /** Put to sleep for want of its owner's allowance (none of it left, not even for its own chunk). Not saved: its sleep is. */
    private boolean overCap;
    /** The power its chosen chunks draw (or would), for its screen and Jade. */
    private int rate;
    /** The chunks its owner's loaders keep, this one with the others, each once, as last counted. */
    private int ownerKept;

    public ChunkLoaderBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.CHUNK_LOADER.get(), pos, state, GEAR + 1, capacity(), maxInsert(), 0);
    }

    /**
     * What it holds and takes in, as the server's power a chunk asks: at the default the plain figures, at a dearer one
     * enough to start and to keep its whole square - at ten times the default a velarium-geared one drew more than it could
     * take in, and let go and started again every few seconds (the review of 2026-12-14). By the setting as it is placed or loaded.
     */
    private static int capacity() {
        return Math.max(CAPACITY, START_TICKS * cost(CELLS));
    }

    private static int maxInsert() {
        return Math.max(MAX_INSERT, 2 * TecServerConfig.energyPerChunk() * CELLS);
    }

    private static BitSet only(int cell) {
        BitSet cells = new BitSet(CELLS);
        cells.set(cell);
        return cells;
    }

    @Override
    public TecLayout layout() {
        return TecLayout.CHUNK_LOADER;
    }

    /**
     * The power {@code chunks} kept chunks draw a tick, by the server's settings: standing draws follow Nookworks' energy use alone, as the Data Bank's does: divided by its work time as a job's
     * share is, they grew cheaper as machines were set slower (r21 review, T08-3, D10-6).
     */
    public static int cost(int chunks) {
        return (int) Math.ceil(TecServerConfig.energyPerChunk() * chunks * MachineTuning.factor(NookworksConfig.MACHINE_ENERGY));
    }

    /**
     * How many chunks out from its own each way a loader reaches with {@code gear} fitted (null for none): one more for
     * each doubling of the gear's pace - 1 bare (3 x 3), 2 gold, 3 diamond, 4 netherite, 5 velarium (11 x 11).
     */
    public static int reachOf(@Nullable SpeedGear gear) {
        if (gear == null) {
            return BARE_REACH;
        }
        int doublings = (int) Math.round(Math.log(Math.max(1.0, gear.speed())) / Math.log(2));
        return Math.clamp(BARE_REACH + doublings, BARE_REACH, RADIUS);
    }

    /** How many chunks out from its own each way it reaches now, by the gear fitted. */
    public int reach() {
        return reachOf(SpeedGear.of(this.items.get(GEAR)));
    }

    /** How many chunks out from the middle cell {@code cell} lies, the farther way: within a reach of that or more. */
    public static int ring(int cell) {
        return Math.max(Math.abs(cell % SIDE - RADIUS), Math.abs(cell / SIDE - RADIUS));
    }

    /** The chunk of cell {@code cell} for a loader at {@code pos}. */
    public static ChunkPos chunkOf(BlockPos pos, int cell) {
        return new ChunkPos((pos.getX() >> 4) + cell % SIDE - RADIUS, (pos.getZ() >> 4) + cell / SIDE - RADIUS);
    }

    /** The cell of {@code chunk} for a loader at {@code pos}; -1 outside its map. */
    public static int cellOf(BlockPos pos, long chunk) {
        int dx = ChunkPos.getX(chunk) - (pos.getX() >> 4) + RADIUS;
        int dz = ChunkPos.getZ(chunk) - (pos.getZ() >> 4) + RADIUS;
        return dx < 0 || dz < 0 || dx >= SIDE || dz >= SIDE ? -1 : dz * SIDE + dx;
    }

    /** What slot {@code slot} takes, as the client knows it too (SlotRules): a speed gear in its fitting. */
    public static boolean takes(int slot, ItemStack stack) {
        return slot == GEAR && SpeedGear.of(stack) != null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    /** Its gear goes in and out by hand, as the other machines' do: nothing through a face. */
    @Override
    public int[] getSlotsForFace(Direction side) {
        return NO_SLOTS;
    }

    /** Woken by its owner's coming back (ChunkLoaders.wake): its next tick lets go of a ticket that may wake it. */
    void woken() {
        this.fresh = true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChunkLoaderBlockEntity loader) {
        loader.tick((ServerLevel) level, pos);
    }

    private void tick(ServerLevel level, BlockPos pos) {
        if (this.fresh) {
            // a ticket left on its own chunk to wake it (ChunkLoaders.wake): let go of, then taken again below if wanted
            this.fresh = false;
            ChunkLoaders.TICKETS.forceChunk(level, pos, pos.getX() >> 4, pos.getZ() >> 4, false, false);
            this.granted.remove(ChunkPos.pack(pos));
        }
        LongSet wanted = new LongOpenHashSet();
        TecStatus status = this.decide(level, pos, wanted);
        this.reconcile(level, pos, wanted);
        this.setStatus(status);
        if (status == TecStatus.OVER_CAP && !this.granted.isEmpty()) {
            this.status = MachineStatus.RUNNING; // its lamp lit for what it does keep
        }
        this.showLamp(level, pos);
    }

    /**
     * What it keeps this tick, into {@code wanted}, paid for; and what it found. Under its owner's allowance its chosen
     * chunks are taken nearest first: one another loader of theirs keeps already costs the allowance nothing (it is
     * counted once), the rest one each while any is left. Without its own chunk it keeps none.
     */
    private TecStatus decide(ServerLevel level, BlockPos pos, LongSet wanted) {
        List<ChunkPos> chosen = this.chosenChunks(pos);
        this.rate = cost(chosen.size());
        UUID owner = this.owner;
        if (owner == null) {
            this.ownerKept = 0;
            return TecStatus.NO_OWNER;
        }
        Map<ResourceKey<Level>, LongSet> others = ChunkLoaders.heldByOthers(owner, this);
        int othersUsed = 0;
        for (LongSet held : others.values()) {
            othersUsed += held.size();
        }
        this.ownerKept = othersUsed;
        MinecraftServer server = level.getServer();
        if (TecServerConfig.ownerOnline() && server.getPlayerList().getPlayer(owner) == null) {
            // the list asked as well as its own flag: a wake while its owner is still away (wakeAll, on a change of the
            // settings) took it off the list, and it must sign up again or never be woken by their coming back (U7-1)
            if (!this.asleep || !ChunkLoaders.asleep(level, pos)) {
                this.asleep = true;
                ChunkLoaders.sleep(level, pos, owner);
            }
            return TecStatus.OWNER_AWAY;
        }
        if (this.asleep) {
            this.asleep = false;
            ChunkLoaders.unsleep(level, pos);
        }
        if (!this.redstoneAllows()) {
            return TecStatus.REDSTONE;
        }
        int cap = TecServerConfig.chunksPerPlayer();
        // what the others keep already is free to share - unless they keep more than the allowance (lowered under them):
        // then nothing is, or two loaders keeping the same chunks would each hold the other's up, over it for ever
        LongSet here = othersUsed > cap ? LongSets.EMPTY_SET : others.getOrDefault(level.dimension(), LongSets.EMPTY_SET);
        int used = othersUsed;
        LongSet take = new LongOpenHashSet();
        for (ChunkPos chunk : chosen) {
            if (here.contains(chunk.pack())) {
                take.add(chunk.pack());
            } else if (used < cap) {
                take.add(chunk.pack());
                used++;
            } else if (take.isEmpty()) {
                break; // not even its own chunk, the first: it keeps none
            }
        }
        if (take.isEmpty()) {
            // nothing of the allowance left for it, not even its own chunk: it lets go of all and is put to sleep, to be
            // woken (a ticket on its own chunk) when one of its owner's loaders lets go of a chunk (reconcile)
            this.overCap = true;
            if (!ChunkLoaders.asleep(level, pos)) {
                ChunkLoaders.sleep(level, pos, owner);
            }
            return TecStatus.OVER_CAP;
        }
        if (this.overCap) {
            this.overCap = false;
            ChunkLoaders.unsleep(level, pos);
        }
        int cost = cost(take.size());
        this.rate = cost;
        // a start's store no more than it can hold, so a dear setting never leaves the whole square unable to start
        if (this.energyStored() < (this.granted.isEmpty() ? Math.min(cost * START_TICKS, (int) this.energy().getCapacityAsLong()) : cost)) {
            return TecStatus.NO_POWER;
        }
        this.addEnergy(-cost);
        wanted.addAll(take);
        this.ownerKept = used;
        return take.size() < chosen.size() ? TecStatus.OVER_CAP : TecStatus.KEEPING;
    }

    /**
     * The chunks chosen within its reach, nearest its own first (its own the very first): the order they are kept in
     * under the allowance.
     */
    List<ChunkPos> chosenChunks(BlockPos pos) {
        int reach = this.reach();
        List<Integer> cells = new ArrayList<>();
        for (int cell = this.chosen.nextSetBit(0); cell >= 0; cell = this.chosen.nextSetBit(cell + 1)) {
            if (ring(cell) <= reach) {
                cells.add(cell);
            }
        }
        cells.sort(Comparator.comparingInt(ChunkLoaderBlockEntity::distance).thenComparingInt(cell -> cell));
        return cells.stream().map(cell -> chunkOf(pos, cell)).toList();
    }

    /** How far cell {@code cell} is from the middle, squared: rings kept from the inside out, the corners last. */
    private static int distance(int cell) {
        int dx = cell % SIDE - RADIUS;
        int dz = cell / SIDE - RADIUS;
        return dx * dx + dz * dz;
    }

    /** Takes tickets for what it wants and does not hold, lets go of what it holds and does not want. */
    private void reconcile(ServerLevel level, BlockPos pos, LongSet wanted) {
        if (this.granted.equals(wanted)) {
            return;
        }
        boolean freed = false;
        for (long chunk : this.granted) {
            if (!wanted.contains(chunk)) {
                ChunkLoaders.TICKETS.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
                freed = true;
            }
        }
        // let go by the operator, it has no owner by now: the allowance freed is still the one it was released from
        UUID owner = this.owner != null ? this.owner : this.releasedFrom;
        this.releasedFrom = null;
        if (freed && owner != null && (!TecServerConfig.ownerOnline() || level.getServer().getPlayerList().getPlayer(owner) != null)) {
            // some of its owner's allowance freed: their loaders put to sleep over it wake and take what they can now (one
            // that finds none goes back to sleep having let go of nothing, so this never wakes them over and over)
            ChunkLoaders.wake(level.getServer(), owner);
        }
        for (long chunk : wanted) {
            if (!this.granted.contains(chunk)) {
                ChunkLoaders.TICKETS.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true, false);
            }
        }
        this.granted.clear();
        this.granted.addAll(wanted);
    }

    /** The tickets the world's save held for it as it opened (ChunkLoaders): its own, kept or let go of on its next tick. */
    void adopt(LongSet chunks) {
        this.granted.addAll(chunks);
    }

    /** The chunks it keeps loaded now. */
    public int keptCount() {
        return this.granted.size();
    }

    /** The chunks it keeps loaded now, to be read and not changed (its owner's other loaders count them: ChunkLoaders). */
    public LongSet keptChunks() {
        return LongSets.unmodifiable(this.granted);
    }

    /** Whether it keeps {@code chunk} loaded now. */
    public boolean keeps(ChunkPos chunk) {
        return this.granted.contains(chunk.pack());
    }

    /** The chunks it keeps now, as cells (bit {@code i} for cell {@code i}). */
    public BitSet keptCells() {
        BitSet cells = new BitSet(CELLS);
        for (long chunk : this.granted) {
            int cell = cellOf(this.worldPosition, chunk);
            if (cell >= 0) {
                cells.set(cell);
            }
        }
        return cells;
    }

    /** The cells chosen, a copy (bit {@code i} for cell {@code i}), those beyond its reach too. */
    public BitSet chosenCells() {
        return (BitSet) this.chosen.clone();
    }

    /** The chunks chosen within its reach: those it would keep, its allowance and power allowing. */
    public int chosenCount() {
        int reach = this.reach();
        int count = 0;
        for (int cell = this.chosen.nextSetBit(0); cell >= 0; cell = this.chosen.nextSetBit(cell + 1)) {
            if (ring(cell) <= reach) {
                count++;
            }
        }
        return count;
    }

    /**
     * The chunks its owner's loaders keep, this one with the others, a chunk two of them share once - the count held
     * against their allowance - as it last counted them.
     */
    public int ownerKept() {
        return this.ownerKept;
    }

    /**
     * Chooses cell {@code cell} to keep, or not; its own chunk's always kept. A cell beyond its reach is not chosen anew,
     * but one chosen before may be let go of. Whether that changed anything.
     */
    public boolean choose(int cell, boolean keep) {
        if (cell < 0 || cell >= CELLS || cell == CENTRE || this.chosen.get(cell) == keep || keep && ring(cell) > this.reach()) {
            return false;
        }
        this.chosen.set(cell, keep);
        this.setChanged();
        return true;
    }

    /**
     * Every cell within its reach chosen at once, its screen's All on (the user, 2026-11-14: 「「全部オン」「全部オフ」の
     * ボタンが欲しいな」): beyond its owner's allowance too, the chunks over it waiting as when chosen one by one. Whether that
     * changed anything.
     */
    public boolean chooseAll() {
        boolean changed = false;
        for (int cell = 0; cell < CELLS; cell++) {
            changed |= this.choose(cell, true);
        }
        return changed;
    }

    /** Every chosen cell let go at once, beyond its reach too - its own chunk kept - its screen's All off. Whether that changed anything. */
    public boolean clearAll() {
        boolean changed = false;
        for (int cell = 0; cell < CELLS; cell++) {
            changed |= this.choose(cell, false);
        }
        return changed;
    }

    /** Its map's last look by machines, kept a second (PlayerMachines.Looks). */
    private final PlayerMachines.Looks looks = new PlayerMachines.Looks();

    /**
     * Only the chunks within its reach that hold a player's machine chosen (its Settings tab; the user, 2026-11-14: a
     * chest, a hopper, a crafting table set down by a player counts, not a dungeon's chest - PlayerMachines), those
     * within it that hold none let go, its own kept. A chunk not loaded, which cannot be looked into, and one chosen
     * beyond its reach are left as they are (the self-review of 2026-11-15: let go, a far choice kept for a bigger gear
     * was lost, and a farm's chunk out of sight).
     */
    public PlayerMachines.Picked chooseMachines(ServerLevel level) {
        boolean chose = false;
        boolean letGo = false;
        int reach = this.reach();
        PlayerMachines.Found[] looked = this.looks.of(level, CELLS, reach, cell -> {
            if (cell == CENTRE || ring(cell) > reach) {
                return null;
            }
            ChunkPos chunk = chunkOf(this.worldPosition, cell);
            return PlayerMachines.in(level, chunk.x() << 4, chunk.z() << 4, (chunk.x() << 4) + 15, (chunk.z() << 4) + 15, level.getMinY(), level.getMaxY());
        });
        for (int cell = 0; cell < CELLS; cell++) {
            PlayerMachines.Found found = looked[cell];
            if (found == PlayerMachines.Found.SOME) {
                chose |= this.choose(cell, true);
            } else if (found == PlayerMachines.Found.NONE) {
                letGo |= this.choose(cell, false);
            }
        }
        return PlayerMachines.Picked.of(chose, letGo);
    }

    /**
     * Let go by the server's operator (ChunkCommands): its choice back to its own chunk and its owner gone, so it keeps
     * none - as one set down by no player - until a player chooses its chunks on its screen, and so owns it again. The
     * owner it had is kept till its next tick lets its chunks go, whose freeing wakes that owner's loaders put to sleep
     * over their allowance, as a loader broken or run down does (the self-check of 2026-11-28: they slept on till the
     * owner came back).
     */
    public void release() {
        if (this.owner != null) {
            this.releasedFrom = this.owner;
        }
        this.chosen.clear();
        this.chosen.set(CENTRE);
        this.setOwner(null);
        this.setChanged();
    }

    /** The owner an operator's release took from it, until its next tick has let its chunks go (not saved: a restart wakes all). */
    private @Nullable UUID releasedFrom;

    /** Whether {@code player} may choose its chunks: its owner, or anyone while it has none (who then owns it). */
    public boolean mayChange(Player player) {
        return this.owner == null ? DrawRights.ownerOf(player) != null : this.owner.equals(player.getUUID());
    }

    /** Its owner's name as the server knows it; empty for none. */
    public String ownerName(MinecraftServer server) {
        if (this.owner == null) {
            return "";
        }
        Player online = server.getPlayerList().getPlayer(this.owner);
        if (online != null) {
            return online.getGameProfile().name();
        }
        return server.services().nameToIdCache().get(this.owner).map(NameAndId::name).orElse("?");
    }

    /** Its own screen: the chunk map. */
    @Override
    public void openScreen(Player player) {
        ChunkLoaderMenu.open(player, this);
    }

    @Override
    public int guiEnergyRate() {
        return this.rate;
    }

    /** Its status, the chunks it keeps of those chosen, how far it reaches and the gear fitted, as Jade reads it. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        lines.accept(Component.translatable("gui.nooktech.chunk_loader.jade", this.keptCount(), this.chosenCount()).withColor(TecText.QUIET));
        int side = this.reach() * 2 + 1;
        lines.accept(Component.translatable("gui.nooktech.chunk_loader.jade.reach", side).withColor(TecText.QUIET));
        ItemStack gear = this.items.get(GEAR);
        if (!gear.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", gear.getHoverName()).withColor(TecText.QUIET));
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) {
            ChunkLoaders.loaded(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel) { // a client's copy goes on the client's thread, and was never on the list
            ChunkLoaders.unloaded(this);
        }
    }

    /** Broken, it lets go of every chunk it kept, and is no longer waiting for its owner. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            this.letGoAll(server, pos);
        }
    }

    /**
     * Carried off (Nookworks' carried blocks: the Hand Truck, a rope), it lets go of every chunk it kept, as when broken
     * - its tickets are its place's. Its choice goes with it: set down, it keeps the same chunks round its new place (its
     * map is drawn round its own chunk) from its first tick there.
     */
    @Override
    public void beforeCarried(ServerLevel level) {
        this.letGoAll(level, this.worldPosition);
    }

    private void letGoAll(ServerLevel level, BlockPos pos) {
        this.reconcile(level, pos, new LongOpenHashSet());
        ChunkLoaders.unsleep(level, pos);
        ChunkLoaders.unloaded(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putIntArray("chunks", this.chosen.stream().toArray());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.chosen.clear();
        for (int cell : input.getIntArray("chunks").orElse(new int[0])) {
            if (cell >= 0 && cell < CELLS) {
                this.chosen.set(cell);
            }
        }
        this.chosen.set(CENTRE);
    }
}
