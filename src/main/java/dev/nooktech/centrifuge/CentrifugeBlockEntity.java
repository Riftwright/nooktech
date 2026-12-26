package dev.nooktech.centrifuge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.oil.OilFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The Centrifuge (遠心分離機): the add-on's end-game separator, a rotor spun fast on its lid ({@link Spin} says what it
 * takes and gives). One item a job at {@link #FE_PER_TICK} FE/t - the heaviest steady draw of the add-on's one-block
 * machines (the Wire Drawer 20, Nookworks' Vacuum Distiller 60), a rotor at speed being what it is: {@link Spin#TICKS}
 * ticks a Scrap, a Crude Salt or an Oil Cake, {@link Spin#VELARIUM_TICKS} a velarium run (Slag or a gravel; 16,000 FE),
 * a third of the thirty seconds once Nookworks' session's bound (the user, 2026-12-19), so one machine makes an ingot's
 * dust in about forty minutes. Its rotor turns, so a speed gear
 * spins it faster at the gears' power, a fast gear doing several jobs a tick, as the Wire Drawer does - a velarium run
 * too, at the gear's full speed (the user, 2026-11-03: no cap).
 * <p>
 * The Velarium Dust and the Limestone Powder are built up in it ({@link #velarium}, {@link #limestone}: a share each run,
 * saved), a whole one given when the count reaches it; the vegetable oil goes into its tank ({@link #TANK}), out of its
 * sides into a pipe or a tank that takes it, or drawn by a bucket or a bottle in its screen's Liquid tab. What it
 * makes goes into the container below, or waits in its outputs; a job is finished only when all it gives has room, so
 * nothing is kept out of sight.
 */
public class CentrifugeBlockEntity extends TecMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int GEAR = 1;
    public static final int FIRST_RESULT = 2;
    public static final int RESULTS = 2;
    public static final int FE_PER_TICK = 80;
    public static final int CAPACITY = 40_000;
    /** What it takes in a tick: enough for its top gear's draw (velarium's x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    public static final int TANK = 4_000;
    /** The oil it pushes out a side, at most, a tick. */
    public static final int PUSH_RATE = 100;
    /** The rotor's speed at full spin, in degrees a tick, and how fast it gains and loses it (degrees a tick, each tick). */
    public static final float ROTOR_TOP = 30.0F;
    public static final float ROTOR_GAIN = 1.5F;
    public static final float ROTOR_COAST = 0.6F;
    private static final int[] FROM_ABOVE_AND_SIDES = {INPUT};
    private static final int[] FROM_BELOW = {FIRST_RESULT, FIRST_RESULT + 1};

    /** How far through the item being spun, in ungeared ticks (an item is done at {@link #job(Spin)}). */
    private double progress;
    /** The Velarium Dust built up, in sixths of one ({@link Spin#VELARIUM_WHOLE}). Saved. */
    private int velarium;
    /** The Limestone Powder built up, in quarters of one ({@link Spin#LIMESTONE_WHOLE}). Saved. */
    private int limestone;
    private final OutputBuffer output = new OutputBuffer(this.items, FIRST_RESULT, RESULTS).heldWhile(this::holdsOutput);
    private final FluidStacksResourceHandler oil = Tanks.tank(TANK, fluid -> fluid == OilFluids.SOURCE.get(), false, true, this::setChanged);
    /** On a client: the rotor's angle and speed, in degrees, turned on each tick (clientTick). Not saved. */
    private float rotorAngle;
    private float rotorSpeed;

    public CentrifugeBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.CENTRIFUGE.get(), pos, state, FIRST_RESULT + RESULTS, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.CENTRIFUGE;
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    /** An item's work: its spin's ticks ({@link Spin#ticks}), or a short run's for nothing it takes. */
    public static int job(@Nullable Spin spin) {
        return spin == null ? Math.max(1, MachineTuning.time(Spin.TICKS)) : spin.ticks();
    }

    /** What its input spins as now, or null. */
    public @Nullable Spin spinning() {
        return Spin.of(this.items.get(INPUT));
    }

    /** How many ungeared ticks a working tick does: its gear's speed, on whatever it spins. */
    public double pace() {
        return this.gear().speed();
    }

    /** Items it spins a tick, working, of what is in it now: a velarium run a two-hundredth of one with no gear. */
    public double itemsPerTick() {
        return this.pace() / job(this.spinning());
    }

    /** Power a working tick draws now: its gear's, for a run of what is in it. */
    public double energyPerTick() {
        Spin spin = this.spinning();
        return MachineTuning.workEnergyExact(FE_PER_TICK, spin == null ? Spin.TICKS : spin.made()) * this.gear().energy();
    }

    /** Its oil tank, as a pipe, a bucket or a bottle sees it: drawn from only. */
    public ResourceHandler<FluidResource> fluids() {
        return this.oil;
    }

    public int oilStored() {
        return this.oil.getAmountAsInt(0);
    }

    /** The Velarium Dust built up, in sixths of one. */
    public int velariumShare() {
        return this.velarium;
    }

    /** The Limestone Powder built up, in quarters of one. */
    public int limestoneShare() {
        return this.limestone;
    }

    /** Sets the Velarium Dust built up, in sixths. Public for tests: a dust nearly done without five runs first. */
    public void primeVelarium(int share) {
        this.velarium = Math.clamp(share, 0, Spin.VELARIUM_WHOLE - 1);
        this.setChanged();
    }

    /** Sets the Limestone Powder built up, in quarters. Public for tests. */
    public void primeLimestone(int share) {
        this.limestone = Math.clamp(share, 0, Spin.LIMESTONE_WHOLE - 1);
        this.setChanged();
    }

    /** Sets the oil in its tank. Public for tests. */
    public void primeOil(int amount) {
        Tanks.set(this.oil, OilFluids.SOURCE.get(), amount);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CentrifugeBlockEntity centrifuge) {
        ServerLevel server = (ServerLevel) level;
        centrifuge.output.flush(server, pos);
        centrifuge.pushOil(server, pos);
        Spin spin = Spin.of(centrifuge.items.get(INPUT));
        if (spin == null) {
            centrifuge.progress = 0;
            centrifuge.setStatus(centrifuge.tecIdleOrHeld(centrifuge.output));
        } else if (centrifuge.items.get(INPUT).getCount() < spin.takes()) {
            centrifuge.setStatus(TecStatus.MISSING_INGREDIENTS); // a lone Scrap waits for its second
        } else if (!centrifuge.output.fits(centrifuge.gives(spin))) {
            centrifuge.setStatus(centrifuge.tecOutputWaits());
        } else if (TANK - centrifuge.oilStored() < spin.oil()) {
            centrifuge.setStatus(TecStatus.TANK_FULL);
        } else if (!centrifuge.redstoneAllows()) {
            centrifuge.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = centrifuge.energyPerTick();
            if (centrifuge.energyStored() < centrifuge.tickCost(exact)) {
                centrifuge.setStatus(TecStatus.NO_POWER);
            } else {
                centrifuge.payTick(exact);
                centrifuge.setStatus(TecStatus.RUNNING);
                centrifuge.work(server, pos);
                centrifuge.setChanged();
            }
        }
        centrifuge.showLamp(level, pos);
    }

    /**
     * On a client, each tick: the rotor gathers speed while its lamp is lit (Nookworks' lamp, held a moment after the last
     * job, so items fed one by one keep it spinning) and runs down slowly after, as a heavy rotor does.
     */
    public static void clientTick(Level level, BlockPos pos, BlockState state, CentrifugeBlockEntity centrifuge) {
        boolean running = state.getOptionalValue(MachineBlockEntity.RUNNING).orElse(false);
        centrifuge.rotorSpeed = nextSpeed(centrifuge.rotorSpeed, running);
        centrifuge.rotorAngle = (centrifuge.rotorAngle + centrifuge.rotorSpeed) % 360.0F;
    }

    /** The rotor's speed a tick after {@code speed}, gaining toward {@link #ROTOR_TOP} while running, else coasting to rest. */
    public static float nextSpeed(float speed, boolean running) {
        return running ? Math.min(ROTOR_TOP, speed + ROTOR_GAIN) : Math.max(0.0F, speed - ROTOR_COAST);
    }

    /** The rotor's angle for its renderer, {@code partialTicks} into the tick. */
    public float rotorAngle(float partialTicks) {
        return this.rotorAngle + this.rotorSpeed * partialTicks;
    }

    /** The rotor's speed now, in degrees a tick (for its renderer and tests). */
    public float rotorSpeed() {
        return this.rotorSpeed;
    }

    /** What finishing a run of {@code spin} now gives: its products, and a dust or a powder whose share it completes. */
    private List<ItemStack> gives(Spin spin) {
        List<ItemStack> gives = new ArrayList<>(spin.products());
        if (this.velarium + spin.velarium() >= Spin.VELARIUM_WHOLE) {
            gives.add(new ItemStack(TecItems.VELARIUM_DUST.get()));
        }
        if (this.limestone + spin.limestone() >= Spin.LIMESTONE_WHOLE) {
            gives.add(new ItemStack(TecItems.LIMESTONE_POWDER.get()));
        }
        return gives;
    }

    /**
     * A tick's work: its gear's speed in ungeared ticks, and every item's worth done spun - while there is an item left,
     * room for all it gives and for its oil. What it could not use waits at an item's worth.
     */
    private void work(ServerLevel level, BlockPos pos) {
        this.advance(level, pos, this.pace());
    }

    /**
     * {@code ticks} ungeared ticks of work on what is in it, and every item's worth done spun. Public for tests: the runs
     * of a velarium rate, ten seconds each, are counted without waiting them out.
     */
    public void advance(ServerLevel level, BlockPos pos, double ticks) {
        this.progress += ticks;
        while (true) {
            ItemStack input = this.items.get(INPUT);
            Spin spin = Spin.of(input);
            if (spin == null || input.getCount() < spin.takes()) {
                break;
            }
            int job = job(spin);
            if (this.progress < job) {
                break;
            }
            List<ItemStack> gives = this.gives(spin);
            if (!this.output.fits(gives) || TANK - this.oilStored() < spin.oil()) {
                break;
            }
            this.progress -= job;
            input.shrink(spin.takes());
            this.velarium += spin.velarium();
            if (this.velarium >= Spin.VELARIUM_WHOLE) {
                this.velarium -= Spin.VELARIUM_WHOLE;
                dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.VELARIUM_DUST_MADE, 1);
            }
            // its owner's spinning counted: what goes to Velarium Dust is its works' day's share (TecWorks), the rest its
            // other spinning (scrap, crude salt, oil cake)
            if (spin.velarium() > 0) {
                dev.nooktech.advancement.TecWorks.worked(level, this.owner(), dev.nooktech.advancement.TecWorks.Kind.CENTRIFUGE);
            } else {
                dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.CENTRIFUGED, spin.takes());
            }
            this.limestone += spin.limestone();
            if (this.limestone >= Spin.LIMESTONE_WHOLE) {
                this.limestone -= Spin.LIMESTONE_WHOLE;
            }
            if (spin.oil() > 0) {
                Tanks.set(this.oil, OilFluids.SOURCE.get(), this.oilStored() + spin.oil());
            }
            gives.forEach(this.output::store);
        }
        this.progress = Math.min(this.progress, job(this.spinning()));
        this.setChanged();
        this.output.flush(level, pos);
    }

    /** Its oil out of its sides, into whatever beside it takes it. */
    private void pushOil(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (this.oilStored() <= 0) {
                return;
            }
            ResourceHandler<FluidResource> there = level.getCapability(Capabilities.Fluid.BLOCK, pos.relative(side), side.getOpposite());
            if (there == null) {
                continue;
            }
            int sent = dev.nooktech.machine.TecTanks.push(there, FluidResource.of(OilFluids.SOURCE.get()), this.oilStored(), PUSH_RATE);
            if (sent > 0) {
                Tanks.set(this.oil, OilFluids.SOURCE.get(), this.oilStored() - sent);
                this.setChanged();
            }
        }
    }

    /** Another item clicked in over the one being spun starts the job over. */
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
        return (int) Math.min(this.progress, job(this.spinning()));
    }

    @Override
    public int guiProgressMax() {
        return job(this.spinning());
    }

    /** Its extra figure: the Velarium Dust built up, in sixths, for its screen's arrow. */
    @Override
    public int guiExtra() {
        return this.velarium;
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.VEGETABLE_OIL, this.oilStored(), TANK));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.oil : null;
    }

    /** Its status, the gear fitted in it and the Velarium Dust built up, as Jade shows them. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        ItemStack gear = this.items.get(GEAR);
        if (!gear.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", gear.getHoverName()).withColor(TecText.QUIET));
        }
        if (this.velarium > 0) {
            lines.accept(Component.translatable("gui.nooktech.centrifuge.velarium", this.velarium, Spin.VELARIUM_WHOLE).withColor(TecText.QUIET));
        }
    }

    /** What slot {@code slot} takes, as the client knows it too (SlotRules): what it spins now, a speed gear. */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> Spin.of(stack) != null;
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
        return side == Direction.DOWN && this.output.isResult(slot);
    }

    /** Broken, it drops what it kept back for want of room, with its slots; its oil goes with its item. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    @Override
    protected void heldFluids(Consumer<FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.oil));
    }

    @Override
    protected void restoreFluid(FluidStack fluid) {
        if (!Tanks.restore(this.oil, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    /** The dust and powder built up, into its item when it is broken (as its power and oil), and its own when set down. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (this.velarium > 0) {
            components.set(TecComponents.VELARIUM_DUST_SIXTHS.get(), this.velarium);
        }
        if (this.limestone > 0) {
            components.set(TecComponents.LIMESTONE_PROGRESS.get(), this.limestone);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        this.velarium = Math.clamp(components.getOrDefault(TecComponents.VELARIUM_DUST_SIXTHS.get(), 0), 0, Spin.VELARIUM_WHOLE - 1);
        this.limestone = Math.clamp(components.getOrDefault(TecComponents.LIMESTONE_PROGRESS.get(), 0), 0, Spin.LIMESTONE_WHOLE - 1);
    }

    /** What its item keeps as components is left out of the block's data copied with it (a creative pick). */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("velarium_dust_sixths");
        output.discard("limestone_progress");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("progress", this.progress);
        output.putInt("velarium_dust_sixths", this.velarium);
        output.putInt("limestone_progress", this.limestone);
        this.oil.serialize(output.child("oil"));
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = Math.max(0, input.getDoubleOr("progress", 0));
        // counted in sixths since the gravels came in; a save from before counted eighteenths (Slag's share), taken over
        // at the sixths it had whole
        int sixths = input.getIntOr("velarium_dust_sixths", -1);
        this.velarium = Math.clamp(sixths >= 0 ? sixths : input.getIntOr("velarium_dust_progress", 0) / 3, 0, Spin.VELARIUM_WHOLE - 1);
        this.limestone = Math.clamp(input.getIntOr("limestone_progress", 0), 0, Spin.LIMESTONE_WHOLE - 1);
        input.child("oil").ifPresent(this.oil::deserialize);
        this.output.load(input);
    }
}
