package dev.nooktech.cauldron;

import java.util.Objects;

import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Which liquid a {@link LiquidCauldronBlock} holds - its level is the block's - saved as {@code fluid} (the source
 * fluid's id) and told to the client, which draws its surface. A liquid the game no longer knows (its mod taken out)
 * loads as none: the cauldron shows empty until a bucket is poured over it or it is broken.
 * <p>
 * To pipes, dispensers and other mods it is a cauldron of that liquid as NeoForge's cauldron of water is to them: a
 * bucket's worth, drawn out a whole bucket at a time ({@link #handler}). Nothing is poured in through it - a bucket goes
 * only into an empty cauldron, which is vanilla's block and NeoForge's to answer for.
 */
public class LiquidCauldronBlockEntity extends BlockEntity {
    /** A full cauldron's worth: a bucket. */
    public static final int BUCKET = 1_000;

    private Fluid fluid = Fluids.EMPTY;
    private final Contents contents = new Contents();

    public LiquidCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LIQUID_CAULDRON.get(), pos, state);
    }

    /** The liquid in it (a source fluid), or none. */
    public Fluid fluid() {
        return this.fluid;
    }

    /** Sets the liquid in it, told to the client. Server side, as the cauldron is filled. */
    public void setFluid(Fluid fluid) {
        this.fluid = LiquidCauldrons.source(fluid);
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Holding one of the add-on's own liquids - coal tar, creosote oil, benzene, which a Liquid Cauldron held before each
     * had a cauldron of its own (2026-11-10) - it becomes that liquid's cauldron at the same level, so nothing in it is
     * lost; returns whether it did. Asked as it loads (a tick later, {@link #onLoad}), as it is used, and as a pipe asks
     * after it. Server side.
     */
    public boolean becomeOwn() {
        Block own = TecCauldrons.cauldronOf(this.fluid);
        if (own == null || !(this.level instanceof ServerLevel) || this.isRemoved()) {
            return false;
        }
        BlockState state = this.getBlockState();
        int filled = state.hasProperty(LayeredCauldronBlock.LEVEL) ? state.getValue(LayeredCauldronBlock.LEVEL) : LayeredCauldronBlock.MAX_FILL_LEVEL;
        this.level.setBlockAndUpdate(this.worldPosition, TecCauldrons.at(own, filled));
        return true;
    }

    /** Loaded holding one of the add-on's own liquids: it becomes that liquid's cauldron on its next tick ({@link #becomeOwn}). */
    @Override
    public void onLoad() {
        super.onLoad();
        this.askToBecomeOwn();
    }

    private void askToBecomeOwn() {
        if (this.level instanceof ServerLevel server && !this.isRemoved() && TecCauldrons.cauldronOf(this.fluid) != null) {
            server.scheduleTick(this.worldPosition, this.getBlockState().getBlock(), 1);
        }
    }

    /** How much it holds, in mB: a third of a bucket a level, as NeoForge reckons a cauldron of water. */
    public int amount() {
        return this.fluid == Fluids.EMPTY ? 0 : BUCKET * this.getBlockState().getValue(LayeredCauldronBlock.LEVEL) / LayeredCauldronBlock.MAX_FILL_LEVEL;
    }

    /**
     * Its liquid to pipes, dispensers and other mods (registry.TecCapabilities). Holding one of the add-on's own liquids,
     * it asks to become that liquid's cauldron ({@link #becomeOwn}), which the pipe meets next.
     */
    public ResourceHandler<FluidResource> handler() {
        this.askToBecomeOwn();
        return this.contents;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.fluid != Fluids.EMPTY) {
            output.store("fluid", BuiltInRegistries.FLUID.byNameCodec(), this.fluid);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.fluid = input.read("fluid", BuiltInRegistries.FLUID.byNameCodec()).map(LiquidCauldrons::source).orElse(Fluids.EMPTY);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Whether this is the cauldron at its place still: a handler kept after the cauldron was emptied (into a plain one,
     * which has none of this) or broken is of none, and holds nothing (r1 T1-COD-001: kept by another mod past the draw,
     * it read the bucket's worth again, and gave it again).
     */
    private boolean standing() {
        return !this.isRemoved() && this.level != null && this.level.getBlockEntity(this.worldPosition) == this;
    }

    /**
     * One tank, the cauldron's: its liquid while full, drawn a whole bucket at a time - a full cauldron emptied into a
     * plain one when the draw is committed, as NeoForge's cauldron of water is. Read from the block each time, and of
     * nothing once the cauldron is no more ({@link #standing}).
     */
    private final class Contents extends SnapshotJournal<Boolean> implements ResourceHandler<FluidResource> {
        /** Drawn in the transaction open now: the cauldron is emptied once it is committed. */
        private boolean drawn;

        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            Objects.checkIndex(index, 1);
            return this.drawn || fluid == Fluids.EMPTY || !standing() ? FluidResource.EMPTY : FluidResource.of(fluid);
        }

        @Override
        public long getAmountAsLong(int index) {
            Objects.checkIndex(index, 1);
            return this.drawn || !standing() ? 0 : amount();
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            return BUCKET;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            return fluid != Fluids.EMPTY && resource.is(fluid) && resource.isComponentsPatchEmpty();
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            return 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (this.drawn || amount < BUCKET || !this.isValid(index, resource) || amount() < BUCKET || !standing()) {
                return 0;
            }
            this.updateSnapshots(transaction);
            this.drawn = true;
            return BUCKET;
        }

        @Override
        protected Boolean createSnapshot() {
            return this.drawn;
        }

        @Override
        protected void revertToSnapshot(Boolean snapshot) {
            this.drawn = snapshot;
        }

        @Override
        protected void onRootCommit(Boolean original) {
            if (this.drawn && !original && level != null && !isRemoved()) {
                this.drawn = false;
                fluid = Fluids.EMPTY; // drawn: what it held is gone with it
                level.setBlockAndUpdate(worldPosition, Blocks.CAULDRON.defaultBlockState());
            } else {
                this.drawn = false;
            }
        }
    }
}
