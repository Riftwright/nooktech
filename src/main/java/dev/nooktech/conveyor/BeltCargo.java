package dev.nooktech.conveyor;

import dev.nooktech.NookTech;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * What rides a running belt is the belt's (DECISIONS, the Short-Range Magnet Chest): marked so for other mods' magnets
 * too, by the tag the mods' magnets honour - {@code PreventRemoteMovement}, which Nookworks' Magnet Chest and hand Magnets
 * leave alone. They emptied running belts, a hand Magnet pulling a whole factory's cargo off as its player walked by
 * (r21 review, D03-1). Set while an item rides a running belt and taken off the tick it no longer does - off the belt,
 * handed in, or its run stood still - so no item keeps it; a tag another mod set is never touched.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class BeltCargo {
    /** The mods' tag that keeps magnets off a thing. */
    public static final String PREVENT = "PreventRemoteMovement";
    /** Ours beside it: the tag was set by a belt, so a belt may take it off. */
    private static final String OURS = "nooktech_belt_cargo";

    private BeltCargo() {}

    @SubscribeEvent
    static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity item) || item.level().isClientSide() || !item.isAlive()) {
            return;
        }
        boolean rides = ConveyorBeltBlockEntity.riding(item);
        CompoundTag data = item.getPersistentData();
        boolean ours = data.getBooleanOr(OURS, false);
        if (rides && !ours && !data.getBooleanOr(PREVENT, false)) {
            data.putBoolean(PREVENT, true);
            data.putBoolean(OURS, true);
        } else if (!rides && ours) {
            data.remove(PREVENT);
            data.remove(OURS);
        }
    }
}
