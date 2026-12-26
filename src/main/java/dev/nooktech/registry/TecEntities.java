package dev.nooktech.registry;

import java.util.function.Supplier;

import dev.nooktech.NookTech;
import dev.nooktech.zipline.ZiplineTrolley;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TecEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, NookTech.MODID);

    // Each is built with setOnlyOpCanSetNbt: none of them is ever made from an item's data, and a spawn egg's data is
    // what a creative player who is no operator can make up. A Hand Truck took its load from it - any block with its
    // data, a command block and its command, set down as it was unloaded - and a Gondola its line of any length
    // (Nookworks' whole review of 2026-12-24, passed on). As the game keeps a falling block's data to operators.

    /**
     * A Zipline Handle on its cable, with its rider hanging under it (ZiplineTrolley). The server moves it, every tick,
     * and every client near enough is told every tick, so a ride is smooth seen from anywhere. It has to be saveable,
     * though it lives only for a ride: the server mounts nothing it could not save (Nookworks' seat says the same), and a
     * rider saved in the middle of a ride (a server stopped without warning) comes back on it.
     */
    public static final Supplier<EntityType<ZiplineTrolley>> ZIPLINE_TROLLEY = ENTITY_TYPES.register("zipline_trolley",
            () -> EntityType.Builder.<ZiplineTrolley>of(ZiplineTrolley::new, MobCategory.MISC)
                    .sized(0.375F, 0.375F)
                    .noSummon()
                    .noLootTable()
                    .fireImmune()
                    .setOnlyOpCanSetNbt(true)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, NookTech.id("zipline_trolley"))));
    /**
     * A Gondola on a ropeway (dev.nooktech.ropeway.Gondola): the server moves it every tick and tells every client near
     * enough every tick, so a run is smooth seen from anywhere; saved with its cargo where it hangs.
     */
    public static final Supplier<EntityType<dev.nooktech.ropeway.Gondola>> GONDOLA = ENTITY_TYPES.register("gondola",
            () -> EntityType.Builder.<dev.nooktech.ropeway.Gondola>of(dev.nooktech.ropeway.Gondola::new, MobCategory.MISC)
                    .sized(0.75F, 0.75F)
                    .noSummon()
                    .noLootTable()
                    .fireImmune()
                    .setOnlyOpCanSetNbt(true)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, NookTech.id("gondola"))));

    /**
     * A Hand Truck (dev.nooktech.cart.HandTruck): parked, or pushed ahead of a player, a block on its toe plate. Told to
     * clients every tick, so one pushed by another player rolls smoothly; its pusher's own client moves it itself.
     */
    public static final Supplier<EntityType<dev.nooktech.cart.HandTruck>> HAND_TRUCK = ENTITY_TYPES.register("hand_truck",
            () -> EntityType.Builder.<dev.nooktech.cart.HandTruck>of(dev.nooktech.cart.HandTruck::new, MobCategory.MISC)
                    .sized(dev.nooktech.cart.HandTruck.WIDTH, dev.nooktech.cart.HandTruck.HEIGHT)
                    .noLootTable()
                    .fireImmune()
                    .setOnlyOpCanSetNbt(true)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, NookTech.id("hand_truck"))));

    private TecEntities() {}
}
