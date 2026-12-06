package dev.nooktech.conveyor;

import dev.nooktech.NookTech;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;

/**
 * What lies on a Conveyor Belt does not despawn. The belt carries plain dropped items, whose five minutes kept running:
 * a run backed up at a full chest, stopped by its Motor or held at a busy machine's arm lost all it carried after five
 * minutes (the 2026-10-29 review). An item on a belt is given another five minutes each time its time is up, for as long
 * as it lies there; taken off the belt, it despawns as any other.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class BeltLife {
    /** Five minutes more, as long as an item lives to begin with. */
    static final int EXTRA = 6000;

    private BeltLife() {
    }

    @SubscribeEvent
    static void onExpire(ItemExpireEvent event) {
        if (onBelt(event.getEntity())) {
            event.addExtraLife(EXTRA);
        }
    }

    /** Whether {@code item} lies on a belt: in a belt's block (a flat belt is low) or just above one. */
    public static boolean onBelt(ItemEntity item) {
        Level level = item.level();
        BlockPos at = item.blockPosition();
        return level.getBlockState(at).getBlock() instanceof ConveyorBeltBlock
                || level.getBlockState(at.below()).getBlock() instanceof ConveyorBeltBlock;
    }
}
