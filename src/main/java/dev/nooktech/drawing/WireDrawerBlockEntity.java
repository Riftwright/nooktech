package dev.nooktech.drawing;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Wire Drawer (伸線機): draws an ingot into wire through its diamond die, two capstans hauling it - a copper ingot into
 * four Copper Wire, an iron ingot into four Iron Wire (the data map {@code nooktech:wire_drawing}, {@link WireDrawing}),
 * forty ticks an ingot at 20 FE/t, as Nookworks' machines reckon both (its workTime and energyUse). Its capstans turn, so
 * a speed gear makes it faster at the gears' power (DECISIONS: gears only where gears make sense); past an ingot a tick
 * a fast gear draws several in one, as the Electric Sifter sifts. What it draws goes into the container below, or waits in
 * its output; a job is finished only when its wire has room there, so nothing it makes is kept out of sight.
 */
public class WireDrawerBlockEntity extends TecMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int GEAR = 2;
    public static final int FE_PER_TICK = 20;
    public static final int TICKS_PER_INGOT = 40;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: enough for its top gear's draw (velarium's x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    private static final int[] FROM_ABOVE_AND_SIDES = {INPUT};
    private static final int[] FROM_BELOW = {OUTPUT};

    /**
     * How far through the ingot being drawn, in ungeared ticks (an ingot is done at {@link #job}); a part of one, as a gear
     * of the data map's may go at any speed.
     */
    private double progress;
    private final OutputBuffer output = new OutputBuffer(this.items, OUTPUT, 1).heldWhile(this::holdsOutput);
    /**
     * What its capstans last showed wound on them, and when there was last something in it to draw: they stay wound for
     * Nookworks' lamp's hold after the input runs dry, so ingots fed one by one, each drawn before the next comes, do not
     * have the drums flicker bare between them (a block change, sent and redrawn, each time). Not saved.
     */
    private WireDrawerBlock.Wound shown = WireDrawerBlock.Wound.NONE;
    private long lastLoaded = Long.MIN_VALUE / 2;

    public WireDrawerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.WIRE_DRAWER.get(), pos, state, GEAR + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.WIRE_DRAWER;
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    /** An ingot's work: forty ticks, the server's machine time on it. */
    public static int job() {
        return Math.max(1, MachineTuning.time(TICKS_PER_INGOT));
    }

    /** Ingots it draws a tick, working: a fortieth of one with no gear, two fifths with velarium. */
    public double ingotsPerTick() {
        return this.gear().speed() / job();
    }

    /** Power a working tick draws now. */
    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, TICKS_PER_INGOT) * this.gear().energy();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WireDrawerBlockEntity drawer) {
        ServerLevel server = (ServerLevel) level;
        drawer.output.flush(server, pos);
        WireDrawing drawing = WireDrawing.of(drawer.items.get(INPUT));
        if (drawing == null) {
            drawer.progress = 0;
            drawer.setStatus(drawer.tecIdleOrHeld(drawer.output));
        } else if (!drawer.output.fits(drawing.output())) {
            // the wire waits for room in the full container below (with none there it is dropped out, as Nookworks')
            drawer.setStatus(drawer.tecOutputWaits());
        } else if (!drawer.redstoneAllows()) {
            drawer.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = drawer.energyPerTick();
            if (drawer.energyStored() < drawer.tickCost(exact)) {
                drawer.setStatus(TecStatus.NO_POWER);
            } else {
                drawer.payTick(exact);
                drawer.setStatus(TecStatus.RUNNING);
                drawer.work(server, pos);
                drawer.setChanged();
            }
        }
        drawer.showLamp(level, pos);
        drawer.showWound(level, pos);
    }

    /** Shows on its capstans what is in it to draw - or, for the lamp's hold after it runs dry, what was. */
    private void showWound(Level level, BlockPos pos) {
        WireDrawerBlock.Wound now = wound(WireDrawing.of(this.items.get(INPUT)));
        if (now != WireDrawerBlock.Wound.NONE) {
            this.shown = now;
            this.lastLoaded = level.getGameTime();
        } else if (level.getGameTime() - this.lastLoaded < LAMP_HOLD) {
            now = this.shown;
        }
        this.show(level, pos, WireDrawerBlock.WOUND, now);
    }

    /**
     * A tick's work: its gear's speed in ungeared ticks, and every ingot's worth done drawn - so a gear that does an ingot
     * and a half a tick draws three in two ticks - while there is an ingot left and room for its wire. What it could not
     * use waits at an ingot's worth.
     */
    private void work(ServerLevel level, BlockPos pos) {
        int job = job();
        this.progress += this.gear().speed();
        while (this.progress >= job) {
            ItemStack input = this.items.get(INPUT);
            WireDrawing drawing = WireDrawing.of(input);
            if (drawing == null || !this.output.fits(drawing.output())) {
                break;
            }
            this.progress -= job;
            input.shrink(1);
            this.output.store(drawing.output());
            dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.WIRE_DRAWN, drawing.output().getCount());
        }
        this.progress = Math.min(this.progress, job);
        this.output.flush(level, pos);
    }

    /** What its capstans show wound on them for {@code drawing}: the wire's metal, or bare drums for nothing to draw. */
    static WireDrawerBlock.Wound wound(@Nullable WireDrawing drawing) {
        if (drawing == null) {
            return WireDrawerBlock.Wound.NONE;
        }
        return drawing.result().value() == TecItems.IRON_WIRE.get() || drawing.result().value() == TecItems.STEEL_WIRE.get()
                ? WireDrawerBlock.Wound.IRON : WireDrawerBlock.Wound.COPPER;
    }

    /** Another item clicked in over the one being drawn starts the job over. */
    @Override
    protected void swapped(int slot) {
        if (slot == INPUT) {
            this.progress = 0;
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

    /** What slot {@code slot} takes, as the client knows it too (SlotRules): what the drawing map draws, a speed gear. */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> WireDrawing.of(stack) != null;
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
        return side == Direction.DOWN && slot == OUTPUT;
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
