package dev.nooktech.machine;

import java.util.ArrayList;
import java.util.List;

import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Base of the add-on's machines: Nookworks' own machine base (its slots as a container, an FE buffer kept in the item
 * when broken, a redstone mode, an owner for claims, saving), with the add-on's screen ({@link TecMachineMenu}).
 */
public abstract class TecMachineBlockEntity extends MachineBlockEntity implements TecMachineInfo {
    protected TecStatus tecStatus = TecStatus.IDLE;
    /**
     * What a save from before held in a slot the machine has no more - a speed gear in the old fitting of the Enchanter,
     * the Fishing Machine or the Auto Brewer, which take none now - to be given back, not lost with the slot.
     */
    private final List<ItemStack> retired = new ArrayList<>();
    /**
     * Fractions of a FE its working ticks owe, carried to the next ({@link #payTick}), as Nookworks' machines carry theirs
     * (its MachineBlockEntity#payWork). Not saved, as Nookworks' is not: a reload costs under a FE.
     */
    private double owed;

    protected TecMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity, int maxInsert,
            int maxExtract) {
        super(type, pos, state, slots, capacity, maxInsert, maxExtract);
    }

    /**
     * What a working tick at {@code exact} FE a tick costs now: whole FE, with the fraction the ticks before left
     * (Nookworks' MachineTuning#due, as its workCost), so that on average it pays exactly what its screen and Jade show.
     * Each tick rounded up on its own, a Pumpkin Carver with a gold gear showed 19 FE/t and paid 20 (the self-check of
     * 2026-11-28), as would any machine at a Nookworks energyUse or workTime setting that left a fraction. Never more than
     * it holds: an Arc Furnace at x16 on a server with energyUse at 8 wanted more for a tick than its store could ever
     * have, and stood "without power" with it full (the review of 2026-12-14).
     * <p>
     * A machine's {@code exact} is Nookworks' figure for a job of its length as made (MachineTuning#workEnergyExact(int,
     * int)), times its gear's: its job's power shared among the whole ticks the workTime setting makes of the job, so that
     * the job costs the same however they round. Divided by the setting alone, a Pumpkin Carver's forty ticks at 0.13 of
     * the time - five ticks, not 5.2 - carved a pumpkin for 308 FE, not 320 (Codex's review of 2026-12-26, NW-11). A
     * machine whose job its power setting shortens to whole ticks (the Auto Brewer, Dye Works, Tar Still) rounds those
     * before the workTime setting comes to them, so that the setting's is the one rounding its power is shared over.
     */
    protected int tickCost(double exact) {
        return (int) Math.min(this.energy().getCapacityAsLong(), MachineTuning.due(this.owed, exact));
    }

    /** Pays a working tick at {@code exact} FE a tick, {@link #tickCost}, and carries the fraction on. */
    protected void payTick(double exact) {
        int due = MachineTuning.due(this.owed, exact);
        int cost = this.tickCost(exact);
        this.owed = cost < due ? 0 : this.owed + exact - cost; // what its store cannot hold is let go, not owed
        this.addEnergy(-cost);
    }

    /**
     * Pays {@code fe} of a Data Bank's standing power from its store: whether it held it. One whose whole store is less than
     * that - a deck at a bank of two uses, on a server with energyUse at 10 - pays with a full store: it never held the sum,
     * and the bank beside two full machines stood unpowered until its book was lost (the review of 2026-12-14).
     */
    protected boolean payBank(long fe) {
        long due = Math.min(fe, this.energy().getCapacityAsLong());
        if (this.energyStored() < due) {
            return false;
        }
        this.addEnergy((int) -due);
        this.setChanged();
        return true;
    }

    @Override
    public TecStatus machineStatus() {
        return this.tecStatus;
    }

    /**
     * Why what it made waits in it: held by redstone (Nookworks' {@code holdsOutput}: stopped, it hands nothing out), or
     * no room where it goes - Nookworks' {@code outputWaits} in the add-on's statuses.
     */
    protected TecStatus tecOutputWaits() {
        return this.holdsOutput() ? TecStatus.REDSTONE : TecStatus.OUTPUT_BLOCKED;
    }

    /**
     * Idle - or, stopped by redstone with something it made still in {@code output}, held: the screen says why it
     * waits, as Nookworks' {@code idleOrHeld}.
     */
    protected TecStatus tecIdleOrHeld(OutputBuffer output) {
        return this.holdsOutput() && output.holdsAny() ? TecStatus.REDSTONE : TecStatus.IDLE;
    }

    /**
     * A sound a client hears in time with what it shows (the Auto Crafter's ram on its plate, the Pumpkin Carver's knife
     * going in, the Baler's strokes), played now from the machine's client ticker through Nookworks' MachineBlock
     * #soundInStep: at the loudness the player's machine-sound setting asks, none at 0 (the sound check of 2026-11-14,
     * A8: played at full of their own, the setting never reached them), its pitch a little varied each time as a work
     * sound's is. Played through the level, which sounds only on a client, so a machine's block entity - common code -
     * names no client class: a dedicated server has none to load.
     */
    protected static void playCue(Level level, BlockPos pos, SoundEvent sound) {
        dev.nookworks.block.MachineBlock.soundInStep(level, pos, sound);
    }

    /** Opens its screen for {@code player}: the add-on's machine screen, unless the machine has one of its own. */
    public void openScreen(Player player) {
        TecMachineMenu.open(player, this);
    }

    /**
     * Keeps, to give back, what the save being read held in slot {@code slot}: one the machine had once and has no more
     * (its save names slots by number). One past the machine's slots Nookworks' base keeps itself ({@code leftovers}, put
     * out by {@link #giveBackRetired}): kept here too, it came back twice (the review of 2026-12-14).
     */
    protected void retireSlot(ValueInput input, int slot) {
        if (slot >= this.getContainerSize()) {
            return;
        }
        for (ItemStackWithSlot saved : input.listOrEmpty("Items", ItemStackWithSlot.CODEC)) {
            if (saved.slot() == slot && !saved.stack().isEmpty()) {
                this.retired.add(saved.stack());
            }
        }
    }

    /**
     * Gives back on top of the machine what {@link #retireSlot} kept, and what the base kept of slots past its own; its ticks
     * call this, as the save is read with no level.
     */
    protected void giveBackRetired(Level level, BlockPos pos) {
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            this.putOutLeftovers(server, pos);
        }
        if (!this.retired.isEmpty()) {
            for (ItemStack stack : this.retired) {
                // it lies there until it is fetched: nobody dropped it, and a machine may give it back with no one near - a
                // Quarry that digs on keeps its own chunk loaded, and its old books were gone five minutes after the
                // world opened, its owner still at home (2026-12-22)
                ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, stack);
                item.setUnlimitedLifetime();
                level.addFreshEntity(item);
            }
            this.retired.clear();
            this.setChanged();
        }
    }

    /** Broken before its first tick, it gives back what it kept to give back with its slots. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            this.giveBackRetired(this.level, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.retired.isEmpty()) {
            output.store("retired_parts", ItemStack.CODEC.listOf(), List.copyOf(this.retired));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.retired.clear();
        input.read("retired_parts", ItemStack.CODEC.listOf()).ifPresent(this.retired::addAll);
    }

    /**
     * Shows {@code value} as its block's {@code property} - what it holds, drawn from outside (a bottle in its place, the
     * sifter's tray loaded, the feeder's trough filled) - set only when it changes and told to clients alone, as
     * Nookworks' status lamp is ({@link #showLamp}).
     */
    protected <T extends Comparable<T>> void show(Level level, BlockPos pos, Property<T> property, T value) {
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(property) && !state.getValue(property).equals(value)) {
            level.setBlock(pos, state.setValue(property, value), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Sets what it found this tick. Nookworks is told it as its own status (guiStatus): running for any of the add-on's
     * ways of being at work - its status lamp lit for them - and otherwise what {@link TecStatus#told} says, so a stop
     * for a reason to see to is heard and rings a Machine Bell as a Nookworks machine's does.
     */
    protected void setStatus(TecStatus status) {
        this.tecStatus = status;
        this.status = status.working() ? dev.nookworks.machine.MachineStatus.RUNNING : status.told();
    }

    @Override
    public int guiEnergyRate() {
        return 0;
    }

    /** Every slot from every side, unless the machine says otherwise. */
    @Override
    public int[] getSlotsForFace(net.minecraft.core.Direction side) {
        int[] all = new int[this.getContainerSize()];
        for (int i = 0; i < all.length; i++) {
            all[i] = i;
        }
        return all;
    }

    /**
     * What a comparator reads from it, 0 to 15 (its block asks: TecMachineBlock#getAnalogOutputSignal): how full the
     * slots of its work are, as a chest's fill is read - its inputs and results, a bottle place full with its one bottle.
     * Its fittings are left out: a part fitted is no stock (a Quarry, whose only slots are its books, read 15 for ever; a
     * Wire Drawer with a gear and nothing to draw, 1). 0 for a machine with no slots of work - unless it says otherwise.
     */
    public int comparatorSignal() {
        TecLayout layout = this.layout();
        float fill = 0;
        int counted = 0;
        for (int slot = 0; slot < Math.min(this.getContainerSize(), layout.slotCount()); slot++) {
            TecLayout.Spot spot = layout.spots().get(slot);
            if (spot.fitting()) {
                continue;
            }
            counted++;
            ItemStack held = this.getItem(slot);
            if (!held.isEmpty()) {
                fill += (float) held.getCount() / (spot.single() ? 1 : Math.min(this.getMaxStackSize(held), held.getMaxStackSize()));
            }
        }
        return counted == 0 ? 0 : Mth.lerpDiscrete(fill / counted, 0, 15);
    }

    /** Nothing out through a face, unless the machine says otherwise. */
    @Override
    public boolean canTakeItemThroughFace(int slot, net.minecraft.world.item.ItemStack stack, net.minecraft.core.Direction side) {
        return false;
    }

    /**
     * Its status line as Jade shows it (Nookworks' Jade plugin reads it through Readout): its screen's words - how far a
     * job is along, figures with their thousands marked, a battery's flow unsigned - in its tone's colour, as Nookworks'
     * machines' lines are.
     */
    @Override
    public Component status() {
        return this.tecStatus.line(this.layout(), this.guiProgress(), this.guiProgressMax(), this.guiEnergyRate()).copy()
                .withColor(this.tecStatus.colour());
    }
}
