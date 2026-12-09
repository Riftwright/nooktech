package dev.nooktech.zipline;

import java.util.ArrayList;
import java.util.List;

import java.util.function.Consumer;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The foot of a Zipline Anchor: the cables tied to it, each to another anchor up to {@link #REACH} blocks off, up
 * to {@link #MOST_CABLES}. A cable is steel pulled taut: it sags a little at its middle, less than a rope does.
 */
public class ZiplineAnchorBlockEntity extends BlockEntity implements Readout {
    public static final int REACH = 64;
    public static final int MOST_CABLES = 4;
    /** Where a cable is tied, above the anchor's foot: the eye on top of its top block. */
    public static final double TIE_Y = ZiplineAnchorBlock.HEIGHT - 1 + 15.0 / 16;
    /**
     * How far a cable sags at its middle, for each block of its length: steel pulled taut, 0.38 at the most (64 blocks),
     * so a rider hanging {@link ZiplineTrolley#HANG} under a level cable between anchors on flat ground keeps their feet
     * off it all the way across.
     */
    public static final double SAG = 0.006;
    /** How often an anchor looks along its cables for a far end gone without a word (a command, a world editor). */
    private static final int LOOK_EVERY = 100;

    private final List<BlockPos> cables = new ArrayList<>();

    public ZiplineAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ZIPLINE_ANCHOR.get(), pos, state);
    }

    public List<BlockPos> cables() {
        return this.cables;
    }

    /** What Jade shows of it (Nookworks' plugin reads it): its cables. */
    @Override
    public void readout(Consumer<Component> lines) {
        lines.accept(Component.translatable("gui.nooktech.zipline_anchor.cables", this.cables.size(), MOST_CABLES).withColor(TecText.QUIET));
    }

    public static Vec3 tie(BlockPos anchor) {
        return new Vec3(anchor.getX() + 0.5, anchor.getY() + TIE_Y, anchor.getZ() + 0.5);
    }

    /** The point {@code t} of the way along a cable from {@code a} to {@code b}: straight, sagging as a parabola. */
    public static Vec3 at(Vec3 a, Vec3 b, double t) {
        return a.lerp(b, t).subtract(0, 4 * sag(a, b) * t * (1 - t), 0);
    }

    /** How far the cable from {@code a} to {@code b} hangs below the straight line at its middle. */
    public static double sag(Vec3 a, Vec3 b) {
        return SAG * a.distanceTo(b);
    }

    /**
     * How steeply the cable from {@code a} to {@code b} falls at {@code t}, going towards {@code b}: the drop for each
     * block along it (the sine of its slope), less than nothing where it rises.
     */
    public static double slopeAt(Vec3 a, Vec3 b, double t) {
        double rise = b.y - a.y - 4 * SAG * a.distanceTo(b) * (1 - 2 * t);
        double along = Math.hypot(Math.hypot(b.x - a.x, b.z - a.z), rise);
        return along < 1.0E-9 ? 0 : -rise / along;
    }

    /** Why a cable was not tied. */
    public enum Tie {
        TIED, ALREADY, FULL_HERE, FULL_THERE, TOO_FAR
    }

    /** Whether a cable could be tied between this anchor and {@code other}: {@link Tie#TIED} if so, or why not. */
    public Tie canConnect(ZiplineAnchorBlockEntity other) {
        if (this.cables.contains(other.worldPosition) || other.cables.contains(this.worldPosition)) {
            return Tie.ALREADY;
        }
        if (this.cables.size() >= MOST_CABLES) {
            return Tie.FULL_HERE;
        }
        if (other.cables.size() >= MOST_CABLES) {
            return Tie.FULL_THERE;
        }
        if (other == this || !this.worldPosition.closerThan(other.worldPosition, REACH + 0.5)) {
            return Tie.TOO_FAR;
        }
        return Tie.TIED;
    }

    /** Ties a cable between this anchor and {@code other}, if one may be (see {@link #canConnect}). */
    public Tie connect(ZiplineAnchorBlockEntity other) {
        Tie tie = this.canConnect(other);
        if (tie == Tie.TIED) {
            this.cables.add(other.worldPosition.immutable());
            other.cables.add(this.worldPosition.immutable());
            this.changed();
            other.changed();
        }
        return tie;
    }

    /**
     * Cuts the cable to {@code far}, at both its ends at once, and says whether it is a Wire Rope to give back: only
     * while the far anchor lists this one too. A player's own act, now and then (breaking an anchor, shears), so the far
     * anchor is read even out of the loaded world, its chunk loaded for it as reading any block there would load it: a
     * cable cut with its far end unloaded was given back here and left listed there, to be given back again when that end
     * was broken or cut in its turn. A half left dangling (its far end gone, or no longer listing this one: a command, a
     * world editor) gives nothing. False, and nothing done, when no cable to {@code far} is tied here.
     */
    public boolean cut(ServerLevel level, BlockPos far) {
        if (!this.cables.remove(far)) {
            return false;
        }
        this.changed();
        if (!far.closerThan(this.worldPosition, REACH + 0.5)) {
            return false; // no cable reaches so far (canConnect, loadAdditional): nothing there to load for it
        }
        level.getChunk(SectionPos.blockToSectionCoord(far.getX()), SectionPos.blockToSectionCoord(far.getZ()));
        if (level.getBlockEntity(far) instanceof ZiplineAnchorBlockEntity anchor && anchor.cables.remove(this.worldPosition)) {
            anchor.changed();
            return true;
        }
        return false;
    }

    /** Cuts every cable ({@link #cut}); how many Wire Ropes they were, each given back once, whichever end comes down. */
    public int disconnectAll(ServerLevel level) {
        int count = 0;
        for (BlockPos far : List.copyOf(this.cables)) {
            if (this.cut(level, far)) {
                count++;
            }
        }
        return count;
    }

    private void changed() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Now and then, an anchor with cables looks along them for an end gone without a word ({@link #untieDangling}). */
    public static void serverTick(Level level, BlockPos pos, BlockState state, ZiplineAnchorBlockEntity anchor) {
        if (!anchor.cables.isEmpty() && Math.floorMod(level.getGameTime() + pos.hashCode(), LOOK_EVERY) == 0) {
            anchor.untieDangling((ServerLevel) level);
        }
    }

    /**
     * Unties a cable whose far end, loaded, is no anchor that lists this one back: an anchor taken away by a command or a
     * world editor, which does not let its cables go as breaking does, or one copied by a structure block, whose cables
     * still name where the first stood - a line drawn across the sky to nothing, a slot taken, a cable to ride into
     * nowhere. Nothing is given back for it (only those tools leave one so). Never loading the far end to ask.
     */
    void untieDangling(ServerLevel level) {
        boolean untied = false;
        for (BlockPos far : List.copyOf(this.cables)) {
            LevelChunk chunk = MachineIO.loadedChunk(level, far);
            if (chunk != null && !(chunk.getBlockEntity(far) instanceof ZiplineAnchorBlockEntity anchor && anchor.cables.contains(this.worldPosition))) {
                this.cables.remove(far);
                untied = true;
            }
        }
        if (untied) {
            this.changed();
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            ZiplineAnchorBlock.dropCables(server, pos, this);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("cables", BlockPos.CODEC.listOf(), List.copyOf(this.cables));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.cables.clear();
        // a cable longer than a cable reaches was not tied here (an anchor copied elsewhere by a structure block): let go
        input.read("cables", BlockPos.CODEC.listOf()).ifPresent(list -> list.stream()
                .filter(far -> far.closerThan(this.worldPosition, REACH + 0.5) && !far.equals(this.worldPosition)).distinct()
                .limit(MOST_CABLES).forEach(this.cables::add));
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
