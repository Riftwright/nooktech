package dev.nooktech.transport;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * A Coordinate Transporter's exit's block entity: which transporter it is the exit of, and whose - so what it hands out
 * is asked about as that owner's, as a machine's is (Nookworks' DrawRights). It grows open and shrinks shut a step every
 * {@link #STEP} ticks, and closes itself once its transporter is gone or no longer lists it (taken away by a command, or a
 * save from before).
 */
public class TransporterExitBlockEntity extends BlockEntity implements DrawRights.Owned {
    /** Ticks between the steps of its opening and closing. */
    public static final int STEP = 2;
    /** Ticks between its looks at its transporter. */
    public static final int CHECK = 20;

    private @Nullable BlockPos transporter;
    private @Nullable UUID owner;
    private final DrawRights rights = new DrawRights();

    public TransporterExitBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.TRANSPORTER_EXIT.get(), pos, state);
    }

    /** The transporter it is an exit of, or null. */
    public @Nullable BlockPos transporter() {
        return this.transporter;
    }

    void bind(BlockPos transporter, @Nullable UUID owner) {
        this.transporter = transporter.immutable();
        this.owner = owner;
        this.setChanged();
    }

    /**
     * What it gives a pipe that pulls, looked up afresh at every call: its transporter's tank, drained only, while it stands
     * open in liquid mode and its transporter is loaded and lists it; else nothing. A pipe keeps the handler it was given (a
     * capability cache), and nothing tells it when the transporter's chunk unloads and loads again as a new block entity:
     * handed the transporter's own view, it drained the unloaded one's tank, saved full, and the liquid came back with it
     * (the 1.3.0 review).
     */
    public ResourceHandler<FluidResource> exitTank() {
        if (this.level == null || !this.level.isLoaded(this.worldPosition)) {
            return EmptyResourceHandler.instance();
        }
        BlockState now = this.level.getBlockState(this.worldPosition);
        CoordinateTransporterBlockEntity source = now.getBlock() instanceof TransporterExitBlock
                && now.getValue(TransporterExitBlock.MODE) == TransporterMode.LIQUID && !now.getValue(TransporterExitBlock.CLOSING)
                ? this.source() : null;
        return source == null ? EmptyResourceHandler.instance() : source.exitTank();
    }

    /** Its transporter's block entity, when it is loaded and still lists this exit; else null. */
    public @Nullable CoordinateTransporterBlockEntity source() {
        if (this.level == null || this.transporter == null || !this.level.isLoaded(this.transporter)) {
            return null;
        }
        return this.level.getBlockEntity(this.transporter) instanceof CoordinateTransporterBlockEntity t && t.lists(this.worldPosition) ? t : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TransporterExitBlockEntity exit) {
        int stage = state.getValue(TransporterExitBlock.STAGE);
        boolean closing = state.getValue(TransporterExitBlock.CLOSING);
        if (closing) {
            if (level.getGameTime() % STEP == 0) {
                if (stage > 0) {
                    level.setBlock(pos, state.setValue(TransporterExitBlock.STAGE, stage - 1), Block.UPDATE_CLIENTS);
                } else {
                    level.invalidateCapabilities(pos);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            return;
        }
        if (stage < TransporterExitBlock.OPEN && level.getGameTime() % STEP == 0) {
            level.setBlock(pos, state.setValue(TransporterExitBlock.STAGE, stage + 1), Block.UPDATE_CLIENTS);
        }
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), CHECK) == 0 && exit.orphaned(level)) {
            close(level, pos);
        }
    }

    /** Whether its transporter is gone, or no longer lists it: a transporter far off and not loaded is left be. */
    private boolean orphaned(Level level) {
        if (this.transporter == null) {
            return true;
        }
        if (!level.isLoaded(this.transporter)) {
            return false;
        }
        return !(level.getBlockEntity(this.transporter) instanceof CoordinateTransporterBlockEntity t) || !t.lists(this.worldPosition);
    }

    /** Starts the exit at {@code pos} closing, if one stands there open: it shrinks away and is gone. */
    public static void close(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TransporterExitBlock && !state.getValue(TransporterExitBlock.CLOSING)) {
            level.invalidateCapabilities(pos);
            if (!level.shouldTickBlocksAt(pos)) {
                // its chunk loaded but not worked: it would never shrink there (its ticker does not run), so it is gone at once
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                return;
            }
            level.setBlock(pos, state.setValue(TransporterExitBlock.CLOSING, true), Block.UPDATE_ALL);
        }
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
        return this.rights;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.transporter != null) {
            output.store("transporter", BlockPos.CODEC, this.transporter);
        }
        if (this.owner != null) {
            output.store("owner", UUIDUtil.CODEC, this.owner);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.transporter = input.read("transporter", BlockPos.CODEC).orElse(null);
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }
}
