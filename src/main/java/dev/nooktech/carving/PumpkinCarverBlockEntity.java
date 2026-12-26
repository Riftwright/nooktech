package dev.nooktech.carving;

import java.util.List;
import java.util.function.Consumer;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Pumpkin Carver (カボチャくり抜き機; the user, 2026-10-31, for Halloween): a pumpkin in, a Carved Pumpkin and its
 * seeds out of the bottom - into the container below, or dropped out under it - a seed more than shears give (five to
 * their four), as a machine that scoops it clean should. A small machine on a Machine Chassis, no steel in it, drawing
 * little: 8 FE/t, forty ticks a pumpkin. Its turntable turns, so a speed gear makes it faster at the gears' power; past
 * a pumpkin a tick a fast gear carves several in one, as the Wire Drawer draws.
 * <p>
 * On its lid the pumpkin being carved stands on a turntable before the knife (PumpkinCarverRenderer): each pumpkin begun
 * is told to the players near as a block event with how long it takes, and their clients play the carving through - the
 * knife's three cuts into its back, the face it leaves, the table turning it round to show it.
 */
public class PumpkinCarverBlockEntity extends TecMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int FIRST_RESULT = 1;
    public static final int RESULTS = 2;
    public static final int GEAR = FIRST_RESULT + RESULTS;
    public static final int FE_PER_TICK = 8;
    public static final int TICKS_PER_PUMPKIN = 40;
    /** The seeds a pumpkin gives: shears give four. */
    public static final int SEEDS = 5;
    public static final int CAPACITY = 10_000;
    /** What it takes in a tick: enough for its top gear's draw (velarium's x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    /** The block event telling the players near that a pumpkin is begun; its parameter how many ticks it takes. */
    public static final int CARVE_EVENT = 1;
    /**
     * The fewest ticks a pumpkin is played through in on its table (PumpkinCarverRenderer), its knife's three cuts heard
     * as they go in; a quicker one is spun through, heard now and then (PumpkinCarverBlock#soundsAtRandom).
     */
    public static final int SHOWN = 14;
    /** Where the knife's three cuts end, in parts of a pumpkin's time. */
    public static final float CUT = 0.45F;
    /** The fewest ticks between two pumpkins heard finished: a fast gear's eight a second were one long rattle. */
    private static final int CARVE_SOUND_EVERY = 10;
    private static final int[] FROM_ABOVE_AND_SIDES = {INPUT};
    private static final int[] FROM_BELOW = {FIRST_RESULT, FIRST_RESULT + 1};

    /** How far through the pumpkin being carved, in ungeared ticks (a pumpkin is done at {@link #job}). */
    private double progress;
    private final OutputBuffer output = new OutputBuffer(this.items, FIRST_RESULT, RESULTS).heldWhile(this::holdsOutput);
    /**
     * Whether the pumpkin being carved has been told begun to the players near, and the tick the last was (the server's
     * clock, so it tells one a tick at most). Not saved: a machine just loaded tells its pumpkin anew.
     */
    private boolean told;
    private long toldAt = Long.MIN_VALUE;
    /** On a client: when the pumpkin on the table was begun (its own clock), and how many ticks it takes. */
    private long carveAt = Long.MIN_VALUE / 2;
    private int carveTicks;
    /** On a client: how many of the knife's three cuts into that pumpkin have been heard (three while none is to come). */
    private int cutsHeard = 3;
    /** When a pumpkin was last heard finished (the server's clock). Not saved. */
    private long carveSoundAt = Long.MIN_VALUE / 2;

    public PumpkinCarverBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.PUMPKIN_CARVER.get(), pos, state, GEAR + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.PUMPKIN_CARVER;
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    /** A pumpkin's work: forty ticks, the server's machine time on it. */
    public static int job() {
        return Math.max(1, MachineTuning.time(TICKS_PER_PUMPKIN));
    }

    /** Pumpkins it carves a tick, working: a fortieth of one with no gear, two fifths with velarium. */
    public double pumpkinsPerTick() {
        return this.gear().speed() / job();
    }

    /** Ticks a pumpkin takes now, rounded, never under one. */
    public int ticksPerPumpkin() {
        return Math.max(1, (int) Math.round(job() / this.gear().speed()));
    }

    /** Power a working tick draws now. */
    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, TICKS_PER_PUMPKIN) * this.gear().energy();
    }

    /** What a pumpkin gives: the Carved Pumpkin, and its seeds. */
    public static ItemStack carved() {
        return new ItemStack(Items.CARVED_PUMPKIN);
    }

    public static ItemStack seeds() {
        return new ItemStack(Items.PUMPKIN_SEEDS, SEEDS);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PumpkinCarverBlockEntity carver) {
        ServerLevel server = (ServerLevel) level;
        carver.output.flush(server, pos);
        ItemStack input = carver.items.get(INPUT);
        if (!input.is(Items.PUMPKIN)) {
            carver.progress = 0;
            carver.told = false;
            carver.setStatus(carver.tecIdleOrHeld(carver.output));
        } else if (!carver.output.fits(List.of(carved(), seeds()))) {
            // what it carves waits for room in the full container below (with none there it is dropped out, as Nookworks')
            carver.setStatus(carver.tecOutputWaits());
        } else if (!carver.redstoneAllows()) {
            carver.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = carver.energyPerTick();
            if (carver.energyStored() < carver.tickCost(exact)) {
                carver.setStatus(TecStatus.NO_POWER);
            } else {
                carver.payTick(exact);
                carver.setStatus(TecStatus.RUNNING);
                carver.work(server, pos);
                carver.setChanged();
            }
        }
        carver.showLamp(level, pos);
        carver.show(level, pos, PumpkinCarverBlock.LOADED, carver.items.get(INPUT).is(Items.PUMPKIN));
    }

    /**
     * A tick's work: its gear's speed in ungeared ticks, and every pumpkin's worth done carved - so a gear that does a
     * pumpkin and a half a tick carves three in two ticks - while there is a pumpkin left and room for what it gives (both
     * at once: room for each alone left the seeds kept back out of sight). A pumpkin begun is told to the players near;
     * one finished is heard, as shears carving one are - twice a second at most.
     */
    private void work(ServerLevel level, BlockPos pos) {
        int job = job();
        if (!this.told) {
            this.tell(level, pos);
        }
        this.progress += this.gear().speed();
        boolean carvedOne = false;
        while (this.progress >= job) {
            ItemStack input = this.items.get(INPUT);
            if (!input.is(Items.PUMPKIN) || !this.output.fits(List.of(carved(), seeds()))) {
                break;
            }
            this.progress -= job;
            input.shrink(1);
            this.output.store(carved());
            this.output.store(seeds());
            carvedOne = true;
            this.told = false;
        }
        this.progress = Math.min(this.progress, job);
        if (carvedOne) {
            if (level.getGameTime() - this.carveSoundAt >= CARVE_SOUND_EVERY) {
                this.carveSoundAt = level.getGameTime();
                level.playSound(null, pos, SoundEvents.PUMPKIN_CARVE, SoundSource.BLOCKS, 0.6F, 0.95F + level.getRandom().nextFloat() * 0.1F);
            }
            if (this.items.get(INPUT).is(Items.PUMPKIN)) {
                this.tell(level, pos);
            }
        }
        this.output.flush(level, pos);
    }

    /** Tells the players near that a pumpkin is begun, and how many ticks it takes: once a tick at most. */
    private void tell(ServerLevel level, BlockPos pos) {
        this.told = true;
        if (level.getGameTime() != this.toldAt) {
            this.toldAt = level.getGameTime();
            level.blockEvent(pos, this.getBlockState().getBlock(), CARVE_EVENT, toByte(this.ticksPerPumpkin()));
        }
    }

    /**
     * {@code ticks} as a block event carries it, one byte: up to 200 as they are, past that in steps of four (a server's
     * machine time may make a pumpkin 400 ticks, which reached its players as 144: shown carved long before it was).
     */
    public static int toByte(int ticks) {
        return ticks <= 200 ? ticks : Math.min(255, 200 + (ticks - 200 + 3) / 4);
    }

    /** The ticks {@link #toByte} stands for. */
    public static int fromByte(int sent) {
        return sent <= 200 ? sent : 200 + (sent - 200) * 4;
    }

    /**
     * A pumpkin begun, on a client near it: when, and how long it takes, for its renderer (PumpkinCarverRenderer) and for
     * its knife's three cuts, heard as each goes in ({@link #clientTick}), not at random moments beside them.
     */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == CARVE_EVENT) {
            if (this.level != null && this.level.isClientSide()) {
                this.carveBegun(this.level.getGameTime(), fromByte(param));
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /**
     * On a client: a pumpkin begun at {@code now} (its own clock) that takes {@code ticks}, to be drawn and its cuts heard;
     * one quicker than {@link #SHOWN} is spun through, its cuts not heard one by one.
     */
    public void carveBegun(long now, int ticks) {
        this.carveAt = now;
        this.carveTicks = Math.max(1, ticks);
        this.cutsHeard = this.carveTicks >= SHOWN ? 0 : 3;
    }

    /**
     * On a client, each tick: whether one of the knife's cuts is heard at {@code now} - six tenths of the way through each
     * of the three, as the renderer draws them (they end at {@link #CUT} of the pumpkin's time). Each once, late by a tick
     * if the client's clock skipped one; none once the pumpkin is done, its table on to the next; and none while the
     * carver stands as {@code state} shows it - its pumpkin taken out, or the carver stopped for power or by redstone -
     * where its renderer draws no knife going in: that cut is passed by unheard, as one over a still table would ring out
     * of nowhere.
     */
    public boolean cutHeard(long now, BlockState state) {
        if (this.cutsHeard >= 3) {
            return false;
        }
        long into = now - this.carveAt;
        if (into < Math.round(this.carveTicks * CUT * (this.cutsHeard + 0.6F) / 3)) {
            return false;
        }
        this.cutsHeard++;
        return into < this.carveTicks && state.getValue(PumpkinCarverBlock.LOADED) && state.getValue(MachineBlockEntity.RUNNING);
    }

    /** A client's tick: the knife's cuts heard in time with its renderer's (a block entity has no sound of its own). */
    public static void clientTick(Level level, BlockPos pos, BlockState state, PumpkinCarverBlockEntity carver) {
        if (carver.cutHeard(level.getGameTime(), state)) {
            playCue(level, pos, TecSounds.PUMPKIN_CARVER_RUN.get());
        }
    }

    /** When the pumpkin on its table was begun (a client's own clock), for its renderer. */
    public long carveAt() {
        return this.carveAt;
    }

    /** How many ticks the pumpkin on its table takes, for its renderer. */
    public int carveTicks() {
        return this.carveTicks;
    }

    /** Another item clicked in over the pumpkin being carved starts the job over. */
    @Override
    protected void swapped(int slot) {
        if (slot == INPUT) {
            this.progress = 0;
            this.told = false;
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

    /** Its status, and the gear fitted in it, as Nookworks' geared machines read in Jade with the add-on. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        ItemStack gear = this.items.get(GEAR);
        if (!gear.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", gear.getHoverName()).withColor(TecText.QUIET));
        }
    }

    /** What slot {@code slot} takes, as the client knows it too (SlotRules): a pumpkin, a speed gear. */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> stack.is(Items.PUMPKIN);
            case GEAR -> SpeedGear.of(stack) != null;
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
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

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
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
