package dev.nooktech.steel;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * A brick furnace's controller ({@link BrickStructure}): it works only while its brickwork stands whole round it, looked
 * at again every second, and shows that on its block
 * ({@link BrickFurnaceBlock#FORMED}). Its results wait in its result slots, drawn out at any brick by a hopper or at its
 * own face, or go into a container set under its door; it burns no power, its fire its own (the coke oven its gas, the
 * blast furnace its coke). Built whole it says so - a heavy thud, smoke off its roof's edge and a puff at its door - and
 * falling short of whole, a thud of its own; not built, its door used shows that player where it falls short
 * ({@link FurnaceGuide}).
 */
public abstract class BrickFurnaceBlockEntity extends TecMachineBlockEntity implements dev.nookworks.carry.CarryAware {
    /** How often it looks its brickwork over, in ticks. */
    public static final int CHECK_EVERY = 20;
    private boolean formed;
    private long checkAt;
    protected final OutputBuffer output;
    /** The game times it was last heard built and heard falling short, or -1 for none since it was loaded. Not saved. */
    private long formedAt = -1;
    private long unformedAt = -1;
    /**
     * The front its brickwork was last found whole on, or null for none since it was loaded (then its front now). A
     * Wrench turns its door without taking it away, and what it set and told about by the old front - its works, its
     * bricks' pipes and hoppers - is let go of by that front, not the new one: left, the works stood unbreakable and a
     * pipe went on drawing from the tank of the furnace since broken, its item keeping the tar too (U6-2). Not saved.
     */
    private @Nullable Direction builtFront;

    protected BrickFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int firstResult, int results) {
        super(type, pos, state, slots, 0, 0, 0);
        this.output = new OutputBuffer(this.items, firstResult, results).heldWhile(this::holdsOutput);
    }

    public abstract BrickStructure structure();

    public boolean formed() {
        return this.formed;
    }

    /** Has it look its brickwork over at its next tick. */
    public void checkSoon() {
        this.checkAt = 0;
    }

    /** Turned (a Wrench on its door): it looks its brickwork over at its next tick, by its new front and its old. */
    @Override
    public void setBlockState(BlockState state) {
        boolean turned = TecMachineBlock.front(state) != TecMachineBlock.front(this.getBlockState());
        super.setBlockState(state);
        if (turned) {
            this.checkSoon();
        }
    }

    /** Whether the work's status may go on: its brickwork whole, and its results handed on where there is a container under its door. */
    protected boolean ready(ServerLevel level, BlockPos pos) {
        if (level.getGameTime() >= this.checkAt) {
            this.checkAt = level.getGameTime() + CHECK_EVERY;
            Direction front = TecMachineBlock.front(this.getBlockState());
            if (this.builtFront != null && this.builtFront != front) {
                // turned since: what the old front stood and told goes by it
                FurnaceWorks.clear(level, pos, this.structure(), this.builtFront);
                this.bricksChanged(level, pos, this.builtFront);
                this.builtFront = null;
            }
            boolean now = this.structure().wrong(level, pos, front) == null;
            // its works stand while it does: set where there is air for them, gone when it is not whole
            if (now) {
                this.builtFront = front;
                FurnaceWorks.stand(level, this, front);
            } else {
                FurnaceWorks.clear(level, pos, this.structure(), front);
            }
            if (now != this.formed) {
                // only a change seen while it stands loaded: what it was is saved, so a world opened says nothing
                this.formed = now;
                this.bricksChanged(level, pos, front);
                this.show(level, pos, BrickFurnaceBlock.FORMED, now);
                this.setChanged();
                if (now) {
                    TecTriggers.built(level, pos, this.structure().name().toLowerCase(java.util.Locale.ROOT));
                    this.toldBuilt(level, pos, front);
                } else {
                    this.unformedAt = level.getGameTime();
                    level.playSound(null, pos, TecSounds.BRICK_FURNACE_UNFORMED.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                }
            }
        }
        if (!this.formed) {
            this.setStatus(TecStatus.NOT_FORMED);
            return false;
        }
        // into a container under its door, or a chest minecart or boat there (looked for on a hopper's beat), as every
        // machine of the add-on fills one (Nookworks' r23 self-review, D5); never dropped out
        if (level.getCapability(Capabilities.Item.BLOCK, pos.below(), Direction.UP) != null
                || level.getGameTime() % dev.nooktech.machine.OutputBuffer.BEAT == 0 && dev.nooktech.machine.CartContainers.at(level, pos.below(), Direction.UP) != null) {
            this.output.flush(level, pos);
        } else {
            this.output.settle();
        }
        return true;
    }

    /**
     * Whether what is under its door would take some of {@code stack} now - a container there, or a chest minecart or
     * boat - which it fills first, before any port at its side gives out (DECISIONS, "The brick furnaces give out at a
     * side": what is under the controller still fills first; r24 review, GM-03: a side port ran first). True too with no
     * block there while the entities there are not in, a cart there unseen: the ports wait for them rather than run first
     * (the r25 check of 2026-11-28).
     */
    protected static boolean belowTakes(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        BlockPos below = pos.below();
        var handler = level.getCapability(Capabilities.Item.BLOCK, below, Direction.UP);
        if (handler == null) {
            if (!dev.nooktech.machine.CartContainers.entitiesIn(level, below)) {
                return true;
            }
            handler = dev.nooktech.machine.CartContainers.at(level, below, Direction.UP);
        }
        return handler != null && net.neoforged.neoforge.transfer.item.ItemUtil.insertItemReturnRemaining(handler, stack.copy(), true, null).getCount() < stack.getCount();
    }

    /** Built whole: a heavy thud at its door, smoke rolling off its roof's edge all round and a puff out of its door. */
    private void toldBuilt(ServerLevel level, BlockPos pos, Direction front) {
        this.formedAt = level.getGameTime();
        level.playSound(null, pos, TecSounds.BRICK_FURNACE_FORMED.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        double roof = this.structure().height * 16 + 1;
        for (int i = 0; i < 12; i++) {
            // twelve points round the roof's rim, two pixels in from its edge: three to a side, from each corner on
            int edge = i / 3;
            double along = 2 + (i % 3) * 44 / 3.0;
            double x = edge == 0 ? along : edge == 1 ? 46 : edge == 2 ? 48 - along : 2;
            double z = edge == 0 ? 2 : edge == 1 ? along : edge == 2 ? 46 : 48 - along;
            Vec3 at = BrickStructure.point(pos, front, x, roof, z);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.02);
        }
        Vec3 door = BrickFurnaceBlock.inBlock(pos, front, 8, 8, 17);
        level.sendParticles(ParticleTypes.CLOUD, door.x, door.y, door.z, 6, 0.2, 0.25, 0.2, 0.01);
    }

    /** The game time it was last heard built, or -1 for none since it was loaded (for tests). */
    public long formedAt() {
        return this.formedAt;
    }

    /** The game time it was last heard falling short of built, or -1 for none since it was loaded (for tests). */
    public long unformedAt() {
        return this.unformedAt;
    }

    /**
     * Its bricks' hoppers and pipes are told to ask again: a brick is the furnace to them only while it stands built, and a
     * pipe that kept hold of the tank of a furnace since broken would go on drawing from the tar its item keeps. Where
     * their furnace was found is forgotten first (BrickStructure#furnaceAt), so they are answered afresh.
     */
    private void bricksChanged(Level level, BlockPos pos, Direction front) {
        java.util.List<BlockPos> bricks = this.structure().bricks(pos, front);
        BrickStructure.forget(level, bricks);
        for (BlockPos brick : bricks) {
            level.invalidateCapabilities(brick);
        }
        // and its works, the throat among them, which answers for it as a brick does (the review of 2026-12-14)
        for (BlockPos cell : FurnaceWorks.cells(this.structure(), BlockPos.ZERO, front).keySet()) {
            level.invalidateCapabilities(pos.offset(cell));
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null && !this.level.isClientSide() && this.formed) {
            Direction front = TecMachineBlock.front(this.getBlockState());
            this.bricksChanged(this.level, this.worldPosition, this.builtFront != null ? this.builtFront : front);
        }
    }

    /** Whether {@code results} all have room in its result slots together. */
    protected boolean fit(java.util.List<ItemStack> results) {
        return this.output.fits(results);
    }

    /** Whether {@code stack} has room in its result slots. */
    protected boolean fits(ItemStack stack) {
        return this.output.fits(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return this.output.isResult(slot);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
            this.clearWorks(this.level, pos, state);
        }
    }

    /**
     * Carried off (Nookworks' carried blocks): only while its furnace is not built (dev.nooktech.carry.TecCarry refuses a
     * built one: the furnace is the brickwork round it), so there are no works to take away - taken all the same, as when
     * it is broken, should any be left standing. What it holds goes with it.
     */
    @Override
    public void beforeCarried(ServerLevel level) {
        this.clearWorks(level, this.worldPosition, this.getBlockState());
    }

    private void clearWorks(net.minecraft.world.level.Level level, BlockPos pos, BlockState state) {
        FurnaceWorks.clear(level, pos, this.structure(), TecMachineBlock.front(state));
        if (this.builtFront != null && this.builtFront != TecMachineBlock.front(state)) {
            FurnaceWorks.clear(level, pos, this.structure(), this.builtFront);
        }
    }

    @Override
    protected boolean lampOn() {
        return this.formed && this.tecStatus == TecStatus.RUNNING;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("formed", this.formed);
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.formed = input.getBooleanOr("formed", false);
        this.output.load(input);
    }
}
