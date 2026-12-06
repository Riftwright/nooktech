package dev.nooktech.shaft;

import dev.nooktech.NookTech;
import dev.nookworks.feature.Permission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * A block set down beside a Bevel Gearbox or a Hobson's Joint - a Shaft, a Motor, a machine, by a player or anything that
 * sets blocks as one does - turns a face of the gearbox not joined to anything to it, where it meets that face
 * ({@link BevelGearboxBlock#placedBeside}; the user, 2026-11-03). Only a block set down: a machine beside it that only
 * changes (its lamp, its work) leaves the gearbox as the player left it.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class GearboxPlacing {
    private GearboxPlacing() {}

    /**
     * A block set down by a player, or by anything that places as one does and says so. Not Nookworks' asking whether a
     * block may go there (Permission#asking: the block stands there only while the claims are asked, then is taken away
     * again) - the Block Placer asks so before it places, and its block may not come after all; it tells of what it did
     * set down itself ({@link #placed}), as its placing posts no event.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST) // last: a placement another mod cancels never comes here
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide() || Permission.asking()) {
            return;
        }
        placed(level, event.getPos());
    }

    /** A block set down at {@code pos}: a gearbox beside it turns a free face to it where it meets that face. */
    public static void placed(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos box = pos.relative(side);
            if (level.isLoaded(box) && level.getBlockState(box).getBlock() instanceof BevelGearboxBlock) {
                BevelGearboxBlock.placedBeside(level, box, side.getOpposite());
            }
        }
    }
}
