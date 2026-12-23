package dev.nooktech.steel;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecParts;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The Coke Oven (コークス炉): coal baked sealed from the air in a chamber of firebrick ({@link BrickStructure#COKE_OVEN}),
 * heated by the gas it gives off, as a real oven is - so it burns nothing besides. A coal is baked in
 * {@link #TICKS} ticks into a Coke, its volatiles driven off as {@link #TAR_PER_COAL} mB of coal tar (its tank, drawn by a
 * pipe set to pull at any brick or its door) and the gas's hydrogen sulfide, scrubbed out of the gas as a Sulfur Dust every
 * {@link #COAL_PER_SULFUR} coal. Only coal: charcoal is coked already, and has next to no sulfur. A block of coal bakes as
 * the nine coal it is, in one go - nine coals' time, tar and sulfur, nine Coke out (the user, 2026-10-31: a coal block
 * should go in; nine coke or a coke block left to me: nine coke, no new block).
 */
public class CokeOvenBlockEntity extends BrickFurnaceBlockEntity {
    public static final int INPUT = 0;
    public static final int COKE = 1;
    public static final int SULFUR = 2;
    public static final int TICKS = 200;
    public static final int TAR_CAPACITY = 8_000;
    public static final int TAR_PER_COAL = 100;
    public static final int COAL_PER_SULFUR = 8;
    private static final int[] FACES = {INPUT, COKE, SULFUR};

    private final FluidStacksResourceHandler tar = Tanks.tank(TAR_CAPACITY, fluid -> fluid == TecFluids.COAL_TAR.get(), false, true, this::setChanged);
    private int progress;
    /** Coal baked since the last sulfur dust. Saved. */
    private int baked;

    public CokeOvenBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.COKE_OVEN.get(), pos, state, 3, COKE, 2);
    }

    @Override
    public BrickStructure structure() {
        return BrickStructure.COKE_OVEN;
    }

    @Override
    public TecLayout layout() {
        return TecLayout.COKE_OVEN;
    }

    /** Sets how far through its job it is. Public for tests: a block of coal bakes for nine coals' time. */
    public void primeProgress(int progress) {
        this.progress = progress;
    }

    /** Sets how many coal it has baked since its last sulfur dust. Public for tests. */
    public void primeBaked(int baked) {
        this.baked = baked;
    }

    public ResourceHandler<FluidResource> fluids() {
        return this.tar;
    }

    public int tarStored() {
        return this.tar.getAmountAsInt(0);
    }

    public static int job() {
        return Math.max(1, MachineTuning.time(TICKS));
    }

    /**
     * Whether it keeps the coal tar it drives off, in its tank for a still: with the coal tar part on and a Tar Still to be
     * had (Nookworks' distiller part on, U1-1) - otherwise its gas is flared, tar and all (kept, it stopped the oven every
     * 80 coal). The one rule for what it does, its flare's flame (BrickFurnaceBlock#animateTick), its tar gauge
     * (TecLayout#shownTanks) and its JEI page (ProcessCategory#cokeOven): the flame went by the part alone, and the gauge
     * and page promised tar where it was flared (the self-check of 2026-11-28).
     */
    public static boolean keepsTar() {
        return keepsTar(dev.nookworks.feature.Features::enabled, dev.nookworks.feature.Features::available);
    }

    /** {@link #keepsTar()}, given which of Nookworks' parts are on and which of its things can be had (TecParts#enabled). Public for tests. */
    public static boolean keepsTar(java.util.function.Predicate<String> nookworksOn, java.util.function.Predicate<String> nookworksHad) {
        return TecParts.enabled(TecParts.COAL_TAR) && TecParts.enabled(TecItems.TAR_STILL.get(), nookworksOn, nookworksHad);
    }

    /** How many coal {@code stack} is: a coal one, a block of coal nine; anything else none. */
    public static int coalIn(ItemStack stack) {
        return stack.is(Items.COAL) ? 1 : stack.is(Items.COAL_BLOCK) ? 9 : 0;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CokeOvenBlockEntity oven) {
        ServerLevel server = (ServerLevel) level;
        if (oven.ready(server, pos)) {
            // pushed out what it made before this tick, after the container under its door was given it: what is made now
            // goes there first (r24 review, GM-03)
            oven.push(server, pos);
            oven.work();
        }
        oven.showLamp(level, pos);
    }

    /** The block event that opens its doors and runs its pusher's ram in: its param the pusher's side plus one (0 or 2). */
    public static final int PUSH_EVENT = 1;
    /** A push's ticks: its doors opened, the ram in and out, the doors shut (client.CokePusherRenderer, BrickFurnaceRenderer). */
    public static final int PUSH_TICKS = 60;
    /** How far into a push the coke falls out of the far door: the ram at the end of its stroke. */
    public static final int PUSH_DROPS = 24;
    /** How far out from the door's face what it pushes out is let fall. */
    private static final double DROP_OUT = 0.3;
    /** The game time its last push began, and its pusher's side then, or none ({@link #pushSide} 0). Not saved. */
    private long pushedAt = Long.MIN_VALUE / 2;
    private int pushSide;
    /** On a client: the game time its doors last opened, and on which side the pusher stood (+1 or -1). */
    private long doorsAt = Long.MIN_VALUE / 2;
    private int doorsSide;

    /**
     * With a Coke Pusher set against one side and what it has baked waiting in it, the ram goes in and pushes it out
     * through the door opposite (FurnacePorts): begun only when there is somewhere for the coke to go - a container or a
     * cart out from that door, or the open air to drop it into - and while redstone does not hold the oven; the coke and its
     * sulfur drop out {@link #PUSH_DROPS} ticks in, the ram at the end of its stroke. Looked for on a hopper's beat.
     */
    private void push(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        Direction front = dev.nooktech.machine.TecMachineBlock.front(this.getBlockState());
        if (this.pushSide != 0 && now - this.pushedAt >= PUSH_DROPS) {
            int side = this.pushSide;
            this.pushSide = 0;
            if (this.holdsOutput() || FurnacePorts.pusherSide(level, pos, front) != side) {
                return; // stopped by redstone, or its pusher taken away, while the ram went in: nothing pushed out (GM-03)
            }
            BlockPos out = FurnacePorts.doorOut(pos, front, side);
            Direction way = FurnacePorts.out(front, -side);
            net.minecraft.world.phys.Vec3 at = net.minecraft.world.phys.Vec3.atCenterOf(out)
                    .add(-way.getStepX() * (0.5 - DROP_OUT), -0.2, -way.getStepZ() * (0.5 - DROP_OUT));
            boolean gave = false;
            for (int slot : new int[] {COKE, SULFUR}) {
                ItemStack held = this.items.get(slot);
                if (!held.isEmpty()) {
                    ItemStack left = FurnacePorts.give(level, out, way, held, at, pos);
                    gave |= left.getCount() < held.getCount();
                    this.items.set(slot, left);
                }
            }
            if (gave) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, at.x, at.y + 0.2, at.z, 6, 0.15, 0.2, 0.15, 0.02);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.35, at.z, 6, 0.15, 0.15, 0.15, 0.03);
                level.playSound(null, out, net.minecraft.sounds.SoundEvents.FIRECHARGE_USE, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 0.7F);
                this.setChanged();
            }
            return;
        }
        if (this.pushSide != 0 || now - this.pushedAt < PUSH_TICKS || now % dev.nooktech.machine.OutputBuffer.BEAT != 0 || this.holdsOutput()) {
            return;
        }
        ItemStack coke = this.items.get(COKE);
        ItemStack sulfur = this.items.get(SULFUR);
        if (coke.isEmpty() && sulfur.isEmpty()) {
            return;
        }
        if (belowTakes(level, pos, coke) || belowTakes(level, pos, sulfur)) {
            return; // the container under its door fills first
        }
        int side = FurnacePorts.pusherSide(level, pos, front);
        if (side == 0) {
            return;
        }
        BlockPos door = FurnacePorts.doorOut(pos, front, side);
        Direction way = FurnacePorts.out(front, -side);
        // either is reason enough to push: sulfur where only the coke is refused (GM-03: it waited behind the coke for good).
        // What another mod's pipe on the oven draws is not pushed out into the open: it waits for that (FurnacePorts#canGive)
        if (!(!coke.isEmpty() && FurnacePorts.canGive(level, door, way, coke, pos))
                && !(!sulfur.isEmpty() && FurnacePorts.canGive(level, door, way, sulfur, pos))) {
            return;
        }
        this.pushedAt = now;
        this.pushSide = side;
        BlockPos pusher = FurnacePorts.pusherAt(pos, front, side);
        level.blockEvent(pos, this.getBlockState().getBlock(), PUSH_EVENT, side + 1);
        level.blockEvent(pusher, level.getBlockState(pusher).getBlock(), CokePusherBlockEntity.PUSH_EVENT, 0);
        level.playSound(null, pusher, net.minecraft.sounds.SoundEvents.PISTON_EXTEND, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.55F);
    }

    /** Its doors opened for a push, on a client: kept for BrickFurnaceRenderer. */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == PUSH_EVENT) {
            if (this.level != null) {
                this.doorsAt = this.level.getGameTime();
                this.doorsSide = param - 1;
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** The game time its doors last opened for a push (on a client; on the server, when its last push began). */
    public long doorsAt() {
        return this.level != null && this.level.isClientSide() ? this.doorsAt : this.pushedAt;
    }

    /** The side its pusher stood on at its last push (+1 or -1), on a client. */
    public int doorsSide() {
        return this.doorsSide;
    }

    private void work() {
        ItemStack coal = this.items.get(INPUT);
        int count = coalIn(coal);
        if (count == 0) {
            this.progress = 0;
            this.setStatus(this.tecIdleOrHeld(this.output));
            return;
        }
        int sulfur = (this.baked + count) / COAL_PER_SULFUR;
        List<ItemStack> made = sulfur > 0 ? List.of(new ItemStack(TecItems.COKE.get(), count), new ItemStack(ModItems.SULFUR_DUST.get(), sulfur))
                : List.of(new ItemStack(TecItems.COKE.get(), count));
        if (!this.fit(made)) {
            this.setStatus(this.tecOutputWaits());
            return;
        }
        // no still to take it, and the gas is flared, tar and all (keepsTar)
        boolean tar = keepsTar();
        if (tar && TAR_CAPACITY - this.tarStored() < TAR_PER_COAL * count) {
            this.setStatus(TecStatus.TANK_FULL);
            return;
        }
        if (!this.redstoneAllows()) {
            this.setStatus(TecStatus.REDSTONE);
            return;
        }
        this.setStatus(TecStatus.RUNNING);
        // a coal swapped for a block part-way bakes for the block's time from where it stood, and the other way round at once
        if (++this.progress >= job() * count) {
            this.progress = 0;
            coal.shrink(1);
            this.output.store(new ItemStack(TecItems.COKE.get(), count));
            if (tar) {
                Tanks.set(this.tar, TecFluids.COAL_TAR.get(), this.tarStored() + TAR_PER_COAL * count);
            }
            this.baked = (this.baked + count) % COAL_PER_SULFUR;
            if (sulfur > 0) {
                this.output.store(new ItemStack(ModItems.SULFUR_DUST.get(), sulfur));
            }
        }
        this.setChanged();
    }

    @Override
    public int guiProgress() {
        return this.progress;
    }

    @Override
    public int guiProgressMax() {
        return job() * Math.max(1, coalIn(this.items.get(INPUT)));
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.COAL_TAR, this.tarStored(), TAR_CAPACITY));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.tar : null;
    }

    /** What slot {@code slot} takes (SlotRules): coal, or a block of it. */
    public static boolean takes(int slot, ItemStack stack) {
        return slot == INPUT && coalIn(stack) > 0;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return FACES;
    }

    @Override
    protected void heldFluids(java.util.function.Consumer<net.neoforged.neoforge.fluids.FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.tar));
    }

    @Override
    protected void restoreFluid(net.neoforged.neoforge.fluids.FluidStack fluid) {
        if (!Tanks.restore(this.tar, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tar.serialize(output.child("tar"));
        output.putInt("progress", this.progress);
        output.putInt("baked", this.baked);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("tar").ifPresent(this.tar::deserialize);
        this.progress = input.getIntOr("progress", 0);
        this.baked = input.getIntOr("baked", 0);
    }
}
