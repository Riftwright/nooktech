package dev.nooktech.tank;

import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.OneTank;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.Readout;
import dev.nookworks.machine.SightGlass;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * A Large Experience Tank (the user, 2026-11-03: Nookworks' Experience Tank's sixteen buckets overflow beside spawners and
 * fast Electric Furnaces): 256 buckets of liquid experience - any in {@code #c:experience}, as Nookworks' tank takes - in
 * a steel vessel. Tanks set one on another are one tank ({@link LargeExperienceTankColumn}): a pipe, a bucket or a
 * bottle at any of them fills the column from the bottom up and draws it from the top down, a comparator reads the whole
 * and Jade says it. Each keeps its own contents, shown in its windows ({@link LargeExperienceTankBlock#LEVEL}), and keeps
 * them in its item when broken, as Nookworks' Copper Tank keeps its own (its {@code fluid_contents}), one to a stack while
 * it holds any. No tap: what pours experience out as orbs is Nookworks' own tank, fed from this by a pipe.
 */
public class LargeExperienceTankBlockEntity extends BlockEntity implements Readout, DrawRights.Owned {
    /** What one tank holds: sixteen of Nookworks' Experience Tanks. */
    public static final int CAPACITY = 256_000;

    private final OneTank fluid = new OneTank(CAPACITY) {
        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.typeHolder().is(ExperienceFluids.EXPERIENCE);
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previous) {
            LargeExperienceTankBlockEntity.this.changed();
        }
    };
    /** The column through it, as a pipe beside it is handed it: made the first time it is asked for, then kept. */
    private @Nullable LargeExperienceTankColumn column;
    /**
     * Who set it down (filled in by Nookworks, as for its own blocks): a column joins only tanks whose owners may move
     * between them (LargeExperienceTankColumn), so a stranger's tank set under a claim's floor drew no claimed column dry (U4-1).
     */
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();

    public LargeExperienceTankBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LARGE_EXPERIENCE_TANK.get(), pos, state);
    }

    /** Its own tank, alone. */
    public ResourceHandler<FluidResource> fluidHandler() {
        return this.fluid;
    }

    /** What a pipe, a pump or another mod's machine beside it is handed: the column through it, following the stack. */
    public ResourceHandler<FluidResource> columnHandler() {
        if (this.column == null) {
            this.column = LargeExperienceTankColumn.following(this);
        }
        return this.column;
    }

    public FluidResource resource() {
        return this.fluid.getResource(0);
    }

    public int amount() {
        return this.fluid.getAmountAsInt(0);
    }

    /** Fills its own tank with Nookworks' liquid experience, past nothing: returns how much went in. */
    public int fill(int millibuckets) {
        return Move.insert(this.fluid, FluidResource.of(ExperienceFluids.SOURCE.get()), millibuckets);
    }

    /**
     * What changed in it: saved, its windows brought to its contents, and every comparator by the column told (one reads
     * the whole column).
     */
    private void changed() {
        this.setChanged();
        Level level = this.level;
        if (level == null || level.isClientSide()) {
            return;
        }
        SightGlass.show(this, LargeExperienceTankBlock.LEVEL, steps(this.amount()));
        for (LargeExperienceTankBlockEntity tank : LargeExperienceTankColumn.tanks(this)) {
            level.updateNeighbourForOutputSignal(tank.getBlockPos(), tank.getBlockState().getBlock());
        }
    }

    /** How high the liquid stands in its windows for {@code amount}: none only when empty, full only when all but full. */
    static int steps(int amount) {
        if (amount <= 0) {
            return 0;
        }
        return Math.max(1, Math.min(LargeExperienceTankBlock.STEPS, (int) Math.ceil(amount * (double) LargeExperienceTankBlock.STEPS / CAPACITY)));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server) {
            BlockPos pos = this.worldPosition;
            server.getServer().execute(() -> {
                SightGlass.show(this, LargeExperienceTankBlock.LEVEL, steps(this.amount()));
                LargeExperienceTankColumn.neighboursAskAgain(server, pos);
            });
        }
    }

    /** 0 to 15 for a comparator: the column's, as one tank. */
    public int comparatorSignal() {
        LargeExperienceTankColumn column = LargeExperienceTankColumn.following(this);
        int amount = column.amount();
        return amount <= 0 ? 0 : 1 + (int) ((long) amount * 14 / column.capacity());
    }

    /** Jade's line: the column's whole, in points too ("3 Large Experience Tanks: 120,000 / 768,000 mB (6,000 points)"). */
    @Override
    public void readout(Consumer<Component> lines) {
        LargeExperienceTankColumn column = LargeExperienceTankColumn.following(this);
        int tanks = column.tanks().size();
        int amount = column.amount();
        String key = tanks > 1 ? "gui.nooktech.large_experience_tank.column" : "gui.nooktech.large_experience_tank";
        lines.accept((amount <= 0 ? Component.translatable(key + ".empty", tanks, TecText.number(column.capacity()))
                : Component.translatable(key, tanks, TecText.number(amount), TecText.number(column.capacity()), TecText.number(ExperienceFluids.points(amount)))).withColor(TecText.QUIET));
    }

    /** Jade shows the liquid itself in its bar: here only the line, which says the column and its points. */
    @Override
    public void jade(Consumer<Component> lines) {
        this.readout(lines);
    }

    @Override
    public @Nullable UUID owner() {
        return this.owner;
    }

    @Override
    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    @Override
    public DrawRights drawRights() {
        return this.drawRights;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.fluid.serialize(output.child("fluid"));
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("fluid").ifPresent(this.fluid::deserialize);
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }

    /** Set down from an item that kept what it held: that, poured back. */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Tanks.forgetStackLimit(components);
        FluidStack held = components.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY).copy();
        if (!held.isEmpty() && held.getFluid().defaultFluidState().is(ExperienceFluids.EXPERIENCE)) {
            Tanks.set(this.fluid, held.getFluid(), Math.min(CAPACITY, held.getAmount()));
        }
    }

    /** Broken holding some: what it holds kept in its item (its loot table copies it), one to a stack. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (this.amount() > 0) {
            components.set(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.copyOf(new FluidStack(this.resource().getFluid(), this.amount())));
            Tanks.oneToAStack(components);
        }
    }

    /** What its item keeps as a component is left out of the block's data copied with it (a creative pick). */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("fluid");
    }
}
