package dev.nooktech.compat.recipes;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecItems;
import dev.nooktech.storage.StorageTerminalBlockEntity;
import dev.nookworks.feature.Features;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * The information pages a recipe viewer (JEI, REI) shows on the add-on's things, and on the Nookworks things it changes (the gears, the machines
 * and generators that take them, the Motor, the Electrolytic Cell, the Copper Tank). Kept apart from the plugins, which
 * need their viewer, so a test can read them and see every page is written in every language. Pages on a switched-off part's
 * things are left out, and on a Nookworks thing Nookworks has switched off (a viewer does not list it).
 */
public final class TecInfoPages {
    /** Every page: the item it is shown on and the key of its text ({@code jei.nooktech.info.<key>}). */
    public static void each(BiConsumer<Item, String> page) {
        // the one item's pages: the line, then its intake and its outlet, each made of it by the Wrench
        on(page, "long_hopper", TecItems.LONG_HOPPER);
        on(page, "long_hopper_intake", TecItems.LONG_HOPPER);
        on(page, "long_hopper_outlet", TecItems.LONG_HOPPER);
        on(page, "short_range_magnet_chest", TecItems.SHORT_RANGE_MAGNET_CHEST);
        on(page, "electric_sifter", TecItems.ELECTRIC_SIFTER);
        on(page, "fishing_machine", TecItems.FISHING_MACHINE);
        on(page, "auto_brewer", TecItems.AUTO_BREWER);
        on(page, "enchanter", TecItems.ENCHANTER);
        on(page, "enchantment_extractor", TecItems.ENCHANTMENT_EXTRACTOR);
        on(page, "feeder", TecItems.FEEDER);
        on(page, "wire_drawer", TecItems.WIRE_DRAWER, TecItems.COPPER_WIRE, TecItems.IRON_WIRE);
        on(page, "pumpkin_carver", TecItems.PUMPKIN_CARVER);
        on(page, "woodcutter", TecItems.WOODCUTTER);
        on(page, "powered_smithing_table", TecItems.POWERED_SMITHING_TABLE);
        on(page, "powered_loom", TecItems.POWERED_LOOM);
        on(page, "tape_deck", TecItems.TAPE_DECK);
        on(page, "centrifuge", TecItems.CENTRIFUGE, TecItems.VELARIUM_DUST);
        on(page, "auto_crafter", TecItems.AUTO_CRAFTER);
        on(page, "mob_data_bank", TecItems.MOB_DATA_BANK);
        on(page, "chunk_loader", TecItems.CHUNK_LOADER);
        on(page, "quarry", TecItems.QUARRY, TecItems.CUTTING_UNIT, TecItems.ORE_DRESSING_UNIT);
        on(page, "large_quarry", TecItems.LARGE_QUARRY);
        on(page, "block_breaker", TecItems.BLOCK_BREAKER);
        on(page, "block_placer", TecItems.BLOCK_PLACER);
        on(page, "coordinate_transporter", TecItems.COORDINATE_TRANSPORTER);
        on(page, "bulkhead_node", TecItems.BULKHEAD_NODE);
        on(page, "power_meter", TecItems.POWER_METER);
        on(page, "conveyor_belt", TecItems.CONVEYOR_BELT);
        on(page, "conveyor_belt_sorting", TecItems.CONVEYOR_BELT);
        on(page, "conveyor_belt_slopes", TecItems.CONVEYOR_BELT);
        on(page, "loading_arm", TecItems.LOADING_ARM);
        on(page, "sorting_tunnel", TecItems.SORTING_TUNNEL, TecItems.PRECISION_SORTING_TUNNEL);
        on(page, "splitter_tunnel", TecItems.SPLITTER_TUNNEL, TecItems.PRECISION_SPLITTER_TUNNEL);
        on(page, "conveyor_trestle", TecItems.CONVEYOR_TRESTLE);
        on(page, "heavy_hammer", TecItems.HEAVY_HAMMER);
        on(page, "shaft", TecItems.SHAFT, TecItems.BEVEL_GEARBOX, TecItems.CLUTCH, TecItems.REVERSING_GEAR, TecItems.HOBSON_JOINT);
        on(page, "reversing_gear", TecItems.REVERSING_GEAR);
        on(page, "hobson_joint", TecItems.HOBSON_JOINT);
        nookworks(page, "motor", dev.nookworks.registry.ModOil.MOTOR_ITEM);
        if (TecParts.enabled(TecItems.VELARIUM_DUST.get())) {
            nookworks(page, "velarium_nugget", ModItems.VELARIUM_NUGGET);
        }
        if (TecStartupConfig.machineUpgrades()) {
            nookworks(page, "motor_gear", dev.nookworks.registry.ModOil.MOTOR_ITEM);
        }
        on(page, "utility_pole", TecItems.UTILITY_POLE, TecItems.WIRE_COIL);
        on(page, "zipline_handle", TecItems.ZIPLINE_ANCHOR, TecItems.ZIPLINE_CABLE, TecItems.ZIPLINE_HANDLE);
        on(page, "ropeway", TecItems.ROPEWAY_STATION, TecItems.ROPEWAY_PIER, TecItems.ROPEWAY_TOWER, TecItems.ZIPLINE_CABLE,
                TecItems.GONDOLA);
        on(page, "ropeway_sending", TecItems.ROPEWAY_STATION, TecItems.GONDOLA);
        on(page, "hand_truck", TecItems.HAND_TRUCK);
        on(page, "packing_wrap", TecItems.PACKING_WRAP, TecItems.PACKED_STORAGE_BARREL);
        on(page, "bale", TecItems.BALE);
        if (TecParts.enabled(TecItems.BALE.get())) {
            on(page, "bale", TecItems.ROPEWAY_STATION);
            nookworks(page, "baler", dev.nookworks.registry.ModRecycling.BALER);
        }
        on(page, "solar_trough", TecItems.SOLAR_TROUGH);
        on(page, "battery", TecItems.BATTERY, TecItems.LARGE_BATTERY);
        // its tar burnt off (the coal tar part or the Tar Still off), a page that promises none (the self-check of 2026-11-28)
        on(page, dev.nooktech.steel.CokeOvenBlockEntity.keepsTar() ? "coke_oven" : "coke_oven_flared", TecItems.COKE_OVEN);
        on(page, "blast_furnace", TecItems.BLAST_FURNACE);
        on(page, "sinter_machine", TecItems.SINTER_MACHINE);
        on(page, "lime_kiln", TecItems.LIME_KILN);
        on(page, "quicklime", TecItems.QUICKLIME);
        on(page, "converter", TecItems.CONVERTER);
        on(page, "arc_furnace", TecItems.ARC_FURNACE);
        on(page, "desulfurizer", TecItems.DESULFURIZER);
        on(page, "tar_still", TecItems.TAR_STILL);
        on(page, "dye_works", TecItems.DYE_WORKS);
        on(page, "red_hot_steel_ingot", TecItems.RED_HOT_STEEL_INGOT);
        on(page, "hardened_steel", TecItems.HARDENED_STEEL);
        on(page, "slag_powder", TecItems.SLAG_POWDER);
        on(page, "precision_parts", TecItems.STEEL_WIRE, TecItems.STEEL_BALLS, TecItems.BEARING_RACES, TecItems.PRECISION_BEARING,
                TecItems.FORGED_ROTOR, TecItems.ARMATURE, TecItems.MAGNETIC_TAPE);
        on(page, "large_experience_tank", TecItems.LARGE_EXPERIENCE_TANK);
        on(page, "lava_pipe", TecItems.LAVA_PIPE);
        on(page, "lava_tank", TecItems.LAVA_TANK);
        on(page, "h_beam", TecItems.H_BEAM, TecItems.PRIMED_H_BEAM);
        on(page, "steel_brace", TecItems.STEEL_BRACE);
        on(page, "catwalk", TecItems.CATWALK);
        on(page, "catwalk_wrench", TecItems.CATWALK);
        on(page, "steel_stairs", TecItems.STEEL_STAIRS);
        on(page, "steel_ladder", TecItems.STEEL_LADDER);
        on(page, "reinforced_machine_chassis", TecItems.REINFORCED_MACHINE_CHASSIS);
        on(page, "monitor", TecItems.MONITOR_CONTROLLER, TecItems.MONITOR_SCREEN);
        on(page, "audio_cable", TecItems.AUDIO_CABLE);
        on(page, "graphite", TecItems.GRAPHITE);
        on(page, "electrode", TecItems.IRON_ELECTRODE, TecItems.GRAPHITE_ELECTRODE, TecItems.DIAMOND_ELECTRODE, TecItems.VELARIUM_ELECTRODE);
        if (dev.nooktech.machine.SoulStirring.offered()) {
            // the Stirring Tank's two tanks of ours and what it stirs with them; what sifting soul soil finds
            nookworks(page, "stirring_soul", ModItems.STIRRING_TANK);
        }
        if (dev.nooktech.machine.GeneratorLava.offered() && TecParts.enabled(TecItems.LAVA_PIPE.get())) {
            // the Generator's lava tank of ours, while there is a pipe to fill it by
            nookworks(page, "generator_lava", ModItems.GENERATOR);
        }
        // what sifting soul soil finds is the sifters' to tell: soul soil is in every Nether, the stirring or not (r2, I-08)
        if (Features.enabled(ModItems.SIFTER.get().asItem()) || TecParts.enabled(TecItems.ELECTRIC_SIFTER.get())) {
            page.accept(net.minecraft.world.item.Items.SOUL_SOIL, "soul_soil_finds");
        }
        if (TecStartupConfig.machineUpgrades()) {
            nookworks(page, "speed_gear", ModItems.GOLD_SORTER_GEAR, ModItems.DIAMOND_SORTER_GEAR, ModItems.NETHERITE_SORTER_GEAR,
                    ModItems.VELARIUM_SORTER_GEAR);
            nookworks(page, "gear_machine", ModItems.CRUSHER, ModRecycling.COMPRESSOR_ITEM, ModRecycling.RECYCLER_ITEM,
                    ModItems.STIRRING_TANK, ModItems.STONE_MAKER, ModItems.PRINTING_PRESS, ModItems.PLANTER);
            nookworks(page, "gear_generator", ModItems.GENERATOR, ModItems.DIESEL_GENERATOR);
            // the Water Pump's screen is the add-on's, its gear's fitting in it (pump.WaterPumpMenu)
            nookworks(page, "water_pump", ModItems.WATER_PUMP);
            nookworks(page, "planter_till", ModItems.PLANTER);
            nookworks(page, "power_setting", ModItems.ELECTRIC_FURNACE, ModItems.RETORT, ModItems.DISTILLER);
            nookworks(page, "electrolytic_cell", ModItems.ELECTROLYTIC_CELL);
        }
    }

