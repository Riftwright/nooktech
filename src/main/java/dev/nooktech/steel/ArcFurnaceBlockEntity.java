package dev.nooktech.steel;

import java.util.List;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Arc Furnace (電気アーク炉 - so named that it is not taken for Nookworks' Electric Furnace, which only bakes): an arc
 * struck from a Graphite Electrode melts Nookworks' Scrap down into Steel, {@link #SCRAP_PER_STEEL} scrap to a steel, the
 * electrode burning away a little with every melt as a real one does (a point of its durability each), Slag every
 * {@link #STEEL_PER_SLAG}. Scrap is mixed metal - Nookworks' Recycler gives copper back as the same scrap as iron - and
 * what is not iron goes off as slag (the user, 2026-11-01: 2:1, a slag every second steel; a scrap a steel made copper
 * junk about three times the best steel ore). The second road to steel, with no coke and no ore: the Recycler's scrap
 * and a great deal of power. A heat machine: its arc takes the power setting. 160 FE/t, 100 ticks a steel. A melt done
 * breaks off in a burst of sparks at its electrodes.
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
    private static final int[] IN = {INPUT, ELECTRODE};
    private static final int[] OUT = {STEEL, SLAG};

    /** Steel melted since the last slag. Saved. */
    private int melted;

    public ArcFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ARC_FURNACE.get(), pos, state, 4, STEEL, 2, -1, FE_PER_TICK);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.ARC_FURNACE;
    }

    @Override
    protected int ticks() {
        return TICKS;
    }

    @Override
    protected int fePerTick() {
        return FE_PER_TICK;
    }

    @Override
    protected List<ItemStack> results() {
        ItemStack scrap = this.items.get(INPUT);
        if (!scrap.is(ModRecycling.SCRAP.get()) || scrap.getCount() < SCRAP_PER_STEEL
                || !this.items.get(ELECTRODE).is(TecItems.GRAPHITE_ELECTRODE.get())) {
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

    @Override
    protected void consume(ServerLevel level) {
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
            case INPUT -> stack.is(ModRecycling.SCRAP.get());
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
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("melted", this.melted);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.melted = input.getIntOr("melted", 0);
    }
}
