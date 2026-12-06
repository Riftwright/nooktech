package dev.nooktech.conveyor;

import java.util.UUID;

import dev.nooktech.NookTech;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.feature.Permission;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Who set a Conveyor Belt, Sorting Tunnel or Loading Arm down: whoever places it owns it, as Nookworks says of its own blocks
 * (DrawRights#ownerOf: a player, or a known player's machine placing as them) - a belt laid by a click on the one before
 * it, and a tunnel swapped in for a belt, alike, as both are placing events. Kept for the claims a belt asks before it
 * hands into a block (ConveyorBeltBlockEntity#mayHandInto). Not Nookworks' asking whether a block may go there
 * (Permission#asking), whose block is taken away again.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class BeltOwners {
    private BeltOwners() {}

    @SubscribeEvent(priority = EventPriority.LOWEST) // last: a placement another mod cancels never comes here
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (Permission.asking() || !(event.getLevel() instanceof Level level) || level.isClientSide()) {
            return;
        }
        UUID owner = DrawRights.ownerOf(event.getEntity());
        if (owner != null && level.getBlockEntity(event.getPos()) instanceof ConveyorBeltBlockEntity belt && belt.owner() == null) {
            belt.setOwner(owner);
        }
        // an arm's: what it feeds its machine is counted to them (TecStats#ARM_FED)
        if (owner != null && level.getBlockEntity(event.getPos()) instanceof LoadingArmBlockEntity arm && arm.owner() == null) {
            arm.setOwner(owner);
        }
    }
}
