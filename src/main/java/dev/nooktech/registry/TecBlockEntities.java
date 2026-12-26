package dev.nooktech.registry;

import java.util.function.Supplier;

import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.carving.PumpkinCarverBlockEntity;
import dev.nooktech.magnet.ShortRangeMagnetChestBlockEntity;
import dev.nooktech.chunk.ChunkLoaderBlockEntity;
import dev.nooktech.automation.BlockBreakerBlockEntity;
import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.conveyor.LoadingArmBlockEntity;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.fishing.FishingMachineBlockEntity;
import dev.nooktech.NookTech;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.ConverterBlockEntity;
import dev.nooktech.steel.DesulfurizerBlockEntity;
import dev.nooktech.steel.SinterMachineBlockEntity;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nooktech.shaft.ShaftBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TecBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NookTech.MODID);

    public static final Supplier<BlockEntityType<LongHopperIntakeBlockEntity>> LONG_HOPPER_INTAKE = BLOCK_ENTITY_TYPES.register(
            "long_hopper_intake", () -> new BlockEntityType<>(LongHopperIntakeBlockEntity::new, TecBlocks.LONG_HOPPER_INTAKE.get()));
    public static final Supplier<BlockEntityType<LongHopperOutletBlockEntity>> LONG_HOPPER_OUTLET = BLOCK_ENTITY_TYPES.register(
            "long_hopper_outlet", () -> new BlockEntityType<>(LongHopperOutletBlockEntity::new, TecBlocks.LONG_HOPPER_OUTLET.get()));
    public static final Supplier<BlockEntityType<ElectricSifterBlockEntity>> ELECTRIC_SIFTER = BLOCK_ENTITY_TYPES.register(
            "electric_sifter", () -> new BlockEntityType<>(ElectricSifterBlockEntity::new, TecBlocks.ELECTRIC_SIFTER.get()));
    public static final Supplier<BlockEntityType<FishingMachineBlockEntity>> FISHING_MACHINE = BLOCK_ENTITY_TYPES.register(
            "fishing_machine", () -> new BlockEntityType<>(FishingMachineBlockEntity::new, TecBlocks.FISHING_MACHINE.get()));
    public static final Supplier<BlockEntityType<AutoBrewerBlockEntity>> AUTO_BREWER = BLOCK_ENTITY_TYPES.register("auto_brewer",
            () -> new BlockEntityType<>(AutoBrewerBlockEntity::new, TecBlocks.AUTO_BREWER.get()));
    public static final Supplier<BlockEntityType<EnchanterBlockEntity>> ENCHANTER = BLOCK_ENTITY_TYPES.register("enchanter",
            () -> new BlockEntityType<>(EnchanterBlockEntity::new, TecBlocks.ENCHANTER.get()));
    public static final Supplier<BlockEntityType<EnchantmentExtractorBlockEntity>> ENCHANTMENT_EXTRACTOR = BLOCK_ENTITY_TYPES.register(
            "enchantment_extractor", () -> new BlockEntityType<>(EnchantmentExtractorBlockEntity::new, TecBlocks.ENCHANTMENT_EXTRACTOR.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.packing.PackedBarrelBlockEntity>> PACKED_STORAGE_BARREL = BLOCK_ENTITY_TYPES.register(
            "packed_storage_barrel", () -> new BlockEntityType<>(dev.nooktech.packing.PackedBarrelBlockEntity::new, TecBlocks.PACKED_STORAGE_BARREL.get()));
    public static final Supplier<BlockEntityType<FeederBlockEntity>> FEEDER = BLOCK_ENTITY_TYPES.register("feeder",
            () -> new BlockEntityType<>(FeederBlockEntity::new, TecBlocks.FEEDER.get()));
    public static final Supplier<BlockEntityType<WireDrawerBlockEntity>> WIRE_DRAWER = BLOCK_ENTITY_TYPES.register("wire_drawer",
            () -> new BlockEntityType<>(WireDrawerBlockEntity::new, TecBlocks.WIRE_DRAWER.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.centrifuge.CentrifugeBlockEntity>> CENTRIFUGE = BLOCK_ENTITY_TYPES.register(
            "centrifuge", () -> new BlockEntityType<>(dev.nooktech.centrifuge.CentrifugeBlockEntity::new, TecBlocks.CENTRIFUGE.get()));
    public static final Supplier<BlockEntityType<PumpkinCarverBlockEntity>> PUMPKIN_CARVER = BLOCK_ENTITY_TYPES.register("pumpkin_carver",
            () -> new BlockEntityType<>(PumpkinCarverBlockEntity::new, TecBlocks.PUMPKIN_CARVER.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.smithing.PoweredSmithingTableBlockEntity>> POWERED_SMITHING_TABLE =
            BLOCK_ENTITY_TYPES.register("powered_smithing_table",
                    () -> new BlockEntityType<>(dev.nooktech.smithing.PoweredSmithingTableBlockEntity::new, TecBlocks.POWERED_SMITHING_TABLE.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.loom.PoweredLoomBlockEntity>> POWERED_LOOM = BLOCK_ENTITY_TYPES.register(
            "powered_loom", () -> new BlockEntityType<>(dev.nooktech.loom.PoweredLoomBlockEntity::new, TecBlocks.POWERED_LOOM.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.deck.TapeDeckBlockEntity>> TAPE_DECK = BLOCK_ENTITY_TYPES.register(
            "tape_deck", () -> new BlockEntityType<>(dev.nooktech.deck.TapeDeckBlockEntity::new, TecBlocks.TAPE_DECK.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.woodcutting.WoodcutterBlockEntity>> WOODCUTTER = BLOCK_ENTITY_TYPES.register(
            "woodcutter", () -> new BlockEntityType<>(dev.nooktech.woodcutting.WoodcutterBlockEntity::new, TecBlocks.WOODCUTTER.get()));
    public static final Supplier<BlockEntityType<ShortRangeMagnetChestBlockEntity>> SHORT_RANGE_MAGNET_CHEST = BLOCK_ENTITY_TYPES.register(
            "short_range_magnet_chest", () -> new BlockEntityType<>(ShortRangeMagnetChestBlockEntity::new, TecBlocks.SHORT_RANGE_MAGNET_CHEST.get()));
    public static final Supplier<BlockEntityType<AutoCrafterBlockEntity>> AUTO_CRAFTER = BLOCK_ENTITY_TYPES.register("auto_crafter",
            () -> new BlockEntityType<>(AutoCrafterBlockEntity::new, TecBlocks.AUTO_CRAFTER.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.databank.MobDataBankBlockEntity>> MOB_DATA_BANK = BLOCK_ENTITY_TYPES.register(
            "mob_data_bank", () -> new BlockEntityType<>(dev.nooktech.databank.MobDataBankBlockEntity::new, TecBlocks.MOB_DATA_BANK.get()));
    public static final Supplier<BlockEntityType<ChunkLoaderBlockEntity>> CHUNK_LOADER = BLOCK_ENTITY_TYPES.register("chunk_loader",
            () -> new BlockEntityType<>(ChunkLoaderBlockEntity::new, TecBlocks.CHUNK_LOADER.get()));
    public static final Supplier<BlockEntityType<QuarryBlockEntity>> QUARRY = BLOCK_ENTITY_TYPES.register("quarry",
            () -> new BlockEntityType<>(QuarryBlockEntity::new, TecBlocks.QUARRY.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.quarry.LargeQuarryBlockEntity>> LARGE_QUARRY = BLOCK_ENTITY_TYPES.register("large_quarry",
            () -> new BlockEntityType<>(dev.nooktech.quarry.LargeQuarryBlockEntity::new, TecBlocks.LARGE_QUARRY.get()));
    public static final Supplier<BlockEntityType<BlockBreakerBlockEntity>> BLOCK_BREAKER = BLOCK_ENTITY_TYPES.register("block_breaker",
            () -> new BlockEntityType<>(BlockBreakerBlockEntity::new, TecBlocks.BLOCK_BREAKER.get()));
    public static final Supplier<BlockEntityType<BlockPlacerBlockEntity>> BLOCK_PLACER = BLOCK_ENTITY_TYPES.register("block_placer",
            () -> new BlockEntityType<>(BlockPlacerBlockEntity::new, TecBlocks.BLOCK_PLACER.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.transport.CoordinateTransporterBlockEntity>> COORDINATE_TRANSPORTER =
            BLOCK_ENTITY_TYPES.register("coordinate_transporter", () -> new BlockEntityType<>(dev.nooktech.transport.CoordinateTransporterBlockEntity::new,
                    TecBlocks.COORDINATE_TRANSPORTER.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.transport.TransporterExitBlockEntity>> TRANSPORTER_EXIT =
            BLOCK_ENTITY_TYPES.register("transporter_exit", () -> new BlockEntityType<>(dev.nooktech.transport.TransporterExitBlockEntity::new,
                    TecBlocks.TRANSPORTER_EXIT.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.bulkhead.BulkheadNodeBlockEntity>> BULKHEAD_NODE = BLOCK_ENTITY_TYPES.register(
            // its saved data set from an item by operators alone: the faces it raised are read from it
            "bulkhead_node", () -> new BlockEntityType<>(dev.nooktech.bulkhead.BulkheadNodeBlockEntity::new, true, TecBlocks.BULKHEAD_NODE.get()));
    public static final Supplier<BlockEntityType<PowerMeterBlockEntity>> POWER_METER = BLOCK_ENTITY_TYPES.register("power_meter",
            () -> new BlockEntityType<>(PowerMeterBlockEntity::new, TecBlocks.POWER_METER.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.monitor.MonitorControllerBlockEntity>> MONITOR_CONTROLLER = BLOCK_ENTITY_TYPES.register(
            "monitor_controller", () -> new BlockEntityType<>(dev.nooktech.monitor.MonitorControllerBlockEntity::new, TecBlocks.MONITOR_CONTROLLER.get()));
    public static final Supplier<BlockEntityType<ConveyorBeltBlockEntity>> CONVEYOR_BELT = BLOCK_ENTITY_TYPES.register("conveyor_belt",
            () -> new BlockEntityType<>(ConveyorBeltBlockEntity::new, TecBlocks.CONVEYOR_BELT.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.conveyor.SortingTunnelBlockEntity>> SORTING_TUNNEL = BLOCK_ENTITY_TYPES.register(
            "sorting_tunnel", () -> new BlockEntityType<>(dev.nooktech.conveyor.SortingTunnelBlockEntity::new, TecBlocks.SORTING_TUNNEL.get(),
                    TecBlocks.PRECISION_SORTING_TUNNEL.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.conveyor.SplitterTunnelBlockEntity>> SPLITTER_TUNNEL = BLOCK_ENTITY_TYPES.register(
            "splitter_tunnel", () -> new BlockEntityType<>(dev.nooktech.conveyor.SplitterTunnelBlockEntity::new, TecBlocks.SPLITTER_TUNNEL.get(),
                    TecBlocks.PRECISION_SPLITTER_TUNNEL.get()));
    public static final Supplier<BlockEntityType<LoadingArmBlockEntity>> LOADING_ARM = BLOCK_ENTITY_TYPES.register("loading_arm",
            () -> new BlockEntityType<>(LoadingArmBlockEntity::new, TecBlocks.LOADING_ARM.get()));
    public static final Supplier<BlockEntityType<ShaftBlockEntity>> SHAFT = BLOCK_ENTITY_TYPES.register("shaft",
            () -> new BlockEntityType<>(ShaftBlockEntity::new, TecBlocks.SHAFT.get(), TecBlocks.BEVEL_GEARBOX.get(), TecBlocks.CLUTCH.get(),
                    TecBlocks.REVERSING_GEAR.get(), TecBlocks.HOBSON_JOINT.get()));
    public static final Supplier<BlockEntityType<UtilityPoleBlockEntity>> UTILITY_POLE = BLOCK_ENTITY_TYPES.register("utility_pole",
            () -> new BlockEntityType<>(UtilityPoleBlockEntity::new, TecBlocks.UTILITY_POLE.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.zipline.ZiplineAnchorBlockEntity>> ZIPLINE_ANCHOR = BLOCK_ENTITY_TYPES.register("zipline_anchor",
            () -> new BlockEntityType<>(dev.nooktech.zipline.ZiplineAnchorBlockEntity::new, TecBlocks.ZIPLINE_ANCHOR.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.ropeway.RopewayStationBlockEntity>> ROPEWAY_STATION = BLOCK_ENTITY_TYPES.register(
            "ropeway_station", () -> new BlockEntityType<>(dev.nooktech.ropeway.RopewayStationBlockEntity::new, TecBlocks.ROPEWAY_STATION.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.ropeway.RopewayTowerBlockEntity>> ROPEWAY_TOWER = BLOCK_ENTITY_TYPES.register(
            "ropeway_tower", () -> new BlockEntityType<>(dev.nooktech.ropeway.RopewayTowerBlockEntity::new, TecBlocks.ROPEWAY_TOWER.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.power.SolarTroughBlockEntity>> SOLAR_TROUGH = BLOCK_ENTITY_TYPES.register("solar_trough",
            () -> new BlockEntityType<>(dev.nooktech.power.SolarTroughBlockEntity::new, TecBlocks.SOLAR_TROUGH.get()));
    public static final Supplier<BlockEntityType<BatteryBlockEntity>> BATTERY = BLOCK_ENTITY_TYPES.register("battery",
            () -> new BlockEntityType<>(BatteryBlockEntity::new, TecBlocks.BATTERY.get(), TecBlocks.LARGE_BATTERY.get()));
    /** The empty one of the upper parts whose block's own is its foot's (UpperPartBlockEntity). */
    public static final Supplier<BlockEntityType<dev.nooktech.machine.UpperPartBlockEntity>> UPPER_PART = BLOCK_ENTITY_TYPES.register("upper_part",
            () -> new BlockEntityType<>(dev.nooktech.machine.UpperPartBlockEntity::of, TecBlocks.ZIPLINE_ANCHOR.get(),
                    TecBlocks.ROPEWAY_STATION.get(), TecBlocks.LARGE_BATTERY.get()));
    public static final Supplier<BlockEntityType<CokeOvenBlockEntity>> COKE_OVEN = BLOCK_ENTITY_TYPES.register("coke_oven",
            () -> new BlockEntityType<>(CokeOvenBlockEntity::new, TecBlocks.COKE_OVEN.get()));
    public static final Supplier<BlockEntityType<BlastFurnaceBlockEntity>> BLAST_FURNACE = BLOCK_ENTITY_TYPES.register("blast_furnace",
            () -> new BlockEntityType<>(BlastFurnaceBlockEntity::new, TecBlocks.BLAST_FURNACE.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.steel.CokePusherBlockEntity>> COKE_PUSHER = BLOCK_ENTITY_TYPES.register("coke_pusher",
            () -> new BlockEntityType<>(dev.nooktech.steel.CokePusherBlockEntity::new, TecBlocks.COKE_PUSHER.get()));
    public static final Supplier<BlockEntityType<SinterMachineBlockEntity>> SINTER_MACHINE = BLOCK_ENTITY_TYPES.register("sinter_machine",
            () -> new BlockEntityType<>(SinterMachineBlockEntity::new, TecBlocks.SINTER_MACHINE.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.steel.LimeKilnBlockEntity>> LIME_KILN = BLOCK_ENTITY_TYPES.register("lime_kiln",
            () -> new BlockEntityType<>(dev.nooktech.steel.LimeKilnBlockEntity::new, TecBlocks.LIME_KILN.get()));
    public static final Supplier<BlockEntityType<ConverterBlockEntity>> CONVERTER = BLOCK_ENTITY_TYPES.register("converter",
            () -> new BlockEntityType<>(ConverterBlockEntity::new, TecBlocks.CONVERTER.get()));
    public static final Supplier<BlockEntityType<ArcFurnaceBlockEntity>> ARC_FURNACE = BLOCK_ENTITY_TYPES.register("arc_furnace",
            () -> new BlockEntityType<>(ArcFurnaceBlockEntity::new, TecBlocks.ARC_FURNACE.get()));
    public static final Supplier<BlockEntityType<DesulfurizerBlockEntity>> DESULFURIZER = BLOCK_ENTITY_TYPES.register("desulfurizer",
            () -> new BlockEntityType<>(DesulfurizerBlockEntity::new, TecBlocks.DESULFURIZER.get()));
    public static final Supplier<BlockEntityType<TarStillBlockEntity>> TAR_STILL = BLOCK_ENTITY_TYPES.register("tar_still",
            () -> new BlockEntityType<>(TarStillBlockEntity::new, TecBlocks.TAR_STILL.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.dye.DyeWorksBlockEntity>> DYE_WORKS = BLOCK_ENTITY_TYPES.register("dye_works",
            () -> new BlockEntityType<>(dev.nooktech.dye.DyeWorksBlockEntity::new, TecBlocks.DYE_WORKS.get()));

    public static final Supplier<BlockEntityType<dev.nooktech.storage.StorageTerminalBlockEntity>> STORAGE_TERMINAL = BLOCK_ENTITY_TYPES.register(
            "storage_terminal", () -> new BlockEntityType<>(dev.nooktech.storage.StorageTerminalBlockEntity::new, TecBlocks.STORAGE_TERMINAL.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.storage.StockSensorBlockEntity>> STOCK_SENSOR = BLOCK_ENTITY_TYPES.register(
            "stock_sensor", () -> new BlockEntityType<>(dev.nooktech.storage.StockSensorBlockEntity::new, TecBlocks.STOCK_SENSOR.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.tank.LargeExperienceTankBlockEntity>> LARGE_EXPERIENCE_TANK = BLOCK_ENTITY_TYPES.register(
            "large_experience_tank", () -> new BlockEntityType<>(dev.nooktech.tank.LargeExperienceTankBlockEntity::new, TecBlocks.LARGE_EXPERIENCE_TANK.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.lava.LavaPipeBlockEntity>> LAVA_PIPE = BLOCK_ENTITY_TYPES.register(
            "lava_pipe", () -> new BlockEntityType<>(dev.nooktech.lava.LavaPipeBlockEntity::new, TecBlocks.LAVA_PIPE.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.lava.LavaTankBlockEntity>> LAVA_TANK = BLOCK_ENTITY_TYPES.register(
            "lava_tank", () -> new BlockEntityType<>(dev.nooktech.lava.LavaTankBlockEntity::new, TecBlocks.LAVA_TANK.get()));
    public static final Supplier<BlockEntityType<dev.nooktech.cauldron.LiquidCauldronBlockEntity>> LIQUID_CAULDRON = BLOCK_ENTITY_TYPES.register(
            "liquid_cauldron", () -> new BlockEntityType<>(dev.nooktech.cauldron.LiquidCauldronBlockEntity::new, TecBlocks.LIQUID_CAULDRON.get()));
    /** Nookworks' Baler, one of the add-on's machines while it is installed (mixin.BalerBlockMixin gives its block this). */
    public static final Supplier<BlockEntityType<dev.nooktech.packing.BalerBlockEntity>> BALER = BLOCK_ENTITY_TYPES.register(
            "baler", () -> new BlockEntityType<>(dev.nooktech.packing.BalerBlockEntity::new, dev.nookworks.registry.ModRecycling.BALER_BLOCK.get()));

    private TecBlockEntities() {}
}
