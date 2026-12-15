package dev.nooktech.ropeway;

import dev.nookworks.feature.DrawRights;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.packing.BaleContents;
import dev.nooktech.packing.BalerBlockEntity;
import dev.nooktech.packing.Bales;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A Ropeway Station's foot: the terminal of a line. Things to send go into its nine slots of cargo - by hand, from a
 * hopper, a Long Hopper or a belt at its top or sides - and are loaded into the gondola waiting at its wheel; what a
 * gondola brings goes into its nine slots of received, handed down into a container under it, or taken by a hopper there.
 * It keeps its one cable and, once the line from it reaches another station, the whole line ({@link #line}), read as the
 * line was finished, so a gondola leaving knows its way however far the line's other end is.
 * <p>
 * Its power drives the line: {@link #FE_PER_TICK} FE a tick for each gondola running, drawn from the station it left,
 * or else from the other end - one station on power is enough, as one drive terminal turns a real haul rope. A gondola
 * with no power anywhere waits where it is. Its lamp is lit, and its bull wheel turns, while one of its line's gondolas
 * runs. A redstone pulse sends the gondola at its wheel at once; its redstone setting holds cargo back (riders still go).
 * <p>
 * With a Nookworks Baler working beside it ({@link #baler}: the add-on's machine, packing.BalerBlockEntity), it bales
 * what it loads: one kind of item a Cargo Bale, up to eight stacks, topping up a bale of that kind in the gondola before
 * it starts another, each new one tied with an Iron Wire from the Baler's slot, as far as the Baler has the power. With
 * no wire or no power it loads loose. And it opens the bales a gondola hands in, as far as its received slots have room
 * and the Baler the power, the gondola waiting meanwhile as for any cargo it has no room for. Without a Baler, a bale is
 * cargo like any other (dev.nooktech.packing.Bales). The Baler draws on its power when no cable keeps it full
 * ({@link #lendToBaler}).
 */
public class RopewayStationBlockEntity extends TecMachineBlockEntity implements RopewayNode {
    public static final int SEND = 9;
    public static final int FIRST_RECEIVED = SEND;
    public static final int RECEIVED = 9;
    public static final int FE_PER_TICK = 20;
    public static final int CAPACITY = 20_000;
    public static final int MAX_INSERT = 1_000;
    /** How long a gondola's report keeps the station's status: its running, power wanted, a gondola at its wheel. */
    private static final int REPORT = 10;
    /** How often it looks along its line (the loaded part of it) for a cable gone. */
    private static final int LOOK_EVERY = 40;
    private static final int[] FROM_ABOVE_AND_SIDES = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] FROM_BELOW = {9, 10, 11, 12, 13, 14, 15, 16, 17};

    private final List<BlockPos> links = new ArrayList<>();
    /** The whole line from here to the station at its other end, or null while it reaches none. Saved. */
    private @Nullable List<BlockPos> line;
    private long lastRunning = -REPORT;
    private long lastNoPower = -REPORT;
    private long lastDocked = -REPORT;
    private boolean dockedLoading;
    private int rate;
    /**
     * Whether Iron Wire it kept in its cargo to tie bales, before the Baler kept its own (0.5.0), has been moved into the
     * Baler beside it ({@link #moveTies}): true for a station set down since. Saved.
     */
    private boolean tiesMoved = true;
    private int drawnThisTick;
    private long drawnTick = -1;
    /** Whether a redstone signal reached it when last looked. Saved: see {@link #loadAdditional}. */
    private boolean powered;
    /** Whether {@link #powered} is known: false for a station saved before it was saved, till its first tick. */
    private boolean signalRead = true;
    private boolean pulse;
    /** On a client: the bull wheel's angle and speed, in degrees (clientTick). */
    private float wheelAngle;
    private float wheelSpeed;

    public RopewayStationBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ROPEWAY_STATION.get(), pos, state, SEND + RECEIVED, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.ROPEWAY_STATION;
    }

    // ---------------------------------------------------------------- the node

    @Override
    public List<BlockPos> links() {
        return this.links;
    }

    @Override
    public int maxLinks() {
        return 1;
    }

    @Override
    public boolean station() {
        return true;
    }

    @Override
    public BlockPos nodePos() {
        return this.worldPosition;
    }

    @Override
    public void addLink(BlockPos far) {
        if (this.links.isEmpty()) {
            this.links.add(far);
            this.changed();
        }
    }

    @Override
    public boolean removeLink(BlockPos far) {
        boolean had = this.links.remove(far);
        if (had) {
            this.line = null;
            this.changed();
        }
        return had;
    }

    /** The whole line from here, or null while it reaches no other station. */
    public @Nullable List<BlockPos> line() {
        return this.line;
    }

    public void setLine(@Nullable List<BlockPos> line) {
        this.line = line == null ? null : List.copyOf(line);
        this.changed();
    }

    private void changed() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---------------------------------------------------------------- what its gondolas tell it

    /** A gondola of its line ran this tick. */
    void sawRunning(long now) {
        this.lastRunning = now;
    }

    /** A gondola of its line wanted power this tick and found none. */
    void sawNoPower(long now) {
        this.lastNoPower = now;
    }

    /** A gondola waits at its wheel this tick; {@code loading}, with cargo in it waiting to go. */
    void sawDocked(long now, boolean loading) {
        this.lastDocked = now;
        this.dockedLoading = loading;
    }

    /** Whether it holds {@code amount} FE for a gondola setting off. */
    boolean canDraw(int amount) {
        return this.energyStored() >= amount;
    }

    /** Draws {@code amount} FE for a running gondola: whether it had them. */
    boolean draw(int amount) {
        if (this.energyStored() < amount) {
            return false;
        }
        this.addEnergy(-amount);
        long now = this.level == null ? 0 : this.level.getGameTime();
        if (now != this.drawnTick) {
            this.drawnTick = now;
            this.drawnThisTick = 0;
        }
        this.drawnThisTick += amount;
        this.rate = this.drawnThisTick;
        this.setChanged();
        return true;
    }

    /**
     * A redstone pulse came while a gondola waits at its wheel: that one goes as soon as it can. Kept until a departure
     * spends it ({@link #dropPulse}) - its line's chunks may take a tick or two to load - and dropped once no gondola waits.
     */
    public boolean pulsed() {
        return this.pulse;
    }

    /** The pulse spent (a gondola left) or not to be taken (one is handing its cargo in). */
    void dropPulse() {
        this.pulse = false;
    }

    /** Whether its redstone setting lets cargo go. */
    boolean sends() {
        return this.redstoneAllows();
    }

    // ---------------------------------------------------------------- cargo

    /**
     * The Nookworks Baler working beside it (packing on, its redstone letting it), as the add-on's machine
     * (packing.BalerBlockEntity): it bales what this sends and opens what this receives, as far as its power and wire go.
     */
    public @Nullable BalerBlockEntity baler() {
        if (this.level == null || !Bales.on()) {
            return null;
        }
        // a stranger's Baler in a claim this station's owner could not break into is not its: it would use its wire and
        // power (DrawRights, as every other passing between owners)
        BalerBlockEntity baler = Bales.balerBeside(this.level, this.worldPosition, each -> !(this.level instanceof ServerLevel server)
                || DrawRights.mayMove(server, each.getBlockPos(), each, this.worldPosition, this));
        return baler != null && baler.working() ? baler : null;
    }

    /** Whether a Baler works beside it. */
    public boolean baling() {
        return this.baler() != null;
    }

    /** The Iron Wire the Baler beside it has to tie bales with; 0 with none. */
    public int ties() {
        BalerBlockEntity baler = this.baler();
        return baler == null ? 0 : baler.wire();
    }

    /**
     * Whether {@code stack} in its cargo stays here rather than going: Iron Wire it kept to tie bales before the Baler
     * kept its own (0.5.0 and before), until it has moved it into the Baler beside it ({@link #moveTies}).
     */
    private boolean kept(ItemStack stack) {
        return !this.tiesMoved && Bales.tie(stack);
    }

    /**
     * Once, the first time it ticks in a world from before the Baler kept its own wire: the Iron Wire it kept in its cargo
     * to tie bales (it kept it there while a Baler stood beside its foot) moved into that Baler, as far as it takes it;
     * the rest stays as cargo. With no Baler beside its foot, it kept none: its wire was cargo all along - even where one
     * stands beside a pier or its top part now (a Baler there is the station's only since the Baler keeps its own wire:
     * the self-review of 2026-11-14). Not before the blocks round it are loaded.
     */
    private void moveTies(Level level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!level.isLoaded(pos.relative(side))) {
                return;
            }
        }
        BalerBlockEntity baler = Bales.on() ? Bales.balerAtFoot(level, pos) : null;
        // a stranger's Baler, in a claim this station's owner could not break into, is not given its wire (the review of
        // 2026-12-05), as it is passed nothing else (baler())
        if (baler != null && level instanceof ServerLevel server && !DrawRights.mayMove(server, baler.getBlockPos(), baler, this.worldPosition, this)) {
            baler = null;
        }
        if (baler != null) {
            for (int slot = 0; slot < SEND; slot++) {
                ItemStack held = this.items.get(slot);
                if (Bales.tie(held)) {
                    this.items.set(slot, baler.addWire(held));
                }
            }
        }
        this.tiesMoved = true;
        this.setChanged();
    }

    /**
     * Power for the Baler beside it, up to {@code want}: what it can spare, leaving itself a gondola's round trip of power
     * along its line (at most half its store), so the Baler drawing on it never strands its gondola. Taken off its store.
     */
    public int lendToBaler(int want) {
        int give = (int) Math.max(0, Math.min(want, this.energyStored() - this.keepsForGondola()));
        if (give > 0) {
            this.addEnergy(-give);
        }
        return give;
    }

    /** The power it keeps back from the Baler: a gondola's round trip along its line at the rate it draws, at most half its store. */
    public int keepsForGondola() {
        if (this.line == null) {
            return 0;
        }
        double trip = 2 * RopewayLine.length(this.line) / Gondola.SPEED;
        return (int) Math.min(CAPACITY / 2, Math.ceil(trip * this.guiEnergyRate()));
    }

    /**
     * Moves what it can from its cargo slots into {@code into} (a gondola's), a stack's worth at most: whether anything moved.
     * With a Baler working beside it, a stack goes into bales - a bale of its kind topped up first, else a new one tied
     * with one of the Baler's wires - as far as the Baler has the power; with no power or no wire left, loose.
     */
    boolean loadInto(Container into) {
        BalerBlockEntity baler = this.baler();
        for (int slot = 0; slot < SEND; slot++) {
            ItemStack held = this.items.get(slot);
            if (held.isEmpty() || this.kept(held)) {
                continue;
            }
            int afford = baler != null && Bales.baleable(held) ? baler.canBale(held) : 0;
            if (baler != null && Bales.baleable(held) && afford == 0) {
                baler.shortOfPower(); // goes loose, below
            }
            if (afford > 0) {
                int baled = Bales.intoBales(into, held.copyWithCount(Math.min(afford, held.getCount())), baler::takeWire);
                if (baled > 0) {
                    baler.baled(held, baled);
                    held.shrink(baled);
                    this.items.set(slot, held.isEmpty() ? ItemStack.EMPTY : held);
                    this.setChanged();
                    return true;
                }
                if (baler.wire() > 0) {
                    continue; // no room in the gondola for another bale: it waits rather than going loose
                }
                baler.shortOfWire(); // goes loose, below
            }
            int before = held.getCount();
            ItemStack left = add(into, held.copy());
            if (left.getCount() < before) {
                this.items.set(slot, left);
                this.setChanged();
                return true;
            }
        }
        return false;
    }

    /** Puts back into its cargo slots what fits of {@code from} (a gondola's, sent off while it holds cargo back). */
    void takeBack(Container from) {
        for (int i = 0; i < from.getContainerSize(); i++) {
            ItemStack left = from.getItem(i);
            for (int slot = 0; slot < SEND && !left.isEmpty(); slot++) {
                ItemStack held = this.items.get(slot);
                if (held.isEmpty()) {
                    this.items.set(slot, left);
                    left = ItemStack.EMPTY;
                } else if (ItemStack.isSameItemSameComponents(held, left)) {
                    int move = Math.min(left.getCount(), held.getMaxStackSize() - held.getCount());
                    held.grow(move);
                    left.shrink(move);
                }
            }
            from.setItem(i, left);
        }
        this.setChanged();
    }

    /** Whether it has anything to send (but tie wire it kept from before, until it moves it into the Baler). */
    boolean hasCargo() {
        for (int slot = 0; slot < SEND; slot++) {
            if (!this.items.get(slot).isEmpty() && !this.kept(this.items.get(slot))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Takes {@code stack} into its received slots as far as they have room; what is left. With a Baler working beside it,
     * a bale is opened into them as far as they have room and the Baler has the power; what is left of it waits in the
     * gondola. A Baler with no power to open any of it hands it on as it is, as a station with none does.
     */
    ItemStack receive(ItemStack stack) {
        BaleContents bale = Bales.contents(stack);
        BalerBlockEntity baler = bale != null ? this.baler() : null;
        int afford = baler != null ? baler.canOpen(bale.item()) : 0;
        if (afford > 0) {
            int open = Math.min(afford, bale.count());
            BaleContents left = Bales.contents(Bales.openInto(this, FIRST_RECEIVED, FIRST_RECEIVED + RECEIVED, Bales.bale(bale.item(), open)));
            int opened = open - (left == null ? 0 : left.count());
            if (opened <= 0) {
                return stack;
            }
            baler.opened(bale.item(), opened);
            this.setChanged();
            int rest = bale.count() - opened;
            return rest <= 0 ? ItemStack.EMPTY : Bales.bale(bale.item(), rest);
        }
        if (baler != null) {
            baler.shortOfPower(); // handed on as it is, below
        }
        ItemStack left = stack.copy();
        for (int slot = FIRST_RECEIVED; slot < FIRST_RECEIVED + RECEIVED && !left.isEmpty(); slot++) {
            ItemStack held = this.items.get(slot);
            if (held.isEmpty()) {
                int move = Math.min(left.getCount(), left.getMaxStackSize());
                this.items.set(slot, left.split(move));
            } else if (ItemStack.isSameItemSameComponents(held, left)) {
                int move = Math.min(left.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(move);
                left.shrink(move);
            }
        }
        if (left.getCount() != stack.getCount()) {
            this.setChanged();
        }
        return left;
    }

    /** Puts what fits of {@code stack} into {@code into}; what is left. */
    static ItemStack add(Container into, ItemStack stack) {
        for (int slot = 0; slot < into.getContainerSize() && !stack.isEmpty(); slot++) {
            ItemStack held = into.getItem(slot);
            if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack)) {
                int move = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(move);
                stack.shrink(move);
            }
        }
        for (int slot = 0; slot < into.getContainerSize() && !stack.isEmpty(); slot++) {
            if (into.getItem(slot).isEmpty()) {
                into.setItem(slot, stack.split(Math.min(stack.getCount(), stack.getMaxStackSize())));
            }
        }
        into.setChanged();
        return stack;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return dev.nooktech.machine.SlotRules.takes(TecLayout.ROPEWAY_STATION, slot, stack, this.getItem(slot), null);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot >= FIRST_RECEIVED;
    }

    // ---------------------------------------------------------------- ticking

    public static void serverTick(Level level, BlockPos pos, BlockState state, RopewayStationBlockEntity station) {
        ServerLevel server = (ServerLevel) level;
        long now = level.getGameTime();
        if (!station.tiesMoved) {
            station.moveTies(level, pos);
        }
        boolean signal = level.hasNeighborSignal(pos);
        if (!station.signalRead) {
            station.signalRead = true;
            station.powered = signal; // a station saved before its signal was: taken as it is found, no pulse
        }
        if (signal && !station.powered) {
            station.pulse = true;
        }
        if (station.powered != signal) {
            station.powered = signal;
            station.setChanged();
        }
        if (station.pulse && !Gondola.dockTaken(server, pos, null)) {
            station.pulse = false; // a pulse with no gondola at its wheel is not kept for the next to come
        }
        if (now % 8 == Math.floorMod(pos.hashCode(), 8)) {
            station.handDown(server, pos);
        }
        if (station.line != null && Math.floorMod(now + pos.hashCode(), LOOK_EVERY) == 0 && RopewayLine.broken(level, station.line, false) >= 0) {
            station.setLine(null);
        }
        if (now - station.drawnTick > 1) {
            station.rate = 0;
        }
        TecStatus status;
        if (station.links.isEmpty()) {
            status = TecStatus.NO_LINE;
        } else if (station.line == null) {
            status = TecStatus.LINE_UNFINISHED;
        } else if (now - station.lastNoPower <= REPORT) {
            status = TecStatus.NO_POWER;
        } else if (now - station.lastRunning <= REPORT) {
            status = TecStatus.RUNNING;
        } else if (now - station.lastDocked <= REPORT) {
            status = !station.redstoneAllows() ? TecStatus.REDSTONE : station.dockedLoading ? TecStatus.LOADING : TecStatus.IDLE;
        } else {
            status = TecStatus.NO_GONDOLA;
        }
        station.setStatus(status);
        station.showLamp(level, pos);
    }

    /**
     * One stack of what it received handed down into the container below, if one is there - under the stack of piers it
     * stands on, if it is raised (a pier hands it nothing, and back up into the station would be no hand down).
     */
    private void handDown(ServerLevel level, BlockPos pos) {
        pos = RopewayPierBlock.footOfStack(level, pos);
        for (int slot = FIRST_RECEIVED; slot < FIRST_RECEIVED + RECEIVED; slot++) {
            ItemStack held = this.items.get(slot);
            if (held.isEmpty()) {
                continue;
            }
            ItemStack left = MachineIO.intoBelow(level, pos, held.copy());
            if (left.getCount() != held.getCount()) {
                this.items.set(slot, left);
                this.setChanged();
            }
            return;
        }
    }

    /** On a client, each tick: the bull wheel gathers speed while its lamp is lit and runs down slowly after. */
    public static void clientTick(Level level, BlockPos pos, BlockState state, RopewayStationBlockEntity station) {
        boolean running = state.getOptionalValue(MachineBlockEntity.RUNNING).orElse(false);
        station.wheelSpeed = running ? Math.min(WHEEL_TOP, station.wheelSpeed + 0.4F) : Math.max(0.0F, station.wheelSpeed - 0.2F);
        station.wheelAngle = (station.wheelAngle + station.wheelSpeed) % 360.0F;
    }

    /** The bull wheel's top speed, in degrees a tick: its rim at a gondola's pace (0.2 blocks a tick on a radius of 0.75). */
    public static final float WHEEL_TOP = (float) Math.toDegrees(Gondola.SPEED / RopewayLine.GAUGE);

    public float wheelAngle(float partialTicks) {
        return this.wheelAngle + this.wheelSpeed * partialTicks;
    }

    @Override
    public int guiEnergyRate() {
        return this.rate > 0 ? this.rate : FE_PER_TICK;
    }

    /** What Jade shows: its line - how long, over how many towers - or that it has none; with a Baler beside it, its tie wire. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        if (this.line != null) {
            lines.accept(Component.translatable("gui.nooktech.ropeway_station.line", TecText.number(Math.round(RopewayLine.length(this.line))),
                    this.line.size() - 2).withColor(TecText.QUIET));
        }
        BalerBlockEntity baler = this.baler();
        if (baler != null) {
            int ties = baler.wire();
            lines.accept(ties == 0 ? Component.translatable("gui.nooktech.ropeway_station.no_ties").withColor(TecText.WARN)
                    : baler.canBale(new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)) == 0
                    ? Component.translatable("gui.nooktech.ropeway_station.baler_no_power").withColor(TecText.WARN)
                    : Component.translatable("gui.nooktech.ropeway_station.baling", TecText.number(ties)).withColor(TecText.QUIET));
        }
    }

    // ---------------------------------------------------------------- saving

    /**
     * The piers under it answer pipes and cables for it (TecCapabilities) and have no block entity of their own, so the
     * game tells nobody as the station comes or goes: told here, or a pipe that kept a pier's answer went on putting its
     * load into a station that was no more, and one laid first never found the station set after it (the review of
     * 2026-12-14). Every place a pier could stand in, with no look at the world, which may be unloading.
     */
    private void tellPiers() {
        if (this.level != null && !this.level.isClientSide()) {
            for (int down = 1; down <= RopewayPierBlock.MOST; down++) {
                this.level.invalidateCapabilities(this.worldPosition.below(down));
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        this.tellPiers();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        this.tellPiers();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            RopewayLinks.dropCables(server, pos, this);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("ties_moved", this.tiesMoved);
        this.saveLines(output);
    }

    private void saveLines(ValueOutput output) {
        output.putBoolean("powered", this.powered);
        RopewayLinks.save(output, this.links);
        if (this.line != null) {
            output.store("line", BlockPos.CODEC.listOf(), this.line);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        // none in a station saved before the Baler kept its own wire: what it kept is moved on its first tick
        this.tiesMoved = input.getBooleanOr("ties_moved", false);
        // its redstone as it was, so a station held by a signal sends nothing as it loads (the review of 2026-12-05: not
        // saved, a held station read its signal anew as a pulse, and the gondola waiting there set off with its cargo)
        java.util.Optional<Boolean> powered = input.read("powered", com.mojang.serialization.Codec.BOOL);
        this.powered = powered.orElse(false);
        this.signalRead = powered.isPresent();
        RopewayLinks.load(input, this.links, this.worldPosition, 1);
        this.line = input.read("line", BlockPos.CODEC.listOf())
                .filter(list -> list.size() >= 2 && list.getFirst().equals(this.worldPosition) && !this.links.isEmpty()
                        && list.get(1).equals(this.links.getFirst()))
                .map(List::copyOf).orElse(null);
    }

    /**
     * A client is told its cables, its line and its signal, which it draws with - not what it holds nor whose it is: sent
     * whole, a shulker box of written books in it was more than a client takes in with a chunk, and all near it were cut
     * off (the review of 2026-12-14).
     */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        this.saveLines(output);
        return output.buildResult();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
