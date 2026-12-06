package dev.nooktech.steel;

import java.util.List;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Sinter Machine (焼結機): {@link #DUST} iron dust and a limestone powder fired together on its grate into
 * {@link #DUST} Sinter - the porous cake, its flux in it already, that a blast furnace takes faster than ore and without a
 * lump of limestone besides. A Coke Breeze in its own slot, if there is one, is burnt through the bed as real sinter
 * strands burn theirs, and the batch comes out {@link #WITH_BREEZE} Sinter (the user, 2026-11-03); without one it fires
 * as before. A heat machine: its burners take the power setting. 40 FE/t, 100 ticks a batch.
 */
public class SinterMachineBlockEntity extends SteelMachineBlockEntity {
    public static final int IRON = 0;
    public static final int LIMESTONE = 1;
    public static final int RESULT = 2;
    /** The Coke Breeze's slot: after the result, so a world's machines keep their slots where they were. */
    public static final int BREEZE = 3;
    public static final int DUST = 2;
    /** What a batch fired with a Coke Breeze makes. */
    public static final int WITH_BREEZE = 3;
    public static final int FE_PER_TICK = 40;
    public static final int TICKS = 100;
    private static final int[] IN = {IRON, LIMESTONE, BREEZE};
    /** Any mod's iron dust (#c:dusts/iron), as Nookworks' Crusher may give another's. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> IRON_DUSTS = net.minecraft.tags.ItemTags.create(
            net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "dusts/iron"));
    private static final int[] OUT = {RESULT};

    public SinterMachineBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.SINTER_MACHINE.get(), pos, state, 4, RESULT, 1, -1, FE_PER_TICK);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.SINTER_MACHINE;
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
        if (this.items.get(IRON).getCount() < DUST || !this.items.get(IRON).is(IRON_DUSTS)
                || !this.items.get(LIMESTONE).is(TecItems.LIMESTONE_POWDER.get())) {
            return null;
        }
        return List.of(new ItemStack(TecItems.SINTER.get(), this.breeze() ? WITH_BREEZE : DUST));
    }

    /** Whether the batch is fired with a Coke Breeze. */
    private boolean breeze() {
        return this.items.get(BREEZE).is(TecItems.COKE_BREEZE.get());
    }

    /** Nothing in: idle (a breeze waiting alone is nothing to work on); something in, short of a batch: waiting for the rest. */
    @Override
    protected TecStatus waiting() {
        return this.items.get(IRON).isEmpty() && this.items.get(LIMESTONE).isEmpty() ? TecStatus.IDLE : TecStatus.MISSING_INGREDIENTS;
    }

    @Override
    protected void consume(ServerLevel level) {
        if (this.breeze()) {
            this.items.get(BREEZE).shrink(1);
        }
        this.items.get(IRON).shrink(DUST);
        this.items.get(LIMESTONE).shrink(1);
    }

    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case IRON -> stack.is(IRON_DUSTS);
            case LIMESTONE -> stack.is(TecItems.LIMESTONE_POWDER.get());
            case BREEZE -> stack.is(TecItems.COKE_BREEZE.get());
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
}
