package dev.nooktech.registry;

import java.util.List;

import com.mojang.serialization.MapCodec;

import dev.nooktech.NookTech;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What the add-on's items, and the things it gives a dispenser use, do from a dispenser, as Nookworks has its own (its
 * ModDispensing). Since 26.4 dispensing is data: a behaviour is a type registered here, and an item names a list of
 * behaviours ({@code data/nooktech/dispense_behavior/<name>.json}, tools/gen_data.py), tried in order until one acts -
 * ours first, then vanilla's for what the item did before.
 */
public final class TecDispensing {
    public static final DeferredRegister<MapCodec<? extends DispenseBehavior>> TYPES =
            DeferredRegister.create(Registries.DISPENSE_BEHAVIOR_TYPE, NookTech.MODID);

    static {
        TYPES.register("dip_in_brine", () -> dev.nooktech.quench.SteelQuenching.Dispense.MAP_CODEC);
        TYPES.register("salt_into_brine", () -> dev.nooktech.quench.BrineSalting.Dispense.MAP_CODEC);
        TYPES.register("fill_liquid_cauldron", () -> dev.nooktech.cauldron.LiquidCauldrons.Dispense.MAP_CODEC);
    }

    /** A Red-Hot Steel Ingot: dipped into a cauldron of brine in front, else thrown out. */
    public static final ResourceKey<List<DispenseBehavior>> RED_HOT_STEEL_INGOT = key("red_hot_steel_ingot");
    /** Nookworks' Salt: into a cauldron of water in front, else what vanilla does with any item. */
    public static final ResourceKey<List<DispenseBehavior>> SALT = key("salt");
    /**
     * Another mod's bucket that fills a Liquid Cauldron: an empty cauldron in front filled, else what the bucket did - the
     * list it had: vanilla's default, vanilla's filled bucket's, or Nookworks' liquid bucket's.
     */
    public static final ResourceKey<List<DispenseBehavior>> LIQUID_CAULDRON_BUCKET = key("liquid_cauldron_bucket");
    public static final ResourceKey<List<DispenseBehavior>> LIQUID_CAULDRON_FILLED_BUCKET = key("liquid_cauldron_filled_bucket");
    public static final ResourceKey<List<DispenseBehavior>> LIQUID_CAULDRON_LIQUID_BUCKET = key("liquid_cauldron_liquid_bucket");

    private static ResourceKey<List<DispenseBehavior>> key(String name) {
        return ResourceKey.create(Registries.DISPENSE_BEHAVIOR, NookTech.id(name));
    }

    private TecDispensing() {}
}
