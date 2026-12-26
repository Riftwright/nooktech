package dev.nooktech.tar;

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineAlerts;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The Tar Still (タール蒸留器): the base of a tower as tall as Nookworks' mercury still - this block, two of Nookworks'
 * Distillation Columns and its Condenser on top (the user, 2026-10-28: the columns shared, 「段数は水銀のやつと同じ」).
 * Coal tar piped in is heated in it and parted into its cuts ({@link Cut}): its oils boil up the column and come down the
 * condenser as Creosote Oil, the lightest cut, Benzene, goes on over the top and out of the Condenser, and what does not
 * boil stays as Pitch, into the container below. {@link #TAR_PER_BATCH} mB of tar to a Pitch, {@link #CREOSOTE_PER_BATCH}
 * mB of creosote and {@link #BENZENE_PER_BATCH} mB of benzene (the user, 2026-11-07: distilling coal tar and getting no
 * benzene was unnatural - 「ベンゼンは試作してみて」). A heat machine: the power setting. 40 FE/t, 100 ticks a batch.
 * <p>
 * The creosote goes out of its sides into a pipe or tank that takes it, or is drawn by a pipe set to pull - but never
 * back into a side its tar comes in at ({@link #tarInlets}): pushed into its own supply line, the line filled with
 * creosote, no tar got through, and the whole coke line stood jammed. The benzene goes out over the top of the tower
 * only, as the lightest cut does: pushed from the Condenser into a pipe or tank at its four sides or on it, or drawn there
 * by a pipe set to pull - TecCapabilities gives the Condenser of a whole tower over a still the still's benzene tank,
 * draw-only ({@link #condenserTank}); the still's own sides never give benzene.
 * <p>
 * A full benzene tank never stops the still, as a full creosote tank does: the batch runs, and the benzene with no room
 * goes off as vapour. Unlike creosote it is a minor cut, a quarter of the creosote a batch, and the user dislikes lines
 * that jam: a still waiting on a benzene tank nobody piped would hold up the tar, and the coke line behind it.
 * <p>
 * Nor does one cut go where it would shut another out (the user, 2026-11-07: 「他の工業modでもよく起きる問題で、普通に
 * 気になるやつ」). Its benzene goes into no storage group ({@link OutletGroups}: a stack of Copper Tanks, a line of pipes
 * and what it pours into) that also reaches one of the still's own sides - a creosote column four high beside it reached
 * its Condenser, and empty, the benzene would have taken it and stopped the still - neither pushed nor drawn by a pipe set
 * to pull at the Condenser; and its creosote goes into no group that reaches a side its tar comes in at, the per-side rule
 * made whole (one line of pipes on two of its sides, its tar coming in at one, took creosote into the tar line at the
 * other). Held back so, benzene goes off as vapour as from a full tank, creosote waits in its tank; the still's screen and
 * Jade say so ({@link #guiExtra}). The groups are walked again every {@link #OUTLETS_EVERY} ticks, at once when a block at
 * one of its sides or its Condenser's changes or a tar inlet is found or forgotten.
 */
public class TarStillBlockEntity extends TecMachineBlockEntity implements MachineAlerts.Tower {
    public static final int PITCH = 0;
    public static final int FE_PER_TICK = 40;
    public static final int TICKS = 100;
    /** The Distillation Columns stacked on it under the Condenser: as many as Nookworks' mercury still has. */
    public static final int COLUMNS = 2;
    public static final int TAR_CAPACITY = 4_000;
    public static final int CREOSOTE_CAPACITY = 4_000;
    public static final int TAR_PER_BATCH = 250;
    public static final int CREOSOTE_PER_BATCH = 100;
    public static final int BENZENE_CAPACITY = 4_000;
    public static final int BENZENE_PER_BATCH = 25;
    public static final int PUSH_RATE = 100;
    private static final int[] OUT = {PITCH};
    /** The faces of its Condenser benzene is pushed out of: its four sides and its top (under it stands the column). */
    private static final Direction[] CONDENSER_OUTLETS = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
    /** How often, in ticks, the storage groups at its outlets are walked again with nothing beside them changed. */
    public static final int OUTLETS_EVERY = 20;
    /** Its screen's extra figure's bits (guiExtra): benzene held back from a shared group, creosote held back from one. */
    public static final int BENZENE_HELD = 1;
    public static final int CREOSOTE_HELD = 2;

    /** The cuts a still's tower takes off coal tar, heaviest first: benzene, the lightest, goes over the top. */
    public enum Cut {
        PITCH, CREOSOTE, BENZENE
    }

    private final FluidStacksResourceHandler tar = Tanks.tank(TAR_CAPACITY, fluid -> fluid == TecFluids.COAL_TAR.get(), true, false, this::setChanged);
    private final FluidStacksResourceHandler creosote = Tanks.tank(CREOSOTE_CAPACITY, fluid -> fluid == TecFluids.CREOSOTE_OIL.get(), false, true,
            this::setChanged);
    private final FluidStacksResourceHandler benzene = Tanks.tank(BENZENE_CAPACITY, fluid -> fluid == TecFluids.BENZENE.get(), false, true,
            this::setChanged);
    /** Its tanks as its sides show them: the tar in, the creosote out - never the benzene, which goes out over the top. */
    private final ResourceHandler<FluidResource> fluids = new CombinedResourceHandler<>(this.tar, this.creosote);
    /** All three, as a bucket or bottle clicked on it and anything asking from no side (Jade) see them. */
    private final ResourceHandler<FluidResource> all = new CombinedResourceHandler<>(this.tar, this.creosote, this.benzene);
    private final OutputBuffer output = new OutputBuffer(this.items, PITCH, 1).heldWhile(this::holdsOutput);
    private int progress;
    private int power;
    /**
     * The sides coal tar has come in at, a bit each by {@link Direction#get2DDataValue}: its creosote is never pushed out
     * there. Set only by tar a pipe or tank beside it really gave (a simulated offer sets nothing), not by a bucket or a
     * bottle; a side is forgotten when the block there changes or stops taking liquids. Saved.
     */
    private int tarInlets;
    /** The block each flagged side's tar came from, to see it change; after a load, whatever stands there then. Not saved. */
    private final Block[] inletBlocks = new Block[4];
    /** Its tar inlets put back as they were when a transaction that poured tar in is called off; kept when it commits. */
    private final SnapshotJournal<Integer> inlets = new SnapshotJournal<>() {
        @Override
        protected Integer createSnapshot() {
            return TarStillBlockEntity.this.tarInlets;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot) {
            TarStillBlockEntity.this.tarInlets = snapshot;
        }

        @Override
        protected void onRootCommit(Integer original) {
            TarStillBlockEntity still = TarStillBlockEntity.this;
            if (still.tarInlets != original) {
                still.inletsChanged(original);
            }
        }
    };
    /** Each horizontal side's handler, by {@link Direction#get2DDataValue}: the still's tanks, noting tar poured in there. */
    @SuppressWarnings("unchecked")
    private final ResourceHandler<FluidResource>[] sides = new ResourceHandler[4];
    /** Whether its tower stood whole at its last tick; null until its first tick after it is loaded or set. Not saved. */
    private Boolean towerWas;
    /** The game time its tower was last heard topping out, or -1 for none since it was loaded. Not saved. */
    private long toppedAt = -1;
    /**
     * Its Condenser's outlets whose storage group also reaches one of its sides, a bit each by their place in
     * {@link #CONDENSER_OUTLETS}: no benzene goes out there. Its sides whose group reaches a tar inlet, a bit each by
     * {@link Direction#get2DDataValue}: no creosote goes out there. As last walked ({@link #checkOutlets}). Not saved.
     */
    private int benzeneHeld;
    private int creosoteHeld;
    /** The game time its outlets were last walked; {@link Long#MIN_VALUE} to walk them at the next ask. */
    private long outletsAt = Long.MIN_VALUE;
    /** The blocks at its four sides and its Condenser's five outlets when last looked at: one changed, they are walked at once. */
    private final Block[] outletBlocks = new Block[4 + CONDENSER_OUTLETS.length];
    /** Its Condenser's outlets as a pipe or tank there sees its benzene tank, by {@link Direction#ordinal}: drawn only, and not into a shared group. */
    @SuppressWarnings("unchecked")
    private final ResourceHandler<FluidResource>[] condenserSides = new ResourceHandler[6];

    public TarStillBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.TAR_STILL.get(), pos, state, 1, 20_000, FE_PER_TICK * 32 * 2, 0);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            this.sides[side.get2DDataValue()] = new Inlet(side);
        }
        for (int i = 0; i < CONDENSER_OUTLETS.length; i++) {
            this.condenserSides[CONDENSER_OUTLETS[i].ordinal()] = new Outlet(1 << i);
        }
    }

    @Override
    public TecLayout layout() {
        return TecLayout.TAR_STILL;
    }

    /** Its tanks as a bucket or a bottle sees them: tar poured in at no side, creosote and benzene drawn. */
    public ResourceHandler<FluidResource> fluids() {
        return this.all;
    }

    /**
     * Its tanks as a pipe or tank at {@code side} sees them: tar that comes in there marks it as a tar inlet. Its benzene
     * is given at no side of its own, only asked from no side (Jade reads all three so) and out of its Condenser.
     */
    public ResourceHandler<FluidResource> fluids(@org.jspecify.annotations.Nullable Direction side) {
        if (side == null) {
            return this.all;
        }
        return side.getAxis().isVertical() ? this.fluids : this.sides[side.get2DDataValue()];
    }

    /**
     * Its benzene tank as the Condenser on its tower gives it to a pipe or tank at {@code side} of it: drawn only, and
     * nothing at an outlet whose storage group also reaches the still's sides ({@link #benzeneHeld}) - a pipe set to pull
     * there would carry the benzene into the creosote it shares the group with, as a push would. Asked from no side
     * (Jade) or from under it (its column), the tank itself.
     */
    public ResourceHandler<FluidResource> condenserTank(@Nullable Direction side) {
        ResourceHandler<FluidResource> outlet = side == null ? null : this.condenserSides[side.ordinal()];
        return outlet != null ? outlet : this.benzene;
    }

    /** One outlet of its Condenser: the benzene tank, drawn from only while the group there is its own. */
    private final class Outlet extends DelegatingResourceHandler<FluidResource> {
        private final int bit;

        Outlet(int bit) {
            super(TarStillBlockEntity.this.benzene);
            this.bit = bit;
        }

        private boolean held() {
            TarStillBlockEntity still = TarStillBlockEntity.this;
            if (still.level != null && !still.level.isClientSide()) {
                still.checkOutlets(still.level, still.worldPosition);
            }
            return (still.benzeneHeld & this.bit) != 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return this.held() ? 0 : super.extract(index, resource, amount, transaction);
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            return this.held() ? 0 : super.extract(resource, amount, transaction);
        }
    }

    /**
     * Walks the storage groups at its outlets again ({@link OutletGroups}) if {@link #OUTLETS_EVERY} ticks have gone by,
     * or a block at one of its sides or its Condenser's outlets has changed, or its tar inlets have: which of its
     * Condenser's outlets would carry benzene into storage that also reaches its sides, and which of its sides would
     * carry creosote into storage its tar comes from. Server only.
     */
    private void checkOutlets(Level level, BlockPos pos) {
        BlockPos condenser = pos.above(COLUMNS + 1);
        boolean moved = false;
        for (int i = 0; i < this.outletBlocks.length; i++) {
            BlockPos at = i < 4 ? pos.relative(Direction.from2DDataValue(i)) : condenser.relative(CONDENSER_OUTLETS[i - 4]);
            Block block = level.isLoaded(at) ? level.getBlockState(at).getBlock() : null;
            if (block != this.outletBlocks[i]) {
                this.outletBlocks[i] = block;
                moved = true;
            }
        }
        long now = level.getGameTime();
        if (!moved && this.outletsAt != Long.MIN_VALUE && now - this.outletsAt < OUTLETS_EVERY && now >= this.outletsAt) {
            return;
        }
        this.outletsAt = now;
        int benzene = 0;
        if (towerComplete(level, pos)) {
            for (int i = 0; i < CONDENSER_OUTLETS.length; i++) {
                if (OutletGroups.reaches(level, condenser.relative(CONDENSER_OUTLETS[i]), pos, 0b1111)) {
                    benzene |= 1 << i;
                }
            }
        }
        int creosote = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (this.tarInlets != 0 && !this.tarInlet(side) && OutletGroups.reaches(level, pos.relative(side), pos, this.tarInlets)) {
                creosote |= 1 << side.get2DDataValue();
            }
        }
        this.benzeneHeld = benzene;
        this.creosoteHeld = creosote;
    }

    /** Whether its benzene is held back from the storage at {@code side} of its Condenser, as last walked (for tests). */
    public boolean benzeneHeldAt(Direction side) {
        for (int i = 0; i < CONDENSER_OUTLETS.length; i++) {
            if (CONDENSER_OUTLETS[i] == side) {
                return (this.benzeneHeld & 1 << i) != 0;
            }
        }
        return false;
    }

    /** Whether its creosote is held back from the storage at its {@code side}, as last walked (for tests). */
    public boolean creosoteHeldAt(Direction side) {
        return side.getAxis().isHorizontal() && (this.creosoteHeld & 1 << side.get2DDataValue()) != 0;
    }

    /**
     * The still whose tower {@code condenser} tops: the block {@link #COLUMNS} + 1 under it a Tar Still, its tower whole;
     * null for any other Condenser - one on a broken tower, on no still, or on Nookworks' Vacuum Distiller.
     */
    public static @Nullable TarStillBlockEntity under(Level level, BlockPos condenser) {
        return level.getBlockEntity(condenser.below(COLUMNS + 1)) instanceof TarStillBlockEntity still && !still.isRemoved()
                && towerComplete(level, still.getBlockPos()) ? still : null;
    }

    /** Whether coal tar has come in at {@code side}, so its creosote is not pushed out there (for tests). */
    public boolean tarInlet(Direction side) {
        return side.getAxis().isHorizontal() && (this.tarInlets & 1 << side.get2DDataValue()) != 0;
    }

    /** The tanks at one side: what goes in and out goes through to them, and tar that goes in marks the side. */
    private final class Inlet extends DelegatingResourceHandler<FluidResource> {
        private final int bit;

        Inlet(Direction side) {
            super(TarStillBlockEntity.this.fluids);
            this.bit = 1 << side.get2DDataValue();
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return this.noted(resource, super.insert(index, resource, amount, transaction), transaction);
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return this.noted(resource, super.insert(resource, amount, transaction), transaction);
        }

        private int noted(FluidResource resource, int inserted, TransactionContext transaction) {
            TarStillBlockEntity still = TarStillBlockEntity.this;
            if (inserted > 0 && resource.getFluid() == TecFluids.COAL_TAR.get() && (still.tarInlets & this.bit) == 0) {
                still.inlets.updateSnapshots(transaction);
                still.tarInlets |= this.bit;
            }
            return inserted;
        }
    }

    /** Tar has come in at a new side: what stands there is noted, to see it change. */
    private void inletsChanged(int before) {
        this.outletsAt = Long.MIN_VALUE; // the groups that reach an inlet are others now
        if (this.level != null) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int bit = 1 << side.get2DDataValue();
                if ((this.tarInlets & bit) != 0 && (before & bit) == 0) {
                    this.inletBlocks[side.get2DDataValue()] = this.level.getBlockState(this.worldPosition.relative(side)).getBlock();
                }
            }
        }
        this.setChanged();
    }

    /** Forgets the tar inlets whose block has changed since its tar came in, or no longer takes liquids. */
    private void forgetInlets(ServerLevel level, BlockPos pos) {
        if (this.tarInlets == 0) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int i = side.get2DDataValue();
            if ((this.tarInlets & 1 << i) == 0) {
                continue;
            }
            BlockPos there = pos.relative(side);
            Block block = level.getBlockState(there).getBlock();
            if (this.inletBlocks[i] == null) {
                this.inletBlocks[i] = block;
            }
            if (block != this.inletBlocks[i] || level.getCapability(Capabilities.Fluid.BLOCK, there, side.getOpposite()) == null) {
                this.tarInlets &= ~(1 << i);
                this.outletsAt = Long.MIN_VALUE;
                this.inletBlocks[i] = null;
                this.setChanged();
            }
        }
    }

    public int tarStored() {
        return this.tar.getAmountAsInt(0);
    }

    public int creosoteStored() {
        return this.creosote.getAmountAsInt(0);
    }

    /** Sets the creosote in its tank. Public for tests: a tank nearly full without forty batches distilled first. */
    public void primeCreosote(int amount) {
        Tanks.set(this.creosote, TecFluids.CREOSOTE_OIL.get(), amount);
    }

    public int benzeneStored() {
        return this.benzene.getAmountAsInt(0);
    }

    /** Sets the benzene in its tank. Public for tests: a full tank without 160 batches distilled first. */
    public void primeBenzene(int amount) {
        Tanks.set(this.benzene, TecFluids.BENZENE.get(), amount);
    }

    /** Whether its tower stands whole over it: {@link #COLUMNS} Distillation Columns and a Condenser, as Nookworks' still's. */
    public static boolean towerComplete(Level level, BlockPos base) {
        for (int i = 1; i <= COLUMNS; i++) {
            if (!level.getBlockState(base.above(i)).is(ModBlocks.DISTILLATION_COLUMN.get())) {
                return false;
            }
        }
        return level.getBlockState(base.above(COLUMNS + 1)).is(ModBlocks.CONDENSER.get());
    }

    /** A Machine Bell beside a column or the Condenser of its whole tower rings for it, as for Nookworks' Vacuum Distiller. */
    @Override
    public int blocksOver() {
        return COLUMNS + 1;
    }

    @Override
    public boolean towerStands() {
        return this.level != null && towerComplete(this.level, this.worldPosition);
    }

    /** The game time its tower was last heard topping out, or -1 for none since it was loaded (for tests). */
    public long toppedAt() {
        return this.toppedAt;
    }

    public int job() {
        return MachineTuning.time(this.jobAsMade());
    }

    /**
     * {@link #job} before the server's machine time: rounded here, once, so that the time's own rounding is the one
     * Nookworks evens the power over ({@link #energyPerTick}), as the Dye Works'.
     */
    private int jobAsMade() {
        return Math.max(1, (int) Math.round(TICKS / Upgrades.power(this.power).speed()));
    }

    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, this.jobAsMade()) * Upgrades.power(this.power).energy();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TarStillBlockEntity still) {
        ServerLevel server = (ServerLevel) level;
        boolean whole = towerComplete(level, pos);
        still.checkOutlets(server, pos);
        still.output.flush(server, pos);
        still.forgetInlets(server, pos);
        still.pushCreosote(server, pos);
        if (whole) {
            still.pushBenzene(server, pos);
        }
        still.work(server, pos, whole);
        still.showLamp(level, pos);
    }

    private void work(ServerLevel level, BlockPos pos, boolean whole) {
        if (whole && Boolean.FALSE.equals(this.towerWas)) {
            // its tower topped out while it stood here: the condenser's copper sets with a ring
            this.toppedAt = level.getGameTime();
            level.playSound(null, pos.above(COLUMNS + 1), BlockSounds.event(SoundEvents.COPPER.placeSound()), SoundSource.BLOCKS, 1.0F, 0.7F);
        }
        if (this.towerWas != null && whole != this.towerWas) {
            // its tower formed or broke: the pipes and tanks at its Condenser ask it again (TecCapabilities)
            condenserChanged(level, pos);
        }
        this.towerWas = whole;
        if (!whole) {
            this.setStatus(TecStatus.NOT_FORMED);
            return;
        }
        if (this.tarStored() < TAR_PER_BATCH) {
            // some tar in, short of a batch: said so, not left as idle with tar plainly in its gauge
            this.progress = 0;
            this.setStatus(this.tarStored() > 0 ? TecStatus.MISSING_INGREDIENTS : this.tecIdleOrHeld(this.output));
            return;
        }
        if (!this.output.fits(new ItemStack(TecItems.PITCH.get()))) {
            this.setStatus(this.tecOutputWaits());
            return;
        }
        // a full creosote tank stops it; a full benzene tank never does (the class comment)
        if (CREOSOTE_CAPACITY - this.creosoteStored() < CREOSOTE_PER_BATCH) {
            this.setStatus(TecStatus.TANK_FULL);
            return;
        }
        if (!this.redstoneAllows()) {
            this.setStatus(TecStatus.REDSTONE);
            return;
        }
        double exact = this.energyPerTick();
        if (this.energyStored() < this.tickCost(exact)) {
            this.setStatus(TecStatus.NO_POWER);
            return;
        }
        this.payTick(exact);
        this.setStatus(TecStatus.RUNNING);
        if (++this.progress >= this.job()) {
            this.progress = 0;
            Tanks.set(this.tar, TecFluids.COAL_TAR.get(), this.tarStored() - TAR_PER_BATCH);
            Tanks.set(this.creosote, TecFluids.CREOSOTE_OIL.get(), this.creosoteStored() + CREOSOTE_PER_BATCH);
            // the benzene its tank has no room for goes off as vapour
            Tanks.set(this.benzene, TecFluids.BENZENE.get(), Math.min(BENZENE_CAPACITY, this.benzeneStored() + BENZENE_PER_BATCH));
            this.output.store(new ItemStack(TecItems.PITCH.get()));
            dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.TAR_DISTILLED, TAR_PER_BATCH);
            this.output.flush(level, pos);
        }
        this.setChanged();
    }

    /**
     * Its creosote out of its sides, into whatever beside it takes it - but never a side its tar comes in at, nor one
     * whose storage group reaches such a side ({@link #creosoteHeld}).
     */
    private void pushCreosote(ServerLevel level, BlockPos pos) {
        if (this.creosoteStored() <= 0) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (this.tarInlet(side) || this.creosoteHeldAt(side)) {
                continue;
            }
            ResourceHandler<FluidResource> there = level.getCapability(Capabilities.Fluid.BLOCK, pos.relative(side), side.getOpposite());
            if (there == null) {
                continue;
            }
            int sent = dev.nooktech.machine.TecTanks.push(there, FluidResource.of(TecFluids.CREOSOTE_OIL.get()), this.creosoteStored(), PUSH_RATE);
            if (sent > 0) {
                Tanks.set(this.creosote, TecFluids.CREOSOTE_OIL.get(), this.creosoteStored() - sent);
                this.setChanged();
            }
            if (this.creosoteStored() <= 0) {
                return;
            }
        }
    }

    /**
     * Its benzene out over the top of its whole tower: from its Condenser into whatever beside it or on it takes it - but
     * never storage that also reaches one of its sides ({@link #benzeneHeld}).
     */
    private void pushBenzene(ServerLevel level, BlockPos pos) {
        if (this.benzeneStored() <= 0) {
            return;
        }
        BlockPos condenser = pos.above(COLUMNS + 1);
        for (int i = 0; i < CONDENSER_OUTLETS.length; i++) {
            Direction side = CONDENSER_OUTLETS[i];
            if ((this.benzeneHeld & 1 << i) != 0) {
                continue;
            }
            ResourceHandler<FluidResource> there = level.getCapability(Capabilities.Fluid.BLOCK, condenser.relative(side), side.getOpposite());
            if (there == null) {
                continue;
            }
            int sent = dev.nooktech.machine.TecTanks.push(there, FluidResource.of(TecFluids.BENZENE.get()), this.benzeneStored(), PUSH_RATE);
            if (sent > 0) {
                Tanks.set(this.benzene, TecFluids.BENZENE.get(), this.benzeneStored() - sent);
                this.setChanged();
            }
            if (this.benzeneStored() <= 0) {
                return;
            }
        }
    }

    /**
     * The pipes and tanks at the Condenser over it are told to ask again: it gives them the still's benzene only while it
     * tops the still's whole tower, and a pipe that kept hold of the tank of a still since broken would go on drawing
     * from the benzene its item keeps.
     */
    private static void condenserChanged(Level level, BlockPos pos) {
        level.invalidateCapabilities(pos.above(COLUMNS + 1));
    }

    /** Set down (or loaded): its Condenser, if one stands whole over it, gives its benzene from now on. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide()) {
            condenserChanged(this.level, this.worldPosition);
        }
    }

    /** Taken away (or unloaded): its Condenser gives no benzene of it any more. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null && !this.level.isClientSide()) {
            condenserChanged(this.level, this.worldPosition);
        }
    }

    @Override
    public int powerStep() {
        return this.power;
    }

    /**
     * Sets the power step, the batch under way kept at the same share of its work, as the Auto Brewer keeps its brew (r1
     * T1-COD-003: counted on as they were, ticks counted at x1 finished a batch at x16 at once).
     */
    @Override
    public void setPowerStep(int step) {
        int before = this.job();
        this.power = Math.clamp(step, 0, Upgrades.POWER_SPEED.length - 1);
        this.progress = (int) ((long) this.progress * this.job() / before);
        this.setChanged();
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return this.progress;
    }

    @Override
    public int guiProgressMax() {
        return this.job();
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.COAL_TAR, this.tarStored(), TAR_CAPACITY),
                new TecTank(TankKind.CREOSOTE_OIL, this.creosoteStored(), CREOSOTE_CAPACITY),
                new TecTank(TankKind.BENZENE, this.benzeneStored(), BENZENE_CAPACITY));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return switch (index) {
            case 0 -> this.tar;
            case 1 -> this.creosote;
            case 2 -> this.benzene;
            default -> null;
        };
    }

    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Component power = Upgrades.powerLine(this.power);
        if (power != null) {
            lines.accept(power);
        }
        // a cut held back from storage it would share (Jade), as its screen says it under the gauge
        for (int tank = 1; tank <= 2; tank++) {
            String held = heldBackKey(tank, this.guiExtra());
            if (held != null) {
                lines.accept(Component.translatable(held).withColor(dev.nooktech.machine.TecText.WARN));
            }
        }
    }

    /**
     * Its screen's extra figure: {@link #BENZENE_HELD} while an outlet of its Condenser is refused, its group shared with
     * the still's sides; {@link #CREOSOTE_HELD} while a side is refused, its group reaching a tar inlet.
     */
    @Override
    public int guiExtra() {
        return (this.benzeneHeld != 0 ? BENZENE_HELD : 0) | (this.creosoteHeld != 0 ? CREOSOTE_HELD : 0);
    }

    /**
     * The line its screen shows under gauge {@code tank} (1 creosote, 2 benzene) and Jade beside it while that cut is held
     * back from a group it would share, by its extra figure {@code extra}; null for none.
     */
    public static @Nullable String heldBackKey(int tank, int extra) {
        if (tank == 2 && (extra & BENZENE_HELD) != 0) {
            return "gui.nooktech.tar_still.benzene_held";
        }
        return tank == 1 && (extra & CREOSOTE_HELD) != 0 ? "gui.nooktech.tar_still.creosote_held" : null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return OUT;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    @Override
    protected void heldFluids(Consumer<net.neoforged.neoforge.fluids.FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.tar));
        out.accept(Tanks.held(this.creosote));
        out.accept(Tanks.held(this.benzene));
    }

    @Override
    protected void restoreFluid(net.neoforged.neoforge.fluids.FluidStack fluid) {
        if (!Tanks.restore(this.tar, fluid) && !Tanks.restore(this.creosote, fluid) && !Tanks.restore(this.benzene, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tar.serialize(output.child("tar"));
        this.creosote.serialize(output.child("creosote"));
        this.benzene.serialize(output.child("benzene"));
        output.putInt("progress", this.progress);
        output.putInt("power", this.power);
        if (this.tarInlets != 0) {
            output.putInt("tar_inlets", this.tarInlets);
        }
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("tar").ifPresent(this.tar::deserialize);
        input.child("creosote").ifPresent(this.creosote::deserialize);
        input.child("benzene").ifPresent(this.benzene::deserialize);
        this.progress = input.getIntOr("progress", 0);
        this.power = Math.clamp(input.getIntOr("power", 0), 0, Upgrades.POWER_SPEED.length - 1);
        this.tarInlets = input.getIntOr("tar_inlets", 0) & 0b1111;
        java.util.Arrays.fill(this.inletBlocks, null);
        this.output.load(input);
    }
}
