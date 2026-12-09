package dev.nooktech.ropeway;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A Ropeway Tower section; its top keeps the tower's cables, two at the most (the one coming in, the one going on), each
 * to a station or another tower up to {@link RopewayLine#REACH} blocks off. A section under the top keeps none.
 */
public class RopewayTowerBlockEntity extends BlockEntity implements RopewayNode, Readout {
    public static final int MOST_CABLES = 2;
    private final List<BlockPos> links = new ArrayList<>();

    public RopewayTowerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ROPEWAY_TOWER.get(), pos, state);
    }

    @Override
    public List<BlockPos> links() {
        return this.links;
    }

    @Override
    public int maxLinks() {
        return MOST_CABLES;
    }

    @Override
    public boolean station() {
        return false;
    }

    @Override
    public BlockPos nodePos() {
        return this.worldPosition;
    }

    @Override
    public void addLink(BlockPos far) {
        if (!this.links.contains(far) && this.links.size() < MOST_CABLES) {
            this.links.add(far);
            this.changed();
        }
    }

    @Override
    public boolean removeLink(BlockPos far) {
        boolean had = this.links.remove(far);
        if (had) {
            this.changed();
        }
        return had;
    }

    /** What Jade shows of its top: its cables. */
    @Override
    public void readout(Consumer<Component> lines) {
        if (this.getBlockState().getValue(RopewayTowerBlock.TOP)) {
            lines.accept(Component.translatable("gui.nooktech.ropeway_tower.cables", this.links.size(), MOST_CABLES).withColor(TecText.QUIET));
        }
    }

    private void changed() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            RopewayLinks.dropCables(server, pos, this);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        RopewayLinks.save(output, this.links);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        RopewayLinks.load(input, this.links, this.worldPosition, MOST_CABLES);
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
