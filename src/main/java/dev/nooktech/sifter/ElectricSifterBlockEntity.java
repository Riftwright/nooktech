package dev.nooktech.sifter;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.NookworksConfig;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.block.entity.SifterBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Electric Sifter: sifts as Nookworks' Sifter does - its tables, its Brass Mesh, its Farmer's Delight swap, all
 * Nookworks' own ({@link SifterBlockEntity#sift}) - but on power, its screen shaken by a motor: four times the Sifter's
 * pace with no gear (a block in a quarter of the server's sifterTicks), and as fast through the mesh, since a shaken
 * screen does not slow on a fine mesh as one emptied by its own weight does. It costs power, so it must do more than the
 * Sifter does for nothing. A speed gear makes it faster again (x2 to x16, at the gears' power); past a block a tick, a
 * fast gear sifts several in one, so every gear counts. What it sifts goes into the container below, or waits in its nine
 * result slots.
 */
public class ElectricSifterBlockEntity extends TecMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int MESH = 1;
    public static final int FIRST_RESULT = 2;
    public static final int RESULTS = 9;
    public static final int GEAR = FIRST_RESULT + RESULTS;
    public static final int FE_PER_TICK = 20;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: enough for its top gear's draw (velarium's x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    /** How many times Nookworks' Sifter's pace it sifts at with no gear. */
    public static final int PACE = 4;
    private static final int[] FROM_ABOVE_AND_SIDES = {INPUT};
    private static final int[] FROM_BELOW;

    static {
        FROM_BELOW = new int[RESULTS];
        for (int i = 0; i < RESULTS; i++) {
            FROM_BELOW[i] = FIRST_RESULT + i;
        }
    }

    /**
     * How far through the block being sifted, in ticks of Nookworks' Sifter (a block is done at {@link #job}); a part of
     * one, as a gear of the data map's may go at any speed.
     */
    private double progress;
    private final OutputBuffer output = new OutputBuffer(this.items, FIRST_RESULT, RESULTS).heldWhile(this::holdsOutput);

    public ElectricSifterBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ELECTRIC_SIFTER.get(), pos, state, GEAR + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.ELECTRIC_SIFTER;
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    private boolean fine() {
        return this.items.get(MESH).is(ModItems.BRASS_MESH.get());
    }

    /** A block's work: Nookworks' Sifter's ticks a block (its sifterTicks, the server's machine time on it), mesh or none. */
    public static int job() {
        return Math.max(1, MachineTuning.time(NookworksConfig.SIFTER_TICKS.getAsInt()));
    }

    /** How much of a block's work a working tick does: four of the Sifter's ticks, times the gear's speed. */
    public double pace() {
        return PACE * this.gear().speed();
    }

    /** Ticks a block takes now, rounded, never under one (a fast gear sifts several a tick: {@link #blocksPerTick}). */
    public int ticksPerBlock() {
        return Math.max(1, (int) Math.round(job() / this.pace()));
    }

    /** Blocks it sifts a tick, working: a quarter of one with no gear at the default pace, over three with velarium. */
    public double blocksPerTick() {
        return this.pace() / job();
    }

    /** Power a working tick draws now. */
    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, NookworksConfig.SIFTER_TICKS.getAsInt()) * this.gear().energy();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ElectricSifterBlockEntity sifter) {
        ServerLevel server = (ServerLevel) level;
        sifter.output.flush(server, pos);
        ItemStack input = sifter.items.get(INPUT);
        if (sifter.output.blocked()) {
            sifter.setStatus(sifter.tecOutputWaits());
        } else if (input.isEmpty() || !SifterBlockEntity.canSift(server, input)) {
            sifter.progress = 0;
            sifter.setStatus(sifter.tecIdleOrHeld(sifter.output));
        } else if (!sifter.redstoneAllows()) {
            sifter.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = sifter.energyPerTick();
            if (sifter.energyStored() < sifter.tickCost(exact)) {
                sifter.setStatus(TecStatus.NO_POWER);
            } else {
                sifter.payTick(exact);
                sifter.setStatus(TecStatus.RUNNING);
                sifter.work(server, pos, input);
                sifter.setChanged();
            }
        }
        sifter.showLamp(level, pos);
        sifter.show(level, pos, ElectricSifterBlock.HEAP, ElectricSifterBlock.Heap.of(sifter.items.get(INPUT)));
    }

    /**
     * A tick's work: its pace's worth of the Sifter's ticks, each block's worth done sifted - so a gear that does a block
     * and a half a tick does three in two ticks - while there is input left and room for what it gives. What it could
     * not use waits at a block's worth.
     */
    private void work(ServerLevel level, BlockPos pos, ItemStack input) {
        int job = job();
        this.progress += this.pace();
        while (this.progress >= job && !input.isEmpty() && !this.output.blocked()) {
            this.progress -= job;
            ItemStack one = input.copyWithCount(1);
            List<ItemStack> results = SifterBlockEntity.sift(level, pos, one, this.fine());
            input.shrink(1);
            dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.ITEMS_SIFTED, 1);
            // told to Nookworks as its own Sifter's sifting is (its machine_jobs and machine_made, and the pack's quests
            // through nookworks:machine_job: a soul soil find): before its results go into the buffer, which empties them
            dev.nookworks.machine.MachineJobs.done(level, pos, this.getBlockState(), this.owner(), null, java.util.List.of(one), results, true);
            this.soundOf(level, pos, one);
            for (ItemStack result : results) {
                this.output.store(result);
            }
        }
        this.progress = Math.min(this.progress, job);
        this.output.flush(level, pos);
    }

    /**
     * What it sifts giving way, softer, heard now and then as Nookworks' Sifter's is - about as often a second as there,
     * however fast it goes, so a fast one does not run into a patter.
     */
    private void soundOf(ServerLevel level, BlockPos pos, ItemStack sifted) {
        int often = Math.max(3, (int) Math.round(3 * this.pace()));
        if (level.getRandom().nextInt(often) == 0) {
            Optional<Holder<SoundEvent>> sound = sifted.getItem() instanceof BlockItem block
                    ? block.getBlock().defaultBlockState().getSounds(level).breakSound() : SoundEvents.SAND.breakSound();
            BlockSounds.play(level, null, pos, sound, SoundSource.BLOCKS, 0.35F, 1.1F + level.getRandom().nextFloat() * 0.15F);
        }
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return (int) Math.min(this.progress, job());
    }

    @Override
    public int guiProgressMax() {
        return job();
    }

    /**
     * What slot {@code slot} takes, as the client knows it too (SlotRules): what Nookworks sifts, the Brass Mesh, a speed
     * gear. The server also asks for a sifting table (canPlaceItem).
     */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> stack.is(SifterBlockEntity.SIFTABLE);
            case MESH -> stack.is(ModItems.BRASS_MESH.get());
            case GEAR -> SpeedGear.of(stack) != null;
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack) && (slot != INPUT || !(this.level instanceof ServerLevel server) || SifterBlockEntity.canSift(server, stack));
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot >= FIRST_RESULT && slot < FIRST_RESULT + RESULTS;
    }

    /** Broken, it drops what it kept back for want of room, with its slots. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    /**
     * Its status, and what is fitted in it - the mesh under its input, then the speed gear - as its other geared machines
     * read in Jade: a sifter's catch hangs on its mesh, and Jade said nothing of either.
     */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        for (int slot : new int[] {MESH, GEAR}) {
            ItemStack fitted = this.items.get(slot);
            if (!fitted.isEmpty()) {
                lines.accept(Component.translatable("gui.nooktech.jade.fitted", fitted.getHoverName()).withColor(TecText.QUIET));
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        // as it is, a part of a tick and all: cut to whole ticks, a gear between speeds lost a part at every save
        output.putDouble("progress", this.progress);
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = Math.max(0, input.getDoubleOr("progress", 0));
        this.output.load(input);
    }
}
