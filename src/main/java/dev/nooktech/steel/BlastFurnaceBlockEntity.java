package dev.nooktech.steel;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * The Blast Furnace (高炉): a shaft of firebrick ({@link BrickStructure#BLAST_FURNACE}) charged with iron and coke, its coke
 * both the fire and the carbon that takes the oxygen out of the ore; the iron runs out of its door as Pig Iron, the rock
 * and lime as Slag. Two charges:
 * <ul>
 * <li>Raw iron or iron ore, a Coke and its flux - limestone, as a Limestone Lump, one serving {@link #CHARGES_PER_LUMP}
 * charges - in {@link #TICKS_RAW} ticks.</li>
 * <li>Sinter, its flux baked into it already, and a Coke in {@link #TICKS_SINTER} ticks: the better way, as most of a real
 * furnace's charge is sinter now - and since the Crusher grinds a raw iron into two iron dust, two sinter, so twice the
 * pig iron from the ore.</li>
 * <li>Iron Pellets - iron dust pressed in Nookworks' Compressor - a Coke and their flux, in sinter's {@link #TICKS_SINTER}
 * ticks: the dust's iron and pace without a Sinter Machine, a Limestone Lump still taken as for ore (DECISIONS, "0.3.0's
 * content").</li>
 * </ul>
 * A block of raw iron smelts as the nine raw iron it is, in one go, as the Coke Oven bakes a block of coal (the user,
 * 2026-11-01): nine charges' time, nine Coke and flux for nine, nine Pig Iron out - it waits until all nine charges'
 * coke and flux are in, and says so ({@link TecStatus#MISSING_INGREDIENTS}). A Slag every {@link #PIG_PER_SLAG} pig iron.
 * It burns no power. Each run of pig iron is heard and seen out of its tap hole ({@link #tapped}).
 */
public class BlastFurnaceBlockEntity extends BrickFurnaceBlockEntity {
    public static final int ORE = 0;
    public static final int COKE = 1;
    public static final int FLUX = 2;
    public static final int PIG_IRON = 3;
    public static final int SLAG = 4;
    public static final int TICKS_RAW = 200;
    public static final int TICKS_SINTER = 100;
    public static final int CHARGES_PER_LUMP = 8;
    public static final int PIG_PER_SLAG = 2;
    private static final int[] FACES = {ORE, COKE, FLUX, PIG_IRON, SLAG};
    /** Any mod's coke (#c:coal_coke), as Immersive Engineering's and others' are shared. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> COKES = net.minecraft.tags.ItemTags.create(
            net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "coal_coke"));

    private int progress;
    /** Charges the lump already taken still serves. Saved. */
    private int fluxLeft;
    /** Pig iron run out since the last slag. Saved. */
    private int run;
    /** The game time its last pig iron was heard and seen run out, or -1 for none since it was loaded. Not saved. */
    private long tappedAt = -1;

    public BlastFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.BLAST_FURNACE.get(), pos, state, 5, PIG_IRON, 2);
    }

    @Override
    public BrickStructure structure() {
        return BrickStructure.BLAST_FURNACE;
    }

    @Override
    public TecLayout layout() {
        return TecLayout.BLAST_FURNACE;
    }

    public int fluxLeft() {
        return this.fluxLeft;
    }

    /** Sets how far through its job it is. Public for tests: a block of raw iron smelts for nine charges' time. */
    public void primeProgress(int progress) {
        this.progress = progress;
    }

    /** Whether {@code stack} is iron the furnace smelts as ore, with flux: raw iron, a block of it or iron ore, not sinter. */
    public static boolean ore(ItemStack stack) {
        return stack.is(Tags.Items.RAW_MATERIALS_IRON) || stack.is(Tags.BlockItems.STORAGE_BLOCKS_RAW_IRON.item()) || stack.is(Tags.BlockItems.ORES_IRON.item());
    }

    /** Whether {@code stack} takes flux: ore, and iron pellets (only sinter has its flux baked in). */
    public static boolean fluxed(ItemStack stack) {
        return ore(stack) || stack.is(TecItems.IRON_PELLETS.get());
    }

    /** Whether {@code stack} smelts at sinter's pace: sinter, and iron pellets. */
    public static boolean fast(ItemStack stack) {
        return stack.is(TecItems.SINTER.get()) || stack.is(TecItems.IRON_PELLETS.get());
    }

    /** Whether {@code stack} is its charge of iron: ore, sinter or iron pellets. */
    public static boolean iron(ItemStack stack) {
        return ore(stack) || fast(stack);
    }

    /** How many charges {@code stack} is: a raw iron, an ore, a sinter or a pellet one, a block of raw iron nine; anything else none. */
    public static int chargesIn(ItemStack stack) {
        return stack.is(Tags.BlockItems.STORAGE_BLOCKS_RAW_IRON.item()) ? 9 : iron(stack) ? 1 : 0;
    }

    /** The ticks the charge in it takes: a sinter's or a pellet's, an ore's, a block of raw iron's nine ores' time. */
    public int job() {
        ItemStack charge = this.items.get(ORE);
        return Math.max(1, MachineTuning.time(fast(charge) ? TICKS_SINTER : TICKS_RAW)) * Math.max(1, chargesIn(charge));
    }

    /** How many charges the lump in use and the lumps in its flux slot serve together. */
    private int fluxFor() {
        ItemStack lumps = this.items.get(FLUX);
        return this.fluxLeft + (lumps.is(TecItems.LIMESTONE_LUMP.get()) ? lumps.getCount() * CHARGES_PER_LUMP : 0);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlastFurnaceBlockEntity furnace) {
        ServerLevel server = (ServerLevel) level;
        if (furnace.ready(server, pos)) {
            // its ports given what it made before this tick, after the container under its door was: what is made now
            // goes there first next tick (r24 review, GM-03)
            furnace.tapOutlets(server, pos);
            furnace.work(server, pos);
        }
        furnace.showLamp(level, pos);
    }

    /** How often its outlets are tapped of what waits for them, at the most, in ticks: a run each, not a trickle. */
    public static final int TAP_EVERY = 20;
    /** When its outlets were last tapped. Not saved: a furnace just loaded taps at once. */
    private long outletsAt = Long.MIN_VALUE / 2;

    /**
     * Its Iron Tap's and Slag Notch's runs (FurnacePorts): what waits in its pig iron slot goes out of an Iron Tap, its
     * slag out of a Slag Notch, each where there is room for it - a container or a cart out from it, or the air to drop it
     * into - at most every {@link #TAP_EVERY} ticks, and not while redstone holds the furnace, nor what the container
     * under its door would take ({@link #belowTakes}: that fills first). With nothing to run out, its ports are still
     * looked at every {@link #TAP_EVERY} ticks, so one set in sideways is turned to face out before its first run (GM-03).
     */
    private void tapOutlets(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        if (this.items.get(PIG_IRON).isEmpty() && this.items.get(SLAG).isEmpty()) {
            if (now % TAP_EVERY == 0) {
                FurnacePorts.outlets(level, pos, TecMachineBlock.front(this.getBlockState()));
            }
            return;
        }
        if (now - this.outletsAt < TAP_EVERY || this.holdsOutput()) {
            return;
        }
        boolean ran = false;
        for (FurnacePorts.Outlet outlet : FurnacePorts.outlets(level, pos, TecMachineBlock.front(this.getBlockState()))) {
            int slot = outlet.kind() == FurnaceOutletBlock.Kind.IRON ? PIG_IRON : SLAG;
            ItemStack held = this.items.get(slot);
            if (held.isEmpty() || belowTakes(level, pos, held)) {
                continue;
            }
            BlockPos out = outlet.pos().relative(outlet.out());
            // not out of a tap into the open while another mod's pipe on the furnace draws it (FurnacePorts#give)
            ItemStack left = FurnacePorts.give(level, out, outlet.out(), held, FurnaceOutletBlock.lip(outlet.pos(), outlet.out(), outlet.kind()), pos);
            if (left.getCount() < held.getCount()) {
                this.items.set(slot, left);
                BlockState state = level.getBlockState(outlet.pos());
                if (state.getBlock() instanceof FurnaceOutletBlock block) {
                    block.ran(level, outlet.pos(), state);
                }
                ran = true;
            }
        }
        if (ran) {
            this.outletsAt = now;
            this.setChanged();
        }
    }

    /** Whether an Iron Tap stands in its sides: its pig iron is seen and heard running out there, not at its door. */
    private boolean tapsAtSide(ServerLevel level, BlockPos pos) {
        for (FurnacePorts.Outlet outlet : FurnacePorts.outlets(level, pos, TecMachineBlock.front(this.getBlockState()))) {
            if (outlet.kind() == FurnaceOutletBlock.Kind.IRON) {
                return true;
            }
        }
        return false;
    }

    private void work(ServerLevel level, BlockPos pos) {
        ItemStack charge = this.items.get(ORE);
        int count = chargesIn(charge);
        if (count == 0) {
            this.progress = 0;
            this.setStatus(this.tecIdleOrHeld(this.output));
            return;
        }
        ItemStack coke = this.items.get(COKE);
        if (!coke.is(COKES)) {
            this.setStatus(TecStatus.NO_FUEL);
            return;
        }
        boolean fluxed = fluxed(charge);
        if (fluxed && this.fluxLeft <= 0 && !this.items.get(FLUX).is(TecItems.LIMESTONE_LUMP.get())) {
            this.setStatus(TecStatus.NO_FLUX);
            return;
        }
        // a block of raw iron goes in whole: some coke and a lump in, short of nine charges' worth, it waits for the rest
        if (coke.getCount() < count || fluxed && this.fluxFor() < count) {
            this.setStatus(TecStatus.MISSING_INGREDIENTS);
            return;
        }
        int slag = (this.run + count) / PIG_PER_SLAG;
        java.util.List<ItemStack> made = slag > 0
                ? java.util.List.of(new ItemStack(TecItems.PIG_IRON.get(), count), new ItemStack(TecItems.SLAG.get(), slag))
                : java.util.List.of(new ItemStack(TecItems.PIG_IRON.get(), count));
        if (!this.fit(made)) {
            this.setStatus(this.tecOutputWaits());
            return;
        }
        if (!this.redstoneAllows()) {
            this.setStatus(TecStatus.REDSTONE);
            return;
        }
        this.setStatus(TecStatus.RUNNING);
        if (++this.progress >= this.job()) {
            this.progress = 0;
            if (fluxed) {
                for (int i = 0; i < count; i++) {
                    if (this.fluxLeft <= 0) {
                        this.items.get(FLUX).shrink(1);
                        this.fluxLeft = CHARGES_PER_LUMP;
                    }
                    this.fluxLeft--;
                }
            }
            boolean sinter = charge.is(TecItems.SINTER.get());
            charge.shrink(1);
            coke.shrink(count);
            made.forEach(this.output::store);
            this.run = (this.run + count) % PIG_PER_SLAG;
            // its pig iron counted to its owner; "First Blast" for those at the furnace, and the quest book's sinter
            dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.PIG_IRON_MADE, count);
            dev.nooktech.advancement.TecTriggers.didNear(level, pos, dev.nooktech.advancement.TecTriggers.PIG_IRON_TAPPED);
            if (sinter) {
                dev.nooktech.advancement.TecTriggers.didNear(level, pos, dev.nooktech.advancement.TecTriggers.SINTER_SMELTED);
            }
            if (!this.tapsAtSide(level, pos)) {
                this.tapped(level, pos);
            }
        }
        this.setChanged();
    }

    /**
     * A pig iron run out, heard and seen: the iron hissing out of its tap hole, a spurt of it thrown out and a lick of
     * flame, at the hole's middle - eight pixels across and nine up its front (tools/textures/gen_tec_steel.py's
     * taphole). Not again within SteelMachineBlockEntity#FINISH_GAP ticks, as a steel machine's job done is not: a
     * server's fast machine time runs charges out every few ticks.
     */
    private void tapped(ServerLevel level, BlockPos pos) {
        if (this.tappedAt >= 0 && level.getGameTime() - this.tappedAt < SteelMachineBlockEntity.FINISH_GAP) {
            return;
        }
        this.tappedAt = level.getGameTime();
        level.playSound(null, pos, TecSounds.BLAST_FURNACE_TAP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        // spread over the hole's face, not out from it
        Direction front = TecMachineBlock.front(this.getBlockState());
        Vec3 hole = BrickFurnaceBlock.inBlock(pos, front, 8, 9, 16.5);
        boolean alongX = front.getAxis() == Direction.Axis.Z;
        level.sendParticles(ParticleTypes.LAVA, hole.x, hole.y, hole.z, 6, alongX ? 0.08 : 0.02, 0.06, alongX ? 0.02 : 0.08, 0.0);
        level.sendParticles(ParticleTypes.FLAME, hole.x, hole.y, hole.z, 1, 0.0, 0.0, 0.0, 0.01);
    }

    /** The game time its last pig iron was heard and seen run out, or -1 for none since it was loaded (for tests). */
    public long tappedAt() {
        return this.tappedAt;
    }

    @Override
    public int guiProgress() {
        return this.progress;
    }

    /** Its status, and what the lump it has taken still serves: its slot may stand empty while that lump fluxes on. */
    @Override
    public void readout(java.util.function.Consumer<Component> lines) {
        super.readout(lines);
        if (this.fluxLeft > 0) {
            lines.accept(Component.translatable("gui.nooktech.blast_furnace.lump_left", this.fluxLeft, CHARGES_PER_LUMP).withColor(TecText.QUIET));
        }
    }

    @Override
    public int guiProgressMax() {
        return this.job();
    }

    /** What slot {@code slot} takes (SlotRules). */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case ORE -> iron(stack);
            case COKE -> stack.is(COKES);
            case FLUX -> stack.is(TecItems.LIMESTONE_LUMP.get());
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return FACES;
    }

    /** Another charge clicked in over the one smelting starts it over. */
    @Override
    protected void swapped(int slot) {
        if (slot == ORE) {
            this.progress = 0;
        }
    }

    /** What is left of a lump already taken, into its item when it is broken, and its own again when it is set down. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (this.fluxLeft > 0) {
            components.set(TecComponents.FLUX_LEFT.get(), this.fluxLeft);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        this.fluxLeft = Math.max(0, Math.min(CHARGES_PER_LUMP, components.getOrDefault(TecComponents.FLUX_LEFT.get(), 0)));
    }

    /** The lump's charges its item keeps as a component are left out of the block's data copied with it (a creative pick). */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("flux_left");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        output.putInt("flux_left", this.fluxLeft);
        output.putInt("run", this.run);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.fluxLeft = input.getIntOr("flux_left", 0);
        this.run = input.getIntOr("run", 0);
    }
}
