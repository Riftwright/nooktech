package dev.nooktech.steel;

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The Arc Furnace (電気アーク炉 - so named that it is not taken for Nookworks' Electric Furnace, which only bakes): an arc
 * struck from a Graphite Electrode melts Nookworks' Scrap down into Steel, {@link #SCRAP_PER_STEEL} scrap to a steel, the
 * electrode burning away a little with every melt as a real one does (a point of its durability each), Slag every
 * {@link #STEEL_PER_SLAG}. Scrap is mixed metal - Nookworks' Recycler gives copper back as the same scrap as iron - and
 * what is not iron goes off as slag (the user, 2026-11-01: 2:1, a slag every second steel; a scrap a steel made copper
 * junk about three times the best steel ore). The second road to steel, with no coke and no ore: the Recycler's scrap
 * and a great deal of power. A heat machine: its arc takes the power setting. 160 FE/t, 100 ticks a steel. A melt done
 * breaks off in a burst of sparks at its electrodes.
 *
 * <p>The same arc melts stone into lava (the user, 2026-12-25 and 26: 「アーク炉から溶岩作るとかどうかな」, 「アーク炉に丸石や
 * スラグを入れる→溶岩できる→タンクに溜める→発電機に入れる」): what its table lists ({@link ArcMelting}, an item data map
 * a pack or another mod adds to), one at a time, into a tank of {@link #LAVA_TANK} mB of its own - nothing for the
 * container below. The electrode must be in, and is not worn: it wears by the steel it makes. The lava is drawn off by a
 * Lava Pipe set to pull, or into a bucket in its Liquid tab; with no room for a melt's lava it waits and says so. Melting
 * costs more power than Nookworks' Generator gets back out of the lava (ArcMelting#FE_PER_MB), so the loop never pays -
 * at the two mods' settings as made: a server's own can turn it round. Scrap is steel's, whatever a table says of it.
 */
public class ArcFurnaceBlockEntity extends SteelMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int ELECTRODE = 1;
    public static final int STEEL = 2;
    public static final int SLAG = 3;
    public static final int FE_PER_TICK = 160;
    public static final int TICKS = 100;
    public static final int SCRAP_PER_STEEL = 2;
    public static final int STEEL_PER_SLAG = 2;
    /** Its lava tank, in mB: four buckets, as the other machines' tanks. */
    public static final int LAVA_TANK = 4_000;
    private static final int[] IN = {INPUT, ELECTRODE};
    private static final int[] OUT = {STEEL, SLAG};

    /** Steel melted since the last slag. Saved. */
    private int melted;
    /** The lava it has melted: drawn from only, by a pipe set to pull or a bucket in its Liquid tab. Saved. */
    private final FluidStacksResourceHandler lava = Tanks.tank(LAVA_TANK, fluid -> fluid == Fluids.LAVA, false, true, this::setChanged);

    public ArcFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ARC_FURNACE.get(), pos, state, 4, STEEL, 2, -1, FE_PER_TICK);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.ARC_FURNACE;
    }

    /** A steel's time, or the stone's in it: its lava's ({@link ArcMelting#ticks}). */
    @Override
    protected int ticks() {
        ArcMelting melting = this.melting();
        return melting != null ? melting.ticks() : TICKS;
    }

    /** Whether {@code stack} is melted into lava: listed in the table, and no scrap, which is steel's. */
    public static boolean melts(ItemStack stack) {
        return !stack.is(ModRecycling.SCRAP.get()) && ArcMelting.of(stack) != null;
    }

    /** What the stone in it melts into, or null with none in. */
    private @Nullable ArcMelting melting() {
        ItemStack input = this.items.get(INPUT);
        return melts(input) ? ArcMelting.of(input) : null;
    }

    /** Its lava tank, as a pipe or a bucket sees it: drawn from only. */
    public ResourceHandler<FluidResource> fluids() {
        return this.lava;
    }

    public int lavaStored() {
        return this.lava.getAmountAsInt(0);
    }

    /** Sets the lava in its tank. Public for tests. */
    public void primeLava(int amount) {
        Tanks.set(this.lava, Fluids.LAVA, Math.clamp(amount, 0, LAVA_TANK));
    }

    @Override
    protected int fePerTick() {
        return FE_PER_TICK;
    }

    @Override
    protected List<ItemStack> results() {
        if (!this.items.get(ELECTRODE).is(TecItems.GRAPHITE_ELECTRODE.get())) {
            return null;
        }
        if (this.melting() != null) {
            return List.of(); // lava, into its tank: nothing for the container below
        }
        ItemStack scrap = this.items.get(INPUT);
        if (!scrap.is(ModRecycling.SCRAP.get()) || scrap.getCount() < SCRAP_PER_STEEL) {
            return null;
        }
        ItemStack steel = new ItemStack(TecItems.STEEL_INGOT.get());
        return this.melted + 1 >= STEEL_PER_SLAG ? List.of(steel, new ItemStack(TecItems.SLAG.get())) : List.of(steel);
    }

    /**
     * Nothing in: idle; scrap and no electrode: no arc to strike; an electrode and too little scrap for a melt: waiting for
     * the rest (its screen says how much a steel takes), not "nothing to work on".
     */
    @Override
    protected TecStatus waiting() {
        return this.items.get(INPUT).isEmpty() ? TecStatus.IDLE
                : !this.items.get(ELECTRODE).is(TecItems.GRAPHITE_ELECTRODE.get()) ? TecStatus.NO_ELECTRODE : TecStatus.MISSING_INGREDIENTS;
    }

    /** A stone's lava with no room in the tank: it waits, the stone unmelted, and says so. */
    @Override
    protected @Nullable TecStatus stopped() {
        ArcMelting melting = this.melting();
        return melting != null && LAVA_TANK - this.lavaStored() < melting.lava() ? TecStatus.TANK_FULL : null;
    }

    @Override
    protected void consume(ServerLevel level) {
        ArcMelting melting = this.melting();
        if (melting != null) {
            // stone: one into the tank; the electrode strikes the arc and is not worn by it
            this.items.get(INPUT).shrink(1);
            Tanks.set(this.lava, Fluids.LAVA, Math.min(LAVA_TANK, this.lavaStored() + melting.lava()));
            return;
        }
        this.items.get(INPUT).shrink(SCRAP_PER_STEEL);
        ItemStack electrode = this.items.get(ELECTRODE);
        // used up, heard as the same electrode breaking in an Electrolytic Cell is (r21 round 3, T3-3: it went in silence)
        electrode.hurtAndBreak(1, level, null, item -> level.playSound(null, this.worldPosition, SoundEvents.ITEM_BREAK.value(),
                SoundSource.BLOCKS, 0.8F, 0.8F + level.getRandom().nextFloat() * 0.4F));
        this.melted = this.melted + 1 >= STEEL_PER_SLAG ? 0 : this.melted + 1;
        dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.STEEL_MADE, 1);
        dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.STEEL_FROM_SCRAP, 1);
    }

    /**
     * The arc broken off as the melt is done: a burst of sparks thrown off each electrode's foot where it goes down
     * through the roof, or, the rig not drawn under a block over it, out of the slag door's sill - where it arcs while it
     * works too (BrickFurnaceBlock.Machine#animateTick).
     */
    @Override
    protected void finished(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, TecSounds.ARC_FURNACE_DONE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        BlockState state = this.getBlockState();
        Direction front = TecMachineBlock.front(state);
        if (state.hasProperty(BrickFurnaceBlock.ArcFurnace.RIG) && !state.getValue(BrickFurnaceBlock.ArcFurnace.RIG)) {
            // spread along the sill, which runs across its front
            Vec3 sill = BrickFurnaceBlock.inBlock(pos, front, 6.5, 3.5, 16.3);
            boolean alongX = front.getAxis() == Direction.Axis.Z;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, sill.x, sill.y, sill.z, 10, alongX ? 0.12 : 0.02, 0.02, alongX ? 0.02 : 0.12, 0.1);
            return;
        }
        for (double[] rod : BrickFurnaceBlock.ELECTRODES) {
            Vec3 foot = BrickFurnaceBlock.inBlock(pos, front, rod[0], 16.2, rod[1]);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, foot.x, foot.y, foot.z, 5, 0.03, 0.02, 0.03, 0.1);
        }
    }

    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> stack.is(ModRecycling.SCRAP.get()) || melts(stack);
            case ELECTRODE -> stack.is(TecItems.GRAPHITE_ELECTRODE.get());
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUT : IN;
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.LAVA, this.lavaStored(), LAVA_TANK));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.lava : null;
    }

    @Override
    protected void heldFluids(Consumer<FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.lava));
    }

    @Override
    protected void restoreFluid(FluidStack fluid) {
        if (!Tanks.restore(this.lava, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("melted", this.melted);
        this.lava.serialize(output.child("lava"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.melted = input.getIntOr("melted", 0);
        input.child("lava").ifPresent(this.lava::deserialize);
    }
}
