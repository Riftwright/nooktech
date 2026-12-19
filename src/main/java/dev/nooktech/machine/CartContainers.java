package dev.nooktech.machine;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import dev.nookworks.machine.MachineIO;
import dev.nookworks.rope.ChestVehicles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.item.VanillaInventoryCodeHooks;

/**
 * An entity holding items in a block's space - a chest or hopper minecart on a rail, a chest boat, another mod's that
 * gives NeoForge's automation handler - as something the add-on hands items into where no block there takes them, found
 * as vanilla's hopper and dropper find one (NeoForge's own lookup, as Nookworks' MachineIO.itemsAt from its next, 9b94a483;
 * kept here so the add-on needs no later Nookworks for it). From Nookworks' audit of vanilla's item blocks, 2026-11-24;
 * the user, 2026-11-25: 「全部おすすめで直していいです」.
 */
public final class CartContainers {
    private CartContainers() {}

    /**
     * Cells a GameTest counts as in a chunk whose entities are not in yet ({@link #entitiesIn}); empty in play. A test
     * cannot load a chunk's blocks without its entities, which is when a cart there goes unseen, so it marks the cell
     * instead (the r25 check of 2026-11-28).
     */
    private static final Set<BlockPos> ENTITIES_OUT_FOR_TEST = ConcurrentHashMap.newKeySet();

    /**
     * Whether the entities of the chunk holding {@code pos} are in (Nookworks' MachineIO#entitiesLoaded). A chunk's blocks
     * can load before its entities, and until they are a cart or chest boat there is not found and what lies there is not
     * counted: nothing is handed in, set down or dropped there meanwhile - what comes waits, as at a rail with no cart
     * (the r25 check of 2026-11-28; Nookworks' dropOut the same, its 337d9780).
     */
    public static boolean entitiesIn(Level level, BlockPos pos) {
        return MachineIO.entitiesLoaded(level, pos) && (ENTITIES_OUT_FOR_TEST.isEmpty() || !ENTITIES_OUT_FOR_TEST.contains(pos.immutable()));
    }

    /** For GameTests: counts the cell at {@code pos} as one whose chunk's entities are not in yet, or ({@code out} false) in again. */
    public static void entitiesOutForTest(BlockPos pos, boolean out) {
        if (out) {
            ENTITIES_OUT_FOR_TEST.add(pos.immutable());
        } else {
            ENTITIES_OUT_FOR_TEST.remove(pos.immutable());
        }
    }

    /**
     * The slots of an entity holding items in the space at {@code pos}, reached through its {@code side}; null with none
     * there - and while the entities there are not in ({@link #entitiesIn}), when one there would not be found: a caller
     * then waits rather than drop or set down instead. A chest tied up with Rope where it rides (Nookworks' ChestVehicles,
     * 1.15.0) takes nothing, as Nookworks' MachineIO#itemsAt has it: slots that take none, not null - with null a caller
     * would drop or set down beside it - so what would have gone in waits (the 1.21.1 port's review before 1.5.0).
     */
    public static @Nullable ResourceHandler<ItemResource> at(ServerLevel level, BlockPos pos, Direction side) {
        if (!level.isLoaded(pos) || !entitiesIn(level, pos)) {
            return null;
        }
        var found = VanillaInventoryCodeHooks.getEntityContainerOrHandler(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, side);
        if (found.container() instanceof Entity entity && ChestVehicles.isTied(entity)) {
            return EmptyResourceHandler.instance();
        }
        return found.container() != null ? VanillaContainerWrapper.of(found.container()) : found.itemHandler();
    }

    /**
     * The slots of a cart on the rail what is let go at {@code pos} would land on (Nookworks' MachineIO#railBelow: there,
     * or falling straight down through open cells, four at most); null with no rail there or no cart on it.
     */
    public static @Nullable ResourceHandler<ItemResource> onRailBelow(ServerLevel level, BlockPos pos) {
        BlockPos rail = MachineIO.railBelow(level, pos);
        return rail == null || !entitiesIn(level, rail) ? null : MachineIO.itemsAt(level, rail, Direction.UP);
    }

    /**
     * An entity holding items in the space at {@code pos} - the one a screen or Jade names as what is filled - or null
     * with none there. On either side: a client has the carts and boats it shows.
     */
    public static @Nullable Entity holderAt(Level level, BlockPos pos, @Nullable Direction side) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        List<Entity> found = level.getEntities((Entity) null, new AABB(pos),
                entity -> entity.isAlive() && (entity instanceof Container || entity.getCapability(Capabilities.Item.ENTITY_AUTOMATION, side) != null));
        return found.isEmpty() ? null : found.getFirst();
    }
}
