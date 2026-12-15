package dev.nooktech.machine;

import dev.nooktech.NookTech;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.feature.Permission;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * A block of the add-on's set down by a player in creative mode who is no operator is theirs, whoever its item says it
 * is. A creative player's game names the item it holds itself, block data and all, and the game loads that into the
 * block set down: a Quarry said to be a neighbour's dug in the neighbour's claim as them (the review of 2026-12-14). An
 * operator's Ctrl+pick copies a machine whole, its owner too, as it copies a command block; nobody else has such an item.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class ForgedOwners {
    private ForgedOwners() {}

    @SubscribeEvent(priority = EventPriority.LOWEST) // last: a placement another mod cancels never comes here
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!Permission.asking() && !event.getLevel().isClientSide() && event.getEntity() instanceof Player player
                && player.getAbilities().instabuild && !player.canUseGameMasterBlocks()
                && event.getLevel().getBlockEntity(event.getPos()) instanceof DrawRights.Owned owned
                && owned.owner() != null && !owned.owner().equals(player.getUUID())
                && NookTech.MODID.equals(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).getNamespace())) {
            owned.setOwner(player.getUUID());
        }
    }
}