    /**
     * Every page key shown, in {@link #each}'s order, for the test that each is written in every language. Read from the
     * pages themselves: a list kept by hand beside them missed the four newest (r1 review, suggestion).
     */
    public static List<String> keys() {
        Set<String> keys = new LinkedHashSet<>();
        each((item, key) -> keys.add(key));
        return List.copyOf(keys);
    }

    public static Component text(String key) {
        return Component.translatable("jei.nooktech.info." + key);
    }

    /**
     * The pages on things that are not an item's plain entry: the Reinforced Mob Bottle's, on its own entry
     * (TecPages#extraEntries) - the plain bottle's page said "half health or less".
     */
    public static void extra(BiConsumer<ItemStack, Component> page) {
        if (TecParts.enabled(TecItems.FINE_GLASS.get())) {
            page.accept(dev.nooktech.glass.ReinforcedMobBottle.make(), Component.translatable("jei.nooktech.info.reinforced_mob_bottle"));
        }
    }

    /** The storage part's pages: the terminal's (saying what it draws), the cable's and the Stock Sensor's. */
    public static void storage(BiConsumer<ItemLike, Component> page) {
        if (!TecParts.enabled(TecParts.STORAGE)) {
            return;
        }
        page.accept(TecItems.STORAGE_TERMINAL.get(),
                Component.translatable("jei.nooktech.info.storage_terminal", TecText.number(StorageTerminalBlockEntity.cost())));
        page.accept(TecItems.STORAGE_CABLE.get(), Component.translatable("jei.nooktech.info.storage_cable"));
        page.accept(TecItems.STOCK_SENSOR.get(), Component.translatable("jei.nooktech.info.stock_sensor"));
    }

    @SafeVarargs
    private static void on(BiConsumer<Item, String> page, String key, Supplier<? extends ItemLike>... items) {
        for (Supplier<? extends ItemLike> item : items) {
            if (TecParts.enabled(item.get())) {
                page.accept(item.get().asItem(), key);
            }
        }
    }

    @SafeVarargs
    private static void nookworks(BiConsumer<Item, String> page, String key, Supplier<? extends ItemLike>... items) {
        for (Supplier<? extends ItemLike> item : items) {
            if (Features.enabled(item.get().asItem())) {
                page.accept(item.get().asItem(), key);
            }
        }
    }

    private TecInfoPages() {}
}
