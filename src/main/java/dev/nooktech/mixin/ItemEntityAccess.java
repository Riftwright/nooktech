package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.item.ItemEntity;

/**
 * A dropped item's age, set: what a Splitter Tunnel lets go has a dropped item's five minutes from there
 * (conveyor.SplitterTunnelBlockEntity#letGo; the user, 2026-12-22). The game's own way back from "never despawns",
 * ItemEntity#setExtendedLifetime, sets the age a whole lifetime before nought, which made ten minutes of the five.
 */
@Mixin(ItemEntity.class)
public interface ItemEntityAccess {
    @Accessor("age")
    void nooktech$setAge(int age);
}
