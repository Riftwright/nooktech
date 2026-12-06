package dev.nooktech.steel;

import java.util.List;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.upgrade.SpeedGear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Converter (転炉): oxygen (air, in the first ones) blown through molten pig iron burns most of its carbon away - the heat of that burning keeps it
 * molten - and leaves Steel; what the blow oxidizes of the iron's silicon and manganese floats off as Slag, one every
 * {@link #STEEL_PER_SLAG} steel. Its blower turns, so a speed gear makes it blow harder (DECISIONS: gears where something
 * turns). 60 FE/t, 80 ticks a steel. A blow done dies away with a gout of molten metal thrown up out of its mouth.
 */
public class ConverterBlockEntity extends SteelMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int STEEL = 1;
    public static final int SLAG = 2;
    public static final int GEAR = 3;
    public static final int FE_PER_TICK = 60;
    public static final int TICKS = 80;
    public static final int STEEL_PER_SLAG = 4;
    private static final int[] IN = {INPUT};
    /** Any mod's pig iron (#c:ingots/pig_iron). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> PIG_IRONS = net.minecraft.tags.ItemTags.create(
            net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "ingots/pig_iron"));
    private static final int[] OUT = {STEEL, SLAG};

    /** Steel blown since the last slag. Saved. */
    private int blown;

    public ConverterBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.CONVERTER.get(), pos, state, 4, STEEL, 2, GEAR, FE_PER_TICK);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.CONVERTER;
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
        if (!this.items.get(INPUT).is(PIG_IRONS)) {
            return null;
        }
        ItemStack steel = new ItemStack(TecItems.STEEL_INGOT.get());
        return this.blown + 1 >= STEEL_PER_SLAG ? List.of(steel, new ItemStack(TecItems.SLAG.get())) : List.of(steel);
    }

    @Override
    protected void consume(ServerLevel level) {
        this.items.get(INPUT).shrink(1);
        this.blown = this.blown + 1 >= STEEL_PER_SLAG ? 0 : this.blown + 1;
        dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.STEEL_MADE, 1);
    }

    /**
     * The blow dying away, and the last of it thrown up out of the vessel's mouth as molten metal: the mouth two pixels
     * across in the middle of its nose, 15.5 pixels up, where it blows sparks while it works
     * (BrickFurnaceBlock.Machine#animateTick).
     */
    @Override
    protected void finished(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, TecSounds.CONVERTER_DONE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Vec3 mouth = BrickFurnaceBlock.inBlock(pos, TecMachineBlock.front(this.getBlockState()), 8, 15.5, 8);
        level.sendParticles(ParticleTypes.LAVA, mouth.x, mouth.y, mouth.z, 8, 0.04, 0.02, 0.04, 0.0);
    }

    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> stack.is(PIG_IRONS);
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
        return side == Direction.DOWN ? OUT : IN;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("blown", this.blown);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.blown = input.getIntOr("blown", 0);
    }
}
