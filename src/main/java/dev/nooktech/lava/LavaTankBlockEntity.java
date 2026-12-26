package dev.nooktech.lava;

import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.experience.Move;
import dev.nookworks.feature.DrawRights;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * A Lava Tank: sixteen buckets of lava in a steel vessel, lava and nothing else. Tanks set one on another are one tank
 * ({@link LavaTankColumn}): a pipe or a bucket at any of them fills the column from the bottom up and draws it from the
 * top down, a comparator reads the whole and Jade says it. Each keeps its own contents, shown in its windows
 * ({@link LavaTankBlock#LEVEL}), and keeps them in its item when broken, as Nookworks' Copper Tank keeps its own (its
 * {@code fluid_contents}), one to a stack while it holds any. It pours nothing out by itself: a Lava Pipe set to pull
 * draws it, as the Large Experience Tank is drawn.
 */
public class LavaTankBlockEntity extends BlockEntity implements Readout, DrawRights.Owned {
    /** What one tank holds: sixteen buckets, as Nookworks' own tanks. */
    public static final int CAPACITY = 16_000;

    private final OneTank fluid = new OneTank(CAPACITY) {
        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.getFluid() == Fluids.LAVA;
        }

        @Override
        protected void onContentsChanged(int index, FluidStack previous) {
            LavaTankBlockEntity.this.changed();
        }
    };
    /** The column through it, as a pipe beside it is handed it: made the first time it is asked for, then kept. */
    private @Nullable LavaTankColumn column;
    /**
     * Who set it down (filled in by Nookworks, as for its own blocks): a column joins only tanks whose owners may move
     * between them (LavaTankColumn), so a stranger's tank set under a claim's floor draws no claimed column dry.
     */
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();
    /**
     * Emptied, its windows show the last of the lava until this game time, and it gives its light until then: lava that
     * only passes through - in by one pipe and drawn at once by another - would light it and darken it within a tick,
     * every time (a Lava Pipe's ports wait the same, {@link LavaPipeBlockEntity#SHOW_FOR}). Not saved: loaded, a tank
     * shows what it holds.
     */
    private long darkAt;

    public LavaTankBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LAVA_TANK.get(), pos, state);
    }

    /** Its own tank, alone. */
    public ResourceHandler<FluidResource> fluidHandler() {
        return this.fluid;
    }

    /** What a pipe or another mod's machine beside it is handed: the column through it, following the stack. */
    public ResourceHandler<FluidResource> columnHandler() {
        if (this.column == null) {
            this.column = LavaTankColumn.following(this);
        }
        return this.column;
    }

    public FluidResource resource() {
        return this.fluid.getResource(0);
    }

    public int amount() {
        return this.fluid.getAmountAsInt(0);
    }

    /** Fills its own tank with lava: returns how much went in. */
    public int fill(int millibuckets) {
        return Move.insert(this.fluid, FluidResource.of(Fluids.LAVA), millibuckets);
    }

    /**
     * What changed in it: saved, its windows brought to its contents, and every comparator by the column told (one reads
     * the whole column).
     */
    private void changed() {
        this.setChanged();
        if (!(this.level instanceof ServerLevel level)) {
            return;
        }
        this.show(level);
        for (LavaTankBlockEntity tank : LavaTankColumn.tanks(this)) {
            level.updateNeighbourForOutputSignal(tank.getBlockPos(), tank.getBlockState().getBlock());
        }
    }

    /** How high the lava stands in its windows for {@code amount}: none only when empty, full only when all but full. */
    static int steps(int amount) {
        if (amount <= 0) {
            return 0;
        }
        return Math.max(1, Math.min(LavaTankBlock.STEPS, (int) Math.ceil(amount * (double) LavaTankBlock.STEPS / CAPACITY)));
    }

    /**
     * Brings its windows to what it holds. Emptied while they show lava, they keep the last of it - and the tank its
     * light - for {@link LavaPipeBlockEntity#SHOW_FOR} ticks more, counted from the last time it was emptied.
     */
    private void show(ServerLevel level) {
        int step = steps(this.amount());
        BlockState state = this.getBlockState();
        if (step > 0 || !state.hasProperty(LavaTankBlock.LEVEL) || state.getValue(LavaTankBlock.LEVEL) == 0) {
            SightGlass.show(this, LavaTankBlock.LEVEL, step);
            return;
        }
        SightGlass.show(this, LavaTankBlock.LEVEL, 1);
        this.darkAt = level.getGameTime() + LavaPipeBlockEntity.SHOW_FOR;
        if (!level.getBlockTicks().hasScheduledTick(this.worldPosition, state.getBlock())) {
            level.scheduleTick(this.worldPosition, state.getBlock(), LavaPipeBlockEntity.SHOW_FOR);
        }
    }

    /** The look taken a while after it was emptied (LavaTankBlock#tick): dark now, or later if lava came by again since. */
    void darken(ServerLevel level) {
        if (this.amount() > 0) {
            return; // it holds lava again, and shows it
        }
        long wait = this.darkAt - level.getGameTime();
        if (wait > 0) {
            level.scheduleTick(this.worldPosition, this.getBlockState().getBlock(), (int) wait);
        } else {
            SightGlass.show(this, LavaTankBlock.LEVEL, 0);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel server) {
            BlockPos pos = this.worldPosition;
            server.getServer().execute(() -> {
                SightGlass.show(this, LavaTankBlock.LEVEL, steps(this.amount()));
                LavaTankColumn.neighboursAskAgain(server, pos);
            });
        }
    }

    /** 0 to 15 for a comparator: the column's, as one tank. */
    public int comparatorSignal() {
        LavaTankColumn column = LavaTankColumn.following(this);
        int amount = column.amount();
        return amount <= 0 ? 0 : 1 + (int) ((long) amount * 14 / column.capacity());
    }

    /** Jade's line: the column's whole ("3 tanks stacked: 12,000 / 48,000 mB"). */
    @Override
    public void readout(Consumer<Component> lines) {
        LavaTankColumn column = LavaTankColumn.following(this);
        int tanks = column.tanks().size();
        int amount = column.amount();
        String key = tanks > 1 ? "gui.nooktech.lava_tank.column" : "gui.nooktech.lava_tank";
        lines.accept((amount <= 0 ? Component.translatable(key + ".empty", tanks, TecText.number(column.capacity()))
                : Component.translatable(key, tanks, TecText.number(amount), TecText.number(column.capacity()))).withColor(TecText.QUIET));
    }

    /** Jade shows the liquid itself in its bar: here only the line, which says the column. */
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
        if (!held.isEmpty() && held.getFluid() == Fluids.LAVA) {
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
