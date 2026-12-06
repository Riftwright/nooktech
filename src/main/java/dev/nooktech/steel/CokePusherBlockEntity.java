package dev.nooktech.steel;

import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Coke Pusher's ram, as a client sees it: when its oven pushes ({@link #PUSH_EVENT}, CokeOvenBlockEntity#push) it
 * keeps the game time, and client.CokePusherRenderer runs the ram in and back from it. Nothing saved.
 */
public class CokePusherBlockEntity extends BlockEntity {
    /** The block event that runs its ram in. */
    public static final int PUSH_EVENT = 1;
    private long pushedAt = Long.MIN_VALUE / 2;

    public CokePusherBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.COKE_PUSHER.get(), pos, state);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == PUSH_EVENT) {
            if (this.level != null) {
                this.pushedAt = this.level.getGameTime();
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** The game time its ram last went in, on this side's clock. */
    public long pushedAt() {
        return this.pushedAt;
    }
}
