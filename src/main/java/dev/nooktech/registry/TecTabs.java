package dev.nooktech.registry;

import java.util.List;
import java.util.function.Supplier;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.feature.Features;
import dev.nookworks.registry.ModCreativeTabs;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The add-on's creative tab, after Nookworks' four (its Posters the last), so the two read as one series - without an
 * order of its own, NeoForge sorted it in among them, between Nookworks' Kitchen and Workshop. Its icon is the Long
 * Hopper, the add-on's first and most used thing.
 */
public final class TecTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NookTech.MODID);

    /**
     * The tab's things in groups as Nookworks' Workshop tab has them, each where a player looks for it: the machines, what
     * makes machines faster (Nookworks' Sorter Gears, the add-on's speed gears, and the electrodes), power - making it,
     * keeping it, carrying it - then what carries things and people, then materials. A new thing goes into its group, not
     * onto the end. Every one of TecItems is here (ProgressTests checks).
     */
    public static final List<Supplier<? extends ItemLike>> ORDER = List.of(
            // machines
            TecItems.ELECTRIC_SIFTER, TecItems.WIRE_DRAWER, TecItems.PUMPKIN_CARVER, TecItems.WOODCUTTER, TecItems.AUTO_CRAFTER, TecItems.POWERED_SMITHING_TABLE, TecItems.POWERED_LOOM, TecItems.TAPE_DECK, TecItems.AUTO_BREWER, TecItems.ENCHANTER, TecItems.ENCHANTMENT_EXTRACTOR,
            TecItems.FISHING_MACHINE, TecItems.FEEDER, TecItems.CENTRIFUGE, TecItems.MOB_DATA_BANK, TecItems.CHUNK_LOADER, TecItems.QUARRY, TecItems.LARGE_QUARRY, TecItems.BLOCK_BREAKER, TecItems.BLOCK_PLACER, TecItems.COORDINATE_TRANSPORTER, TecItems.BULKHEAD_NODE,
            // storage: the terminal, the cable joining containers to it, and the sensor reading a count off it; the display
            // showing a signal, a sensor's or a comparator's
            TecItems.STORAGE_TERMINAL, TecItems.STORAGE_CABLE, TecItems.STOCK_SENSOR, TecItems.SIGNAL_DISPLAY,
            // keeping liquid experience in bulk
            TecItems.LARGE_EXPERIENCE_TANK,
            // the steelworks, the still for its tar and the Dye Works for the still's benzene
            TecItems.COKE_OVEN, TecItems.COKE_PUSHER, TecItems.BLAST_FURNACE, TecItems.IRON_TAP, TecItems.SLAG_NOTCH, TecItems.SINTER_MACHINE, TecItems.LIME_KILN, TecItems.CONVERTER, TecItems.ARC_FURNACE, TecItems.LAVA_PIPE, TecItems.LAVA_TANK, TecItems.DESULFURIZER,
            TecItems.TAR_STILL, TecItems.DYE_WORKS,
            // what makes machines faster
            ModItems.GOLD_SORTER_GEAR, ModItems.DIAMOND_SORTER_GEAR, ModItems.NETHERITE_SORTER_GEAR, ModItems.VELARIUM_SORTER_GEAR,
            TecItems.IRON_ELECTRODE, TecItems.GRAPHITE_ELECTRODE, TecItems.DIAMOND_ELECTRODE, TecItems.VELARIUM_ELECTRODE,
            // power: batteries, poles and wire
            TecItems.SOLAR_TROUGH, TecItems.BATTERY, TecItems.LARGE_BATTERY, TecItems.POWER_METER, TecItems.UTILITY_POLE, TecItems.WIRE_COIL,
            // carrying things and people
            TecItems.LONG_HOPPER, TecItems.SHORT_RANGE_MAGNET_CHEST, TecItems.CONVEYOR_BELT, TecItems.LOADING_ARM, TecItems.CONVEYOR_TRESTLE, TecItems.SORTING_TUNNEL, TecItems.PRECISION_SORTING_TUNNEL,
            TecItems.SPLITTER_TUNNEL, TecItems.PRECISION_SPLITTER_TUNNEL, TecItems.SHAFT, TecItems.BEVEL_GEARBOX, TecItems.CLUTCH, TecItems.REVERSING_GEAR, TecItems.HOBSON_JOINT,
            TecItems.ZIPLINE_ANCHOR, TecItems.ZIPLINE_CABLE, TecItems.ZIPLINE_HANDLE,
            TecItems.ROPEWAY_STATION, TecItems.ROPEWAY_PIER, TecItems.ROPEWAY_TOWER, TecItems.GONDOLA, TecItems.HAND_TRUCK, TecItems.PACKING_WRAP, TecItems.PACKED_STORAGE_BARREL, TecItems.BALE,
            // building in steel
            TecItems.STEEL_BLOCK, TecItems.H_BEAM, TecItems.PRIMED_H_BEAM, TecItems.STEEL_BRACE, TecItems.CATWALK, TecItems.STEEL_STAIRS, TecItems.STEEL_LADDER,
            // showing things: the Monitor's panels and its controller
            TecItems.MONITOR_SCREEN, TecItems.MONITOR_CONTROLLER, TecItems.AUDIO_CABLE,
            // materials: the machines' frame, the steelworks' from coal to steel, the tar's, then the rest
            TecItems.REINFORCED_MACHINE_CHASSIS, TecItems.COKE, TecItems.PIG_IRON, TecItems.STEEL_INGOT, TecItems.STEEL_NUGGET, TecItems.SLAG,
            TecItems.IRON_DUST, TecItems.LIMESTONE_POWDER, TecItems.LIMESTONE_LUMP, TecItems.QUICKLIME, TecItems.SINTER,
            TecItems.IRON_PELLETS, TecItems.COKE_BREEZE, TecItems.COAL_DUST, TecItems.BRIQUETTE, TecItems.SLAG_POWDER,
            TecItems.RED_HOT_STEEL_INGOT, TecItems.HARDENED_STEEL,
            TecItems.STEEL_WIRE, TecItems.STEEL_BALLS, TecItems.BEARING_RACES, TecItems.PRECISION_BEARING, TecItems.FORGED_ROTOR,
            TecItems.ARMATURE, TecItems.MAGNETIC_TAPE, TecItems.VELARIUM_DUST,
            TecItems.UNPLATED_DIAMOND_WIRE, TecItems.DIAMOND_WIRE, TecItems.CUTTING_UNIT, TecItems.ORE_DRESSING_UNIT,
            // glass, and the heavy hammer and what it is made of
            TecItems.FINE_GLASS, TecItems.FINE_GLASS_PANE, TecItems.HEAVY_HAMMER, TecItems.WEIGHTED_CORE, TecItems.TEMPERED_VELARIUM_BLOCK,
            TecFluids.COAL_TAR_BUCKET, TecFluids.COAL_TAR_BOTTLE, TecFluids.CREOSOTE_OIL_BUCKET, TecFluids.CREOSOTE_OIL_BOTTLE,
            TecFluids.BENZENE_BUCKET, TecFluids.BENZENE_BOTTLE, TecItems.PITCH,
            TecItems.GRAPHITE, TecItems.COPPER_WIRE, TecItems.IRON_WIRE);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.nooktech"))
                    .withTabsBefore(ModCreativeTabs.POSTERS.key())
                    .icon(() -> TecItems.LONG_HOPPER.get().getDefaultInstance())
                    .displayItems(Features.shown((parameters, output) -> ORDER.forEach(item -> {
                        output.accept(item.get());
                        // the Reinforced Mob Bottle, Nookworks' bottle marked, after the Fine Glass it is cased in: no item of
                        // its own, it was in no tab, and found by name nowhere (r21 review, D14-1)
                        if (item.get().asItem() == TecItems.FINE_GLASS_PANE.get().asItem() && TecParts.enabled(TecItems.FINE_GLASS.get())) {
                            output.accept(dev.nooktech.glass.ReinforcedMobBottle.make());
                        }
                        // and a Bulkhead Node already full, after the empty one a recipe makes: for a creative world's builder
                        if (item.get().asItem() == TecItems.BULKHEAD_NODE.get() && TecParts.enabled(TecItems.BULKHEAD_NODE.get())) {
                            ItemStack full = new ItemStack(TecItems.BULKHEAD_NODE.get());
                            full.set(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get(), dev.nooktech.bulkhead.BulkheadNodeBlockEntity.CAPACITY);
                            output.accept(full);
                        }
                    }), TecTabs::shown))
                    .build());

    /**
     * Whether {@code stack} is in the tab: none of a part switched off, or needing a part of Nookworks left out (Nookworks'
     * Features, as its own tabs leave theirs out); the Sorter Gears while something of the add-on's takes one.
     */
    static boolean shown(ItemStack stack) {
        if (!Features.enabled(stack) || !TecParts.enabled(stack.getItem())) {
            return false;
        }
        return !isGear(stack) || Upgrades.machinesTakeGears() || TecParts.enabled(TecParts.LONG_HOPPER);
    }

    private static boolean isGear(ItemStack stack) {
        return stack.is(ModItems.GOLD_SORTER_GEAR.get()) || stack.is(ModItems.DIAMOND_SORTER_GEAR.get())
                || stack.is(ModItems.NETHERITE_SORTER_GEAR.get()) || stack.is(ModItems.VELARIUM_SORTER_GEAR.get());
    }

    private TecTabs() {}
}
