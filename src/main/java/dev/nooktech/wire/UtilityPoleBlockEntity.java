package dev.nooktech.wire;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.block.EnergyCableBlock;
import dev.nookworks.block.PipeSides;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A Utility Pole: one pole of a line ({@link PoleNetwork}) that carries power along wires strung from pole to pole and
 * up and down poles stacked tall. It takes power in at its sides and top (a generator or a cable beside it) and at its
 * foot (what it stands on), and the line gives it out to what its poles stand on - and, at the bottom pole of a stack,
 * to what stands beside its foot, a Nookworks cable's network among them ({@link #beside}, a feed drawn to each:
 * UtilityPoleBlock) - up to {@link #RATE} a tick at each; it keeps no more than a tick's worth at its foot and a tick's
 * worth at its sides and top together, in a store for each face it came in at, which the line sends anywhere but back
 * out that face: down the foot it came up, into the cable beside it that it came from. A battery's push it does not keep: it passes it straight on along the
 * line, within the battery's own transfer, so the battery's rule holds where it lands (none back into that battery, to
 * another only to even the two out: PoleNetwork#passOn). Up to {@link #MOST_WIRES} wires, each up to {@link #REACH} blocks long,
 * tied at the top pole of a stack, on its crossarm's insulators ({@link WireSpans}); a pole set on a wired one takes
 * its wires up with it, letting go of one it would take past its reach. A wire is cut at both ends at once and gives
 * its coils back once, whichever end comes down. It keeps who set it down (Nookworks' DrawRights.Owned, filled in by
 * Nookworks), for claims.
 */
public class UtilityPoleBlockEntity extends BlockEntity implements Readout, DrawRights.Owned {
    /** What a pole gives out below a tick at most, and takes in at most: its line's rating. */
    public static final int RATE = 2_000;
    public static final int REACH = 24;
    public static final int MOST_WIRES = 4;
    /** How often a pole looks along its wires for a far end gone without a word (a command, a world editor). */
    private static final int LOOK_EVERY = 20;

    private final List<BlockPos> wires = new ArrayList<>();
    /**
     * What came in at its top, at each of its four sides (by Direction#get2DDataValue), and up its foot: what came in at a
     * face is not sent back out of it. Its foot a tick's worth, its top and sides a tick's worth together ({@link In}).
     */
    private final SimpleEnergyHandler top = this.store();
    private final SimpleEnergyHandler[] sides = {this.store(), this.store(), this.store(), this.store()};
    private final SimpleEnergyHandler foot = this.store();
    /** Power in, by face (Direction#ordinal). */
    private final EnergyHandler[] ins = new EnergyHandler[Direction.values().length];

    {
        for (Direction face : Direction.values()) {
            this.ins[face.ordinal()] = new In(face);
        }
    }
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();
    /** Its line as last walked; null until it is, or once it is let go. Server only. */
    @Nullable PoleNetwork network;
    private int takenIn;
    private int givenOut;
    private int lastIn;
    private int lastOut;
    private long lastTick = -1;
    /**
     * This tick's flow in and out, put back as it was when a transaction that moved power is called off (a battery's push
     * passed on along the line gives out below within the battery's transfer).
     */
    private final SnapshotJournal<int[]> flow = new SnapshotJournal<>() {
        @Override
        protected int[] createSnapshot() {
            return new int[] {UtilityPoleBlockEntity.this.takenIn, UtilityPoleBlockEntity.this.givenOut};
        }

        @Override
        protected void revertToSnapshot(int[] snapshot) {
            UtilityPoleBlockEntity.this.takenIn = snapshot[0];
            UtilityPoleBlockEntity.this.givenOut = snapshot[1];
        }
    };

    public UtilityPoleBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.UTILITY_POLE.get(), pos, state);
    }

    /** A tick's worth of store; marked to be saved as Nookworks marks power moved every tick (no comparator told). */
    private SimpleEnergyHandler store() {
        return new SimpleEnergyHandler(RATE, RATE, RATE) {
            @Override
            protected void onEnergyChanged(int previousAmount) {
                MachineBlockEntity.savePower(UtilityPoleBlockEntity.this);
            }
        };
    }

    /**
     * The pole as {@code side} shows it to others: power in only, into that face's store. Asked from no side, nothing:
     * it keeps nothing worth showing, a cable's way (Jade draws no bar of a tick's passing power; its lines say what
     * passes).
     */
    public @Nullable EnergyHandler energy(@Nullable Direction side) {
        return side == null ? null : this.ins[side.ordinal()];
    }

    /** What came in at {@code face}. */
    SimpleEnergyHandler store(Direction face) {
        return switch (face) {
            case DOWN -> this.foot;
            case UP -> this.top;
            default -> this.sides[face.get2DDataValue()];
        };
    }

    /** What it holds that came in at {@code face}, to give (a tick's worth at most; read by tests). */
    public long heldAt(Direction face) {
        return this.store(face).getAmountAsLong();
    }

    /** What its top and sides hold together, which take a tick's worth between them. */
    private long sidesHeld() {
        long held = this.top.getAmountAsLong();
        for (SimpleEnergyHandler side : this.sides) {
            held += side.getAmountAsLong();
        }
        return held;
    }

    /** What it holds to give, every store. */
    long held() {
        return this.sidesHeld() + this.foot.getAmountAsLong();
    }

    public List<BlockPos> wires() {
        return this.wires;
    }

    /** Its line, walked again first if it changed or has run out its time. */
    public PoleNetwork network(ServerLevel level) {
        PoleNetwork network = this.network;
        if (network == null || !network.fresh(level.getGameTime())) {
            network = PoleNetwork.walk(level, this.worldPosition);
        }
        return network;
    }

    /** What it took in last tick, and gave out below (for Jade and tests). */
    public int lastIn() {
        return this.lastIn;
    }

    public int lastOut() {
        return this.lastOut;
    }

    /** A new tick: last tick's flow kept to be shown, the counts begun again. */
    private void roll() {
        if (this.level == null) {
            return;
        }
        long now = this.level.getGameTime();
        if (now != this.lastTick) {
            this.lastTick = now;
            this.lastIn = this.takenIn;
            this.lastOut = this.givenOut;
            this.takenIn = 0;
            this.givenOut = 0;
        }
    }

    /** What it may still give out below this tick. */
    int roomToGive() {
        this.roll();
        return RATE - this.givenOut;
    }

    void gave(int amount) {
        this.roll();
        this.givenOut += amount;
    }

    /** {@link #gave(int)} within {@code transaction}, put back if it is called off. */
    void gave(int amount, TransactionContext transaction) {
        this.roll();
        this.flow.updateSnapshots(transaction);
        this.givenOut += amount;
    }

    /**
     * What takes its power below it, asked of claims as a Generator's power is (the pole giving it); null where it stands
     * on another pole, on nothing that takes power, or claims keep its power from going there. Read through its chunk,
     * which is loaded: the pole is in it.
     */
    @Nullable EnergyHandler below(ServerLevel level) {
        BlockPos below = this.worldPosition.below();
        LevelChunk chunk = MachineIO.loadedChunk(level, below);
        if (chunk == null) {
            return null;
        }
        BlockState state = chunk.getBlockState(below);
        if (state.isAir() || state.getBlock() instanceof UtilityPoleBlock) {
            return null;
        }
        return MachineIO.handlerOf(level, new MachineIO.Receiver(below, List.of(Direction.UP)), this.worldPosition, this);
    }

    /** What takes a pole's power beside its foot, and the side of the pole it is at. */
    record Beside(Direction side, EnergyHandler handler) {}

    /**
     * What takes its power beside its foot - the bottom pole of a stack's, at each side a feed is drawn to
     * (UtilityPoleBlock#feedTo): a machine, a battery's face that takes power in, or a Nookworks Energy Cable joined to
     * it, whose network the cable shares it out to (this pole, the sender, left out of it) - asked of claims as
     * {@link #below} is. Not another pole. What came in at a side is not given back out of it (PoleNetwork's Pool), so
     * power a cable brought in is not sent straight back into that cable.
     */
    List<Beside> beside(ServerLevel level) {
        return this.besides(level, false);
    }

    /**
     * What a battery's push passed along the line reaches beside this pole's foot (PoleNetwork#passOn): as
     * {@link #beside}, but through a Nookworks cable beside it, every machine that cable's network reaches, as
     * {@link #reachBelow} reaches through a cable under it - the cable's own handler, asked while it passes on what a
     * cable passed it, takes nothing.
     */
    List<Beside> reachBeside(ServerLevel level) {
        return this.besides(level, true);
    }

    private List<Beside> besides(ServerLevel level, boolean through) {
        BlockState state = this.getBlockState();
        if (!(state.getBlock() instanceof UtilityPoleBlock) || !state.getValue(UtilityPoleBlock.BASE)) {
            return List.of();
        }
        List<Beside> found = new ArrayList<>(4);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = this.worldPosition.relative(side);
            LevelChunk chunk = MachineIO.loadedChunk(level, next);
            if (chunk == null) {
                continue;
            }
            BlockState there = chunk.getBlockState(next);
            if (there.isAir() || there.getBlock() instanceof UtilityPoleBlock) {
                continue;
            }
            if (through && there.getBlock() instanceof EnergyCableBlock) {
                if (PipeSides.isOff(there, side.getOpposite())) {
                    continue;
                }
                for (MachineIO.Receiver receiver : MachineIO.receivers(level, next)) {
                    // this pole itself, beside the cable, is no receiver of what it gives out
                    EnergyHandler handler = receiver.pos().equals(this.worldPosition) ? null
                            : MachineIO.handlerOf(level, receiver, this.worldPosition, this);
                    if (handler != null) {
                        found.add(new Beside(side, handler));
                    }
                }
                continue;
            }
            EnergyHandler handler = MachineIO.handlerOf(level, new MachineIO.Receiver(next, List.of(side.getOpposite())), this.worldPosition, this);
            if (handler != null) {
                found.add(new Beside(side, handler));
            }
        }
        return found;
    }

    /**
     * What a battery's push passed along the line reaches below this pole (PoleNetwork#passOn): what it stands on, as
     * {@link #below}; or, where it stands on a Nookworks cable, every machine that cable's network reaches, as a battery
     * pushes through a cable against its face - the cable's own handler, asked while it passes on what a cable passed it,
     * takes nothing - each asked of claims as a Generator's power is, this pole giving it.
     */
    List<EnergyHandler> reachBelow(ServerLevel level) {
        BlockPos below = this.worldPosition.below();
        LevelChunk chunk = MachineIO.loadedChunk(level, below);
        if (chunk == null) {
            return List.of();
        }
        BlockState state = chunk.getBlockState(below);
        if (!(state.getBlock() instanceof EnergyCableBlock)) {
            EnergyHandler handler = this.below(level);
            return handler == null ? List.of() : List.of(handler);
        }
        if (PipeSides.isOff(state, Direction.UP)) {
            return List.of();
        }
        List<EnergyHandler> found = new ArrayList<>();
        for (MachineIO.Receiver receiver : MachineIO.receivers(level, below)) {
            // this pole itself, on the cable, is no receiver of what it gives out
            EnergyHandler handler = receiver.pos().equals(this.worldPosition) ? null
                    : MachineIO.handlerOf(level, receiver, this.worldPosition, this);
            if (handler != null) {
                found.add(handler);
            }
        }
        return found;
    }

    /**
     * What Jade shows of it (Nookworks' plugin reads it), the same at whichever block of its column it is pointed: a pole
     * set down stands three blocks high, and to a player it is one pole (read block by block, its middle said "Wires 0/4"
     * at eye level and "a line of 3 poles" alone). The wires tied at the column's top; the line it is on, counted in poles
     * as they stand, when it is more than this one - with what the line gives out, and a "+" where the walk stopped at
     * the edge of the loaded world; and the power the column took in and gave out last tick.
     */
    @Override
    public void readout(Consumer<Component> lines) {
        List<UtilityPoleBlockEntity> column = this.column();
        int in = 0;
        int out = 0;
        for (UtilityPoleBlockEntity pole : column) {
            pole.roll();
            in += pole.lastIn;
            out += pole.lastOut;
        }
        UtilityPoleBlockEntity top = column.getLast();
        lines.accept(Component.translatable("gui.nooktech.utility_pole.wires", top.wires.size(), MOST_WIRES).withColor(TecText.QUIET));
        PoleNetwork network = this.network;
        if (network != null && network.columns() > 1) {
            Component poles = TecText.number(network.columns()).copy().append(network.cut() ? "+" : "");
            lines.accept((network.carried() > 0
                    ? Component.translatable("gui.nooktech.utility_pole.line_carrying", poles, TecText.number(network.carried()))
                    : Component.translatable("gui.nooktech.utility_pole.line", poles)).withColor(TecText.QUIET));
        }
        if (in > 0) {
            lines.accept(Component.translatable("gui.nooktech.utility_pole.taking", TecText.number(in)).withColor(TecText.GOOD));
        }
        if (out > 0) {
            lines.accept(Component.translatable("gui.nooktech.utility_pole.giving", TecText.number(out)).withColor(TecText.GOOD));
        }
    }

    /**
     * The poles of the column it stands in, foot to top - the blocks of one pole set down, and any set on it - read
     * through its own chunk, which holds the whole column.
     */
    private List<UtilityPoleBlockEntity> column() {
        if (this.level == null) {
            return List.of(this);
        }
        LevelChunk chunk = this.level.getChunkAt(this.worldPosition);
        BlockPos foot = this.worldPosition;
        while (foot.getY() > this.level.getMinY() && chunk.getBlockEntity(foot.below()) instanceof UtilityPoleBlockEntity) {
            foot = foot.below();
        }
        List<UtilityPoleBlockEntity> column = new ArrayList<>(UtilityPoleBlock.HEIGHT);
        for (BlockPos at = foot; at.getY() <= this.level.getMaxY(); at = at.above()) {
            if (!(chunk.getBlockEntity(at) instanceof UtilityPoleBlockEntity pole)) {
                break;
            }
            column.add(pole);
        }
        return column.isEmpty() ? List.of(this) : column;
    }

    /** Whether a wire was tied, or why not. */
    public enum Tie {
        TIED, ALREADY, FULL_HERE, FULL_THERE, TOO_FAR,
        /**
         * The pole itself, or one in its own column: no wire runs straight up (poles stacked are one line already, and a
         * wire from a pole to the one set on it cost a coil and a wire at each, and named itself once taken up).
         */
        SAME_COLUMN
    }

    /**
     * Ties a wire between this pole and {@code other}, both the tops of their stacks. A pole tied for the first time
     * turns its crossarm across the wire, so the two conductors run side by side to the next pole, as on a real line.
     */
    public Tie connect(UtilityPoleBlockEntity other) {
        if (other.worldPosition.getX() == this.worldPosition.getX() && other.worldPosition.getZ() == this.worldPosition.getZ()) {
            return Tie.SAME_COLUMN;
        }
        if (this.wires.contains(other.worldPosition) || other.wires.contains(this.worldPosition)) {
            return Tie.ALREADY;
        }
        if (this.wires.size() >= MOST_WIRES) {
            return Tie.FULL_HERE;
        }
        if (other.wires.size() >= MOST_WIRES) {
            return Tie.FULL_THERE;
        }
        if (!this.worldPosition.closerThan(other.worldPosition, REACH + 0.5)) {
            return Tie.TOO_FAR;
        }
        boolean firstHere = this.wires.isEmpty();
        boolean firstThere = other.wires.isEmpty();
        this.wires.add(other.worldPosition.immutable());
        other.wires.add(this.worldPosition.immutable());
        if (firstHere) {
            this.turnAcross(other.worldPosition);
        }
        if (firstThere) {
            other.turnAcross(this.worldPosition);
        }
        this.changed();
        other.changed();
        this.forgetLine();
        other.forgetLine();
        return Tie.TIED;
    }

    /** Turns its crossarm across a wire to {@code far}: facing the far pole, the crossarm lies across that way. */
    private void turnAcross(BlockPos far) {
        BlockState state = this.getBlockState();
        if (this.level == null || !(state.getBlock() instanceof UtilityPoleBlock)) {
            return;
        }
        int dx = far.getX() - this.worldPosition.getX();
        int dz = far.getZ() - this.worldPosition.getZ();
        if (dx == 0 && dz == 0) {
            return;
        }
        Direction toward = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        if (state.getValue(UtilityPoleBlock.FACING).getAxis() != toward.getAxis()) {
            this.level.setBlock(this.worldPosition, state.setValue(UtilityPoleBlock.FACING, toward), Block.UPDATE_ALL);
        }
    }

    /**
     * Cuts the wire to {@code far}, at both its ends at once, and says whether its Wire Coils are to be given back: only
     * while the far pole lists this one too. A player's own act, now and then (a pole broken, shears), so the far pole is
     * read even out of the loaded world, its chunk loaded for it as reading any block there would load it, as a Zipline
     * Anchor's cable is cut: a wire cut with its far end unloaded was paid for here and left listed there, to be paid for
     * again when that end was broken in its turn (a block breaker beside a chunk loader, each end in turn). A half left
     * dangling (its far end gone, or no longer listing this one: a command, a world editor) gives nothing. False, and
     * nothing done, when no wire to {@code far} is tied here.
     */
    public boolean cut(ServerLevel level, BlockPos far) {
        if (!this.wires.remove(far)) {
            return false;
        }
        this.changed();
        this.forgetLine();
        if (!far.closerThan(this.worldPosition, REACH + 0.5)) {
            return false; // no wire reaches so far (connect, loadAdditional): nothing there to load for it
        }
        level.getChunk(SectionPos.blockToSectionCoord(far.getX()), SectionPos.blockToSectionCoord(far.getZ()));
        if (level.getBlockEntity(far) instanceof UtilityPoleBlockEntity pole && pole.wires.remove(this.worldPosition)) {
            pole.changed();
            pole.forgetLine();
            return true;
        }
        return false;
    }

    /** Cuts every wire ({@link #cut}); the Wire Coils they took, each wire's given back once, whichever end comes down. */
    public int disconnectAll(ServerLevel level) {
        int coils = 0;
        for (BlockPos far : List.copyOf(this.wires)) {
            if (this.cut(level, far)) {
                coils += WireSpans.coilsFor(this.worldPosition, far);
            }
        }
        return coils;
    }

    /** Its line is to be walked again. */
    private void forgetLine() {
        if (this.network != null) {
            this.network.forget();
        }
    }

    private void changed() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, UtilityPoleBlockEntity pole) {
        ServerLevel server = (ServerLevel) level;
        pole.roll();
        if (!pole.wires.isEmpty() && Math.floorMod(level.getGameTime() + pos.hashCode(), LOOK_EVERY) == 0) {
            pole.untieDangling(server);
        }
        pole.network(server).serve(server);
    }

    /**
     * Unties a wire whose far end, loaded, is no pole that lists this one back: a pole taken away by a command or a world
     * editor, which does not let its wires go as breaking does, or a pole copied by a structure block, whose wires still
     * name where the first stood. Nothing is given back for it (only those tools leave one so).
     */
    private void untieDangling(ServerLevel level) {
        boolean untied = false;
        for (BlockPos far : List.copyOf(this.wires)) {
            LevelChunk chunk = MachineIO.loadedChunk(level, far);
            if (chunk != null && !(chunk.getBlockEntity(far) instanceof UtilityPoleBlockEntity pole && pole.wires.contains(this.worldPosition))) {
                this.wires.remove(far);
                untied = true;
            }
        }
        if (untied) {
            this.changed();
            this.forgetLine();
        }
    }

    /**
     * Set down, or loaded with its chunk: a pole set on a wired pole takes its wires up to its own crossarm, the poles at
     * their far ends told; and the lines it joins are walked again. On the server only.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        if (!(this.level instanceof ServerLevel server)) {
            return;
        }
        BlockPos below = this.worldPosition.below();
        if (this.getBlockState().getBlock() instanceof UtilityPoleBlock && this.getBlockState().getValue(UtilityPoleBlock.TOP)
                && server.getBlockEntity(below) instanceof UtilityPoleBlockEntity lower && !lower.wires.isEmpty()) {
            this.takeWiresFrom(server, lower);
        }
        PoleNetwork.changed(server, this.worldPosition);
        for (BlockPos far : this.wires) {
            LevelChunk chunk = MachineIO.loadedChunk(server, far);
            if (chunk != null && chunk.getBlockEntity(far) instanceof UtilityPoleBlockEntity pole) {
                pole.forgetLine();
            }
        }
        server.getServer().schedule(new TickTask(server.getServer().getTickCount(), this::fitFeeds));
    }

    /**
     * Its feeds drawn as its sides are now, once it is in the world: a pole saved before poles fed what stands beside
     * them (or beside a block that changed while its chunk was away) shows them without waiting for a change beside it.
     */
    private void fitFeeds() {
        if (this.isRemoved() || !(this.level instanceof ServerLevel server) || !(this.getBlockState().getBlock() instanceof UtilityPoleBlock)) {
            return;
        }
        BlockState fitted = UtilityPoleBlock.withFeeds(server, this.worldPosition, this.getBlockState());
        if (fitted != this.getBlockState()) {
            server.setBlock(this.worldPosition, fitted, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Takes the wires of the pole under it, which it now stands on top of; one whose far pole is not loaded stays. One it
     * may not keep is let go instead, at both ends, its Wire Coils dropped here: a wire the climb takes past a wire's
     * reach (a span strung near its full length, raised at its high end) - the loader lets go of a wire so long (a pole
     * copied elsewhere by a structure block), so one taken up past it vanished from every client at once, and from the
     * world with its coils on the next load - and a wire to this pole itself or to a pole it is wired to already.
     */
    private void takeWiresFrom(ServerLevel level, UtilityPoleBlockEntity lower) {
        int coils = 0;
        boolean letGo = false;
        for (BlockPos far : List.copyOf(lower.wires)) {
            LevelChunk chunk = MachineIO.loadedChunk(level, far);
            if (chunk == null || !(chunk.getBlockEntity(far) instanceof UtilityPoleBlockEntity pole)) {
                continue;
            }
            if (far.equals(this.worldPosition) || this.wires.contains(far) || pole.wires.contains(this.worldPosition)
                    || !far.closerThan(this.worldPosition, REACH + 0.5)) {
                lower.wires.remove(far);
                if (pole.wires.remove(lower.worldPosition)) {
                    coils += WireSpans.coilsFor(lower.worldPosition, far);
                }
                pole.changed();
                pole.forgetLine();
                letGo = true;
                continue;
            }
            if (this.wires.size() >= MOST_WIRES) {
                continue;
            }
            int at = pole.wires.indexOf(lower.worldPosition);
            if (at >= 0) {
                pole.wires.set(at, this.worldPosition.immutable());
                pole.changed();
            }
            lower.wires.remove(far);
            this.wires.add(far);
        }
        lower.changed();
        this.changed();
        if (letGo) {
            level.playSound(null, this.worldPosition, TecSounds.WIRE_SNIP.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        if (coils > 0) {
            Containers.dropItemStack(level, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5,
                    new ItemStack(TecItems.WIRE_COIL.get(), coils));
        }
    }

    /** Its chunk unloaded: its line is walked again without it. */
    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.forgetLine();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        this.forgetLine();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            UtilityPoleBlock.dropWires(server, pos, this);
        }
    }

    @Override
    public @Nullable UUID owner() {
        return this.owner;
    }

    @Override
    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    @Override
    public DrawRights drawRights() {
        return this.drawRights;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.top.serialize(output.child("energy"));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            this.store(side).serialize(output.child(side.getName() + "_energy"));
        }
        this.foot.serialize(output.child("foot_energy"));
        output.store("wires", BlockPos.CODEC.listOf(), List.copyOf(this.wires));
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        // "energy" held all its sides took in, before each side kept its own: it is its top's now, given anywhere
        input.child("energy").ifPresent(this.top::deserialize);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            input.child(side.getName() + "_energy").ifPresent(this.store(side)::deserialize);
        }
        input.child("foot_energy").ifPresent(this.foot::deserialize);
        // a pole of the first draft kept 8,000: what is over a tick's worth now is let go
        for (Direction face : Direction.values()) {
            if (this.store(face).getAmountAsLong() > RATE) {
                this.store(face).set(RATE);
            }
        }
        this.wires.clear();
        // a wire longer than a wire reaches was not tied here (a pole copied elsewhere by a structure block): let go
        input.read("wires", BlockPos.CODEC.listOf()).ifPresent(list -> list.stream()
                .filter(far -> far.closerThan(this.worldPosition, REACH + 0.5) && !far.equals(this.worldPosition)).distinct()
                .limit(MOST_WIRES).forEach(this.wires::add));
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = this.saveCustomOnly(registries);
        tag.remove("owner"); // a client has no use for it
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Power in at one face, into that face's store - its top and sides together no more than a tick's worth - or, a
     * battery's push, passed straight on along the line, up to the pole's rate a tick, never back out of that face: none
     * while its own line gives out (a cable under, or beside, two of its poles would hand it round).
     */
    private final class In implements EnergyHandler {
        /** The face it is: what came in at it is not given or passed back out of it. */
        private final Direction face;

        In(Direction face) {
            this.face = face;
        }

        @Override
        public long getAmountAsLong() {
            UtilityPoleBlockEntity pole = UtilityPoleBlockEntity.this;
            return this.face == Direction.DOWN ? pole.foot.getAmountAsLong() : pole.sidesHeld();
        }

        @Override
        public long getCapacityAsLong() {
            return RATE;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            UtilityPoleBlockEntity pole = UtilityPoleBlockEntity.this;
            if (pole.level == null || pole.network != null && PoleNetwork.delivering(pole.network)) {
                return 0;
            }
            pole.roll();
            int put;
            if (BatteryBlockEntity.relaying() != null) {
                // kept for the line's next turn, a battery's push was given back down a pole on that battery's own input,
                // and two batteries' pushes to each other, filling their intakes and keeping a generator's power out
                put = pole.level instanceof ServerLevel server
                        ? pole.network(server).passOn(server, pole, this.face, Math.min(amount, RATE - pole.takenIn), transaction)
                        : 0;
                if (put > 0 && pole.level instanceof ServerLevel server && server.getGameTime() % 20 == 0) {
                    // the line carrying a battery's power on: the quest book's spare supply, for those near the pole
                    // (looked at once a second: a battery pushes every tick)
                    dev.nooktech.advancement.TecTriggers.didNear(server, pole.worldPosition, dev.nooktech.advancement.TecTriggers.POLE_FROM_BATTERY);
                }
            } else {
                long room = this.face == Direction.DOWN ? amount : Math.min(amount, RATE - pole.sidesHeld());
                put = room <= 0 ? 0 : pole.store(this.face).insert((int) room, transaction);
            }
            if (put > 0) {
                pole.flow.updateSnapshots(transaction);
                pole.takenIn += put;
            }
            return put;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    }
}
