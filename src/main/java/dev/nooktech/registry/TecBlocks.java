package dev.nooktech.registry;

import dev.nooktech.wire.UtilityPoleBlock;
import dev.nooktech.drawing.WireDrawerBlock;
import dev.nooktech.carving.PumpkinCarverBlock;
import dev.nooktech.magnet.ShortRangeMagnetChestBlock;
import dev.nooktech.chunk.ChunkLoaderBlock;
import dev.nooktech.automation.BlockBreakerBlock;
import dev.nooktech.automation.BlockPlacerBlock;
import dev.nooktech.power.PowerMeterBlock;
import dev.nooktech.quarry.QuarryBlock;
import dev.nooktech.crafting.AutoCrafterBlock;
import dev.nooktech.farm.FeederBlock;
import dev.nooktech.enchanting.EnchanterBlock;
import dev.nooktech.enchanting.EnchantmentExtractorBlock;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.LoadingArmBlock;
import dev.nooktech.brewing.AutoBrewerBlock;
import dev.nooktech.fishing.FishingMachineBlock;
import dev.nooktech.NookTech;
import dev.nooktech.hopper.LongHopperIntakeBlock;
import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.hopper.LongHopperPipeBlock;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.deco.CatwalkBlock;
import dev.nooktech.deco.HBeamBlock;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.ConverterBlockEntity;
import dev.nooktech.steel.SinterMachineBlockEntity;
import dev.nooktech.steel.SteelMachineBlockEntity;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nooktech.sifter.ElectricSifterBlock;
import dev.nooktech.shaft.BevelGearboxBlock;
import dev.nooktech.shaft.ClutchBlock;
import dev.nooktech.shaft.HobsonJointBlock;
import dev.nooktech.shaft.ReversingGearBlock;
import dev.nooktech.shaft.ShaftBlock;
import dev.nooktech.zipline.ZiplineAnchorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TecBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NookTech.MODID);

    /**
     * A rubber belt over steel rollers: set down, broken and struck as steel, walked on soft, as a mat is (its steps and
     * its fall the wool's); with a hopper's copper sound it clanked under every step. Since 26.4 a block's sounds are data:
     * this set is data/nooktech/block_sound_set/belt.json (tools/gen_data.py).
     */
    static final ResourceKey<BlockSoundSet> BELT = ResourceKey.create(Registries.BLOCK_SOUND_SET, NookTech.id("belt"));

    // a Magnet Chest pulling only what lies right by it, of Nookworks' Magnet Chest's steel
    public static final DeferredBlock<ShortRangeMagnetChestBlock> SHORT_RANGE_MAGNET_CHEST = BLOCKS.registerBlock("short_range_magnet_chest",
            ShortRangeMagnetChestBlock::new, TecBlocks::metal);

    // ---- the Long Hopper ----
    public static final DeferredBlock<LongHopperIntakeBlock> LONG_HOPPER_INTAKE = BLOCKS.registerBlock("long_hopper_intake",
            LongHopperIntakeBlock::new, p -> ironLine(p).noOcclusion());
    // solid whatever their joins, as Nookworks' pipes are (forceSolidOn): a straight run or a nozzle set sideways is not
    // washed away by a bucket poured on it (a liquid replaces what is not solid), and it is in #minecraft:blocks_motion
    public static final DeferredBlock<LongHopperPipeBlock> LONG_HOPPER_PIPE = BLOCKS.registerBlock("long_hopper_pipe",
            LongHopperPipeBlock::new, p -> ironLine(p).strength(1.5F, 4.8F).noOcclusion().forceSolidOn());
    public static final DeferredBlock<LongHopperOutletBlock> LONG_HOPPER_OUTLET = BLOCKS.registerBlock("long_hopper_outlet",
            LongHopperOutletBlock::new, p -> ironLine(p).noOcclusion().forceSolidOn());

    // ---- machines ----
    // solid, as every full-looking machine: a chest under it stays shut as under any block (the user, 2026-10-26: its
    // lower body is a cabinet, not Nookworks' airy Sifter on legs); hiding of its neighbours only its foot, which its
    // lower cabinet closes (ElectricSifterBlock#getOcclusionShape)
    public static final DeferredBlock<ElectricSifterBlock> ELECTRIC_SIFTER = BLOCKS.registerBlock("electric_sifter",
            ElectricSifterBlock::new, TecBlocks::machine);
    public static final DeferredBlock<FishingMachineBlock> FISHING_MACHINE = BLOCKS.registerBlock("fishing_machine",
            FishingMachineBlock::new, p -> machine(p).noOcclusion());
    public static final DeferredBlock<AutoBrewerBlock> AUTO_BREWER = BLOCKS.registerBlock("auto_brewer", AutoBrewerBlock::new,
            p -> machine(p).noOcclusion());
    // it keeps its liquid experience in its item, so it is a keeper (no tool needed for it, no blast breaks it)
    public static final DeferredBlock<EnchanterBlock> ENCHANTER = BLOCKS.registerBlock("enchanter", EnchanterBlock::new,
            p -> keeper(p).noOcclusion());
    // a keeper too, for the same reason: its liquid experience goes with it
    public static final DeferredBlock<EnchantmentExtractorBlock> ENCHANTMENT_EXTRACTOR = BLOCKS.registerBlock("enchantment_extractor",
            EnchantmentExtractorBlock::new, p -> keeper(p).noOcclusion());
    public static final DeferredBlock<FeederBlock> FEEDER = BLOCKS.registerBlock("feeder", FeederBlock::new, p -> spruce(p).noOcclusion());
    // a lower cabinet, its capstans and die block on its lid: no full block, so it lets light by
    public static final DeferredBlock<WireDrawerBlock> WIRE_DRAWER = BLOCKS.registerBlock("wire_drawer", WireDrawerBlock::new,
            p -> machine(p).noOcclusion());
    // a power hammer over an anvil on a lower cabinet: no full block, so it lets light by
    public static final DeferredBlock<dev.nooktech.smithing.PoweredSmithingTableBlock> POWERED_SMITHING_TABLE = BLOCKS.registerBlock(
            "powered_smithing_table", dev.nooktech.smithing.PoweredSmithingTableBlock::new, p -> machine(p).noOcclusion());
    // a loom's frame on a lower cabinet: no full block, so it lets light by
    public static final DeferredBlock<dev.nooktech.loom.PoweredLoomBlock> POWERED_LOOM = BLOCKS.registerBlock("powered_loom",
            dev.nooktech.loom.PoweredLoomBlock::new, p -> machine(p).noOcclusion());
    // two reels on a lower cabinet: no full block, so it lets light by
    public static final DeferredBlock<dev.nooktech.deck.TapeDeckBlock> TAPE_DECK = BLOCKS.registerBlock("tape_deck",
            dev.nooktech.deck.TapeDeckBlock::new, p -> machine(p).noOcclusion());
    // a saw bench, its blade and guard on its table: no full block, so it lets light by
    public static final DeferredBlock<dev.nooktech.woodcutting.WoodcutterBlock> WOODCUTTER = BLOCKS.registerBlock("woodcutter",
            dev.nooktech.woodcutting.WoodcutterBlock::new, p -> machine(p).noOcclusion());
    // a lower cabinet, its turntable and knife on its lid: no full block, so it lets light by
    public static final DeferredBlock<PumpkinCarverBlock> PUMPKIN_CARVER = BLOCKS.registerBlock("pumpkin_carver", PumpkinCarverBlock::new,
            p -> machine(p).noOcclusion());
    // a lower cabinet, its bowl and rotor on its lid: no full block, so it lets light by; a keeper, its vegetable oil kept
    // in its item as Nookworks' keepers keep theirs
    public static final DeferredBlock<dev.nooktech.centrifuge.CentrifugeBlock> CENTRIFUGE = BLOCKS.registerBlock("centrifuge",
            dev.nooktech.centrifuge.CentrifugeBlock::new, p -> keeper(p).noOcclusion());
    // a lower cabinet, its fixture plate and arm on its lid: no full block, so it lets light by
    public static final DeferredBlock<AutoCrafterBlock> AUTO_CRAFTER = BLOCKS.registerBlock("auto_crafter", AutoCrafterBlock::new,
            p -> machine(p).noOcclusion());
    // a framed cabinet as Nookworks' machines are, keeping its book in its item when broken (MobData): a keeper, so no
    // missing pickaxe or creeper costs the eggs it took
    public static final DeferredBlock<dev.nooktech.databank.MobDataBankBlock> MOB_DATA_BANK = BLOCKS.registerBlock("mob_data_bank",
            dev.nooktech.databank.MobDataBankBlock::new, p -> keeper(p).noOcclusion());
    // a lower cabinet, its survey plate and anchor on its lid: no full block, so it lets light by
    public static final DeferredBlock<ChunkLoaderBlock> CHUNK_LOADER = BLOCKS.registerBlock("chunk_loader", ChunkLoaderBlock::new,
            p -> machine(p).noOcclusion());
    // a lower cabinet, its drilling rig on its lid: no full block, so it lets light by
    public static final DeferredBlock<QuarryBlock> QUARRY = BLOCKS.registerBlock("quarry", QuarryBlock::new, p -> machine(p).noOcclusion());
    // a keeper: what it dug and held for want of room goes in its item when it is broken, as its power does
    // (LargeQuarryBlockEntity), so no blast breaks it and no tool is needed for it
    public static final DeferredBlock<dev.nooktech.quarry.LargeQuarryBlock> LARGE_QUARRY = BLOCKS.registerBlock("large_quarry",
            dev.nooktech.quarry.LargeQuarryBlock::new, p -> keeper(p).noOcclusion());
    // full cabinets, their cutter head and mouth standing a little proud of their fronts
    public static final DeferredBlock<BlockBreakerBlock> BLOCK_BREAKER = BLOCKS.registerBlock("block_breaker", BlockBreakerBlock::new,
            p -> machine(p).noOcclusion());
    public static final DeferredBlock<BlockPlacerBlock> BLOCK_PLACER = BLOCKS.registerBlock("block_placer", BlockPlacerBlock::new,
            TecBlocks::machine);
    // the Coordinate Transporter: a full cabinet; its exits stand as an End portal does (TransporterExitBlock) - no hand,
    // blast, Wither or dragon breaks one (#minecraft:wither_immune, #minecraft:dragon_immune), nothing pushes one, nothing
    // bumps into one, and it glows
    public static final DeferredBlock<dev.nooktech.transport.CoordinateTransporterBlock> COORDINATE_TRANSPORTER = BLOCKS.registerBlock(
            "coordinate_transporter", dev.nooktech.transport.CoordinateTransporterBlock::new, TecBlocks::machine);
    public static final DeferredBlock<dev.nooktech.transport.TransporterExitBlock> TRANSPORTER_EXIT = BLOCKS.registerBlock("transporter_exit",
            dev.nooktech.transport.TransporterExitBlock::new, p -> p.mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)
                    .strength(-1.0F, 3_600_000.0F).noLootTable().noOcclusion().noCollision().sound(BlockSoundSets.AMETHYST_BLOCK)
                    .lightLevel(s -> 9).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE)
                    .isValidSpawn((s, l, p2, e) -> false).isRedstoneConductor((s, l, p2) -> false).isSuffocating((s, l, p2) -> false)
                    .isViewBlocking((s, l, p2, near) -> false));
    // the Bulkhead Node and the Plasma Bulkhead it raises (the user, 2026-12-10): nothing breaks either - no hand or tool,
    // blast, Wither or dragon (#minecraft:wither_immune, #minecraft:dragon_immune) - and nothing pushes either; the node is
    // taken up by the Nookworks Wrench's Recover mode alone (#nookworks:wrench_pickup), its charge kept
    public static final DeferredBlock<dev.nooktech.bulkhead.BulkheadNodeBlock> BULKHEAD_NODE = BLOCKS.registerBlock("bulkhead_node",
            dev.nooktech.bulkhead.BulkheadNodeBlock::new, p -> p.mapColor(net.minecraft.world.level.material.MapColor.COLOR_GRAY)
                    // its shape read from the plasma beside it (BulkheadNodeBlock#fins), and solid all the same: no flow washes it away
                    .strength(-1.0F, 3_600_000.0F).noOcclusion().dynamicShape().forceSolidOn().sound(BlockSoundSets.NETHERITE_BLOCK)
                    .lightLevel(s -> s.getValue(dev.nooktech.bulkhead.BulkheadNodeBlock.ACTIVE) ? 10
                            : s.getValue(dev.nooktech.bulkhead.BulkheadNodeBlock.CHARGED) ? 3 : 0)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE).isValidSpawn((s, l, p2, e) -> false)
                    .isRedstoneConductor((s, l, p2) -> false));
    public static final DeferredBlock<dev.nooktech.bulkhead.PlasmaBulkheadBlock> PLASMA_BULKHEAD = BLOCKS.registerBlock("plasma_bulkhead",
            dev.nooktech.bulkhead.PlasmaBulkheadBlock::new, p -> p.mapColor(net.minecraft.world.level.material.MapColor.COLOR_LIGHT_BLUE)
                    .strength(-1.0F, 3_600_000.0F).noLootTable().noOcclusion().sound(BlockSoundSets.AMETHYST_BLOCK).lightLevel(s -> 7).randomTicks()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE).isValidSpawn((s, l, p2, e) -> false)
                    .isRedstoneConductor((s, l, p2) -> false).isSuffocating((s, l, p2) -> false).isViewBlocking((s, l, p2, near) -> false));
    // a box between two terminals: no full block, so it lets light by
    public static final DeferredBlock<PowerMeterBlock> POWER_METER = BLOCKS.registerBlock("power_meter", PowerMeterBlock::new,
            p -> machine(p).noOcclusion());
    // the Monitor: a panel as thin as a painting (light, broken by hand) and its small controller box; solid whatever
    // their shape (forceSolidOn), so a bucket of water poured on one washes none away
    public static final DeferredBlock<dev.nooktech.monitor.MonitorScreenBlock> MONITOR_SCREEN = BLOCKS.registerBlock("monitor_screen",
            dev.nooktech.monitor.MonitorScreenBlock::new,
            p -> p.mapColor(MapColor.SNOW).strength(0.8F).sound(BlockSoundSets.METAL).noOcclusion().forceSolidOn());
    public static final DeferredBlock<dev.nooktech.monitor.MonitorControllerBlock> MONITOR_CONTROLLER = BLOCKS.registerBlock("monitor_controller",
            dev.nooktech.monitor.MonitorControllerBlock::new, p -> machine(p).noOcclusion().forceSolidOn()
                    .lightLevel(state -> state.getValue(dev.nookworks.machine.MachineBlockEntity.RUNNING) ? 3 : 0));
    public static final DeferredBlock<ConveyorBeltBlock> CONVEYOR_BELT = BLOCKS.registerBlock("conveyor_belt", ConveyorBeltBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(BELT).noOcclusion());
    // a length of belt with a sorter's housing over it (conveyor.SortingTunnelBlock): as the belt, of its dark steel
    public static final DeferredBlock<dev.nooktech.conveyor.SortingTunnelBlock> SORTING_TUNNEL = BLOCKS.registerBlock("sorting_tunnel",
            p -> new dev.nooktech.conveyor.SortingTunnelBlock(dev.nookworks.sorter.SorterTier.ITEM, p),
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL).noOcclusion());
    public static final DeferredBlock<dev.nooktech.conveyor.SortingTunnelBlock> PRECISION_SORTING_TUNNEL = BLOCKS.registerBlock("precision_sorting_tunnel",
            p -> new dev.nooktech.conveyor.SortingTunnelBlock(dev.nookworks.sorter.SorterTier.PRECISION, p),
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL).noOcclusion());
    // the same housing splitting by shares (conveyor.SplitterTunnelBlock)
    public static final DeferredBlock<dev.nooktech.conveyor.SplitterTunnelBlock> SPLITTER_TUNNEL = BLOCKS.registerBlock("splitter_tunnel",
            p -> new dev.nooktech.conveyor.SplitterTunnelBlock(dev.nookworks.sorter.SorterTier.ITEM, p),
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL).noOcclusion());
    public static final DeferredBlock<dev.nooktech.conveyor.SplitterTunnelBlock> PRECISION_SPLITTER_TUNNEL = BLOCKS.registerBlock("precision_splitter_tunnel",
            p -> new dev.nooktech.conveyor.SplitterTunnelBlock(dev.nookworks.sorter.SorterTier.PRECISION, p),
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL).noOcclusion());
    // a turret and its arm on a machine's top: no full block
    public static final DeferredBlock<LoadingArmBlock> LOADING_ARM = BLOCKS.registerBlock("loading_arm", LoadingArmBlock::new,
            p -> machine(p).noOcclusion().forceSolidOn());
    // a frame of the belt's dark steel to stand a belt on, stacked as high as it runs: solid as the catwalk is
    public static final DeferredBlock<dev.nooktech.conveyor.ConveyorTrestleBlock> CONVEYOR_TRESTLE = BLOCKS.registerBlock("conveyor_trestle",
            dev.nooktech.conveyor.ConveyorTrestleBlock::new, p -> metal(p).mapColor(MapColor.COLOR_GRAY).strength(2.0F, 6.0F).noOcclusion().forceSolidOn());
    // a line of shafts: steel, solid whatever their shape (forceSolidOn), so a bucket of water poured on one washes none
    // of it away, as Nookworks' pipes
    public static final DeferredBlock<ShaftBlock> SHAFT = BLOCKS.registerBlock("shaft", ShaftBlock::new,
            p -> steelLine(p).noOcclusion().forceSolidOn());
    public static final DeferredBlock<BevelGearboxBlock> BEVEL_GEARBOX = BLOCKS.registerBlock("bevel_gearbox", BevelGearboxBlock::new,
            p -> steelLine(p).noOcclusion().forceSolidOn());
    public static final DeferredBlock<ClutchBlock> CLUTCH = BLOCKS.registerBlock("clutch", ClutchBlock::new,
            p -> steelLine(p).noOcclusion().forceSolidOn());
    public static final DeferredBlock<ReversingGearBlock> REVERSING_GEAR = BLOCKS.registerBlock("reversing_gear", ReversingGearBlock::new,
            p -> steelLine(p).noOcclusion().forceSolidOn());
    public static final DeferredBlock<HobsonJointBlock> HOBSON_JOINT = BLOCKS.registerBlock("hobson_joint", HobsonJointBlock::new,
            p -> steelLine(p).noOcclusion().forceSolidOn());
    public static final DeferredBlock<UtilityPoleBlock> UTILITY_POLE = BLOCKS.registerBlock("utility_pole", UtilityPoleBlock::new,
            p -> spruce(p).noOcclusion());

    // solid whatever its piece's shape (forceSolidOn), so water poured on the post standing in a river washes none of it
    // away, as vanilla's rule (a liquid replaces what is not solid) would wash away its eyed top
    public static final DeferredBlock<ZiplineAnchorBlock> ZIPLINE_ANCHOR = BLOCKS.registerBlock("zipline_anchor",
            ZiplineAnchorBlock::new, p -> metal(p).noOcclusion().forceSolidOn());
    // the ropeway: its station a machine three blocks high, its towers lattice steel; both solid whatever their shapes,
    // as the anchor is
    public static final DeferredBlock<dev.nooktech.ropeway.RopewayStationBlock> ROPEWAY_STATION = BLOCKS.registerBlock("ropeway_station",
            dev.nooktech.ropeway.RopewayStationBlock::new, p -> machine(p).noOcclusion().forceSolidOn());
    public static final DeferredBlock<dev.nooktech.ropeway.RopewayTowerBlock> ROPEWAY_TOWER = BLOCKS.registerBlock("ropeway_tower",
            dev.nooktech.ropeway.RopewayTowerBlock::new, p -> metal(p).noOcclusion().forceSolidOn());
    public static final DeferredBlock<dev.nooktech.ropeway.RopewayPierBlock> ROPEWAY_PIER = BLOCKS.registerBlock("ropeway_pier",
            dev.nooktech.ropeway.RopewayPierBlock::new, p -> metal(p).noOcclusion().forceSolidOn());

    // ---- power ----
    // keepers: a billion FE kept in the item is no less to lose than a tank of oil (no tool needed for it, no blast breaks it)
    public static final DeferredBlock<BatteryBlock> BATTERY = BLOCKS.registerBlock("battery", BatteryBlock::new, TecBlocks::keeper);
    // the Solar Trough: a steel pedestal, its trough of mirrors drawn turning over it
    public static final DeferredBlock<dev.nooktech.power.SolarTroughBlock> SOLAR_TROUGH = BLOCKS.registerBlock("solar_trough",
            dev.nooktech.power.SolarTroughBlock::new, p -> metal(p).mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.0F, 6.0F).noOcclusion());
    public static final DeferredBlock<LargeBatteryBlock> LARGE_BATTERY = BLOCKS.registerBlock("large_battery", LargeBatteryBlock::new,
            p -> keeper(p).noOcclusion());

    // ---- the steelworks (dev.nooktech.steel) ----
    // the brick furnaces' doors: steel set in firebrick, lit by the fire while they work, as Nookworks' Generator is; they
    // sound as the nether bricks of five of their faces (the sound check of 2026-11-14: they sounded as metal), and play
    // the bass drum under a note block as nether bricks do (the r25 check of 2026-11-28: they played the harp)
    public static final DeferredBlock<BrickFurnaceBlock> COKE_OVEN = BLOCKS.registerBlock("coke_oven",
            p -> new BrickFurnaceBlock(BrickStructure.COKE_OVEN, p),
            p -> keeper(p).sound(BlockSoundSets.NETHER_BRICKS).instrument(NoteBlockInstrument.BASEDRUM)
                    .lightLevel(TecBlocks::fireLight)); // keeps its tar
    public static final DeferredBlock<BrickFurnaceBlock> BLAST_FURNACE = BLOCKS.registerBlock("blast_furnace",
            p -> new BrickFurnaceBlock(BrickStructure.BLAST_FURNACE, p),
            p -> machine(p).sound(BlockSoundSets.NETHER_BRICKS).instrument(NoteBlockInstrument.BASEDRUM).lightLevel(TecBlocks::fireLight));
    public static final DeferredBlock<BrickFurnaceBlock.Machine<SinterMachineBlockEntity>> SINTER_MACHINE = BLOCKS.registerBlock("sinter_machine",
            p -> new BrickFurnaceBlock.Machine<>(TecBlockEntities.SINTER_MACHINE, SinterMachineBlockEntity::new,
                    SteelMachineBlockEntity::serverTick, TecSounds.SINTER_MACHINE_RUN, p),
            p -> machine(p).noOcclusion().lightLevel(TecBlocks::fireLight));
    // its gas goes along Nookworks' Ducts to the Stirring Tanks (#nookworks:duct_joins; steel.KilnGas)
    public static final DeferredBlock<BrickFurnaceBlock.LimeKiln> LIME_KILN = BLOCKS.registerBlock("lime_kiln",
            p -> new BrickFurnaceBlock.LimeKiln(TecSounds.LIME_KILN_RUN, p),
            p -> machine(p).noOcclusion().lightLevel(TecBlocks::fireLight));
    public static final DeferredBlock<BrickFurnaceBlock.Machine<ConverterBlockEntity>> CONVERTER = BLOCKS.registerBlock("converter",
            p -> new BrickFurnaceBlock.Machine<>(TecBlockEntities.CONVERTER, ConverterBlockEntity::new, SteelMachineBlockEntity::serverTick,
                    TecSounds.CONVERTER_RUN, p), p -> machine(p).noOcclusion().lightLevel(TecBlocks::fireLight));
    public static final DeferredBlock<BrickFurnaceBlock.Machine<ArcFurnaceBlockEntity>> ARC_FURNACE = BLOCKS.registerBlock("arc_furnace",
            // a keeper since it holds lava (2026-12-26), as every machine that keeps a liquid is
            p -> new BrickFurnaceBlock.ArcFurnace(TecSounds.ARC_FURNACE_RUN, p), p -> keeper(p).noOcclusion().lightLevel(TecBlocks::fireLight));
    // what a built brick furnace stands into the air round its bricks - its throat's charge, its pipes - to be bumped
    // into (steel.FurnaceWorks): set and taken away by the furnace, no hand's to break
    public static final DeferredBlock<dev.nooktech.steel.FurnaceWorksBlock> FURNACE_WORKS = BLOCKS.registerBlock("furnace_works",
            dev.nooktech.steel.FurnaceWorksBlock::new, p -> p.mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(-1.0F, 3_600_000.0F).noLootTable().noOcclusion().forceSolidOn().sound(BlockSoundSets.METAL)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE).isValidSpawn((s, l, p2, e) -> false)
                    .isRedstoneConductor((s, l, p2) -> false).isSuffocating((s, l, p2) -> false).isViewBlocking((s, l, p2, near) -> false));
    // where the brick furnaces give out at a side (steel.FurnacePorts; the user, 2026-11-26): the Coke Oven's pusher, of
    // cast iron and steel, a machine's to mine; the Blast Furnace's Iron Tap and Slag Notch, firebricks with their cast
    // plates, as hard as nether bricks, sounding and playing under a note block as them, lit while they run
    public static final DeferredBlock<dev.nooktech.steel.CokePusherBlock> COKE_PUSHER = BLOCKS.registerBlock("coke_pusher",
            dev.nooktech.steel.CokePusherBlock::new, p -> machine(p).noOcclusion());
    public static final DeferredBlock<dev.nooktech.steel.FurnaceOutletBlock> IRON_TAP = BLOCKS.registerBlock("iron_tap",
            p -> new dev.nooktech.steel.FurnaceOutletBlock(dev.nooktech.steel.FurnaceOutletBlock.Kind.IRON, p), TecBlocks::outlet);
    public static final DeferredBlock<dev.nooktech.steel.FurnaceOutletBlock> SLAG_NOTCH = BLOCKS.registerBlock("slag_notch",
            p -> new dev.nooktech.steel.FurnaceOutletBlock(dev.nooktech.steel.FurnaceOutletBlock.Kind.SLAG, p), TecBlocks::outlet);

    private static BlockBehaviour.Properties outlet(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.NETHER).requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(BlockSoundSets.NETHER_BRICKS)
                .instrument(NoteBlockInstrument.BASEDRUM).lightLevel(dev.nooktech.steel.FurnaceOutletBlock::light);
    }
    public static final DeferredBlock<BrickFurnaceBlock.Desulfurizer> DESULFURIZER = BLOCKS.registerBlock("desulfurizer",
            p -> new BrickFurnaceBlock.Desulfurizer(TecSounds.DESULFURIZER_RUN, p), p -> machine(p).noOcclusion());
    // a cabinet under Nookworks' Distillation Columns, keeping its tar and creosote in its item as Nookworks' keepers do
    public static final DeferredBlock<BrickFurnaceBlock.Machine<TarStillBlockEntity>> TAR_STILL = BLOCKS.registerBlock("tar_still",
            p -> new BrickFurnaceBlock.Machine<>(TecBlockEntities.TAR_STILL, TarStillBlockEntity::new, TarStillBlockEntity::serverTick,
                    TecSounds.TAR_STILL_RUN, p), TecBlocks::keeper);
    // a framed cabinet keeping its benzene in its item as Nookworks' keepers do (its methanol and its reserves with it)
    public static final DeferredBlock<dev.nooktech.dye.DyeWorksBlock> DYE_WORKS = BLOCKS.registerBlock("dye_works",
            dev.nooktech.dye.DyeWorksBlock::new, TecBlocks::keeper);
    /** Nine steel ingots: harder to break than an iron block. */
    /** A cauldron of brine, made by salting one of water: steel is quenched in it (dev.nooktech.quench). As a cauldron. */
    public static final DeferredBlock<dev.nooktech.quench.BrineCauldronBlock> BRINE_CAULDRON = BLOCKS.registerBlock("brine_cauldron",
            dev.nooktech.quench.BrineCauldronBlock::new, p -> p.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2.0F).noOcclusion());
    /**
     * A cauldron of a liquid with no cauldron of its own - the add-on's coal tar, creosote oil, benzene, another mod's
     * (dev.nooktech.cauldron). As a cauldron, as Nookworks' cauldrons of its liquids are.
     */
    public static final DeferredBlock<dev.nooktech.cauldron.LiquidCauldronBlock> LIQUID_CAULDRON = BLOCKS.registerBlock("liquid_cauldron",
            dev.nooktech.cauldron.LiquidCauldronBlock::new, p -> p.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2.0F).noOcclusion());
    /**
     * Cauldrons of the add-on's own liquids, each its own as Nookworks' liquids have theirs (dev.nooktech.cauldron.TecCauldrons:
     * the user, 2026-11-10), so a pipe fills an empty cauldron with them. As a cauldron.
     */
    public static final DeferredBlock<dev.nooktech.cauldron.TecCauldronBlock> COAL_TAR_CAULDRON = cauldron("coal_tar_cauldron",
            dev.nooktech.cauldron.TecCauldrons.COAL_TAR);
    public static final DeferredBlock<dev.nooktech.cauldron.TecCauldronBlock> CREOSOTE_OIL_CAULDRON = cauldron("creosote_oil_cauldron",
            dev.nooktech.cauldron.TecCauldrons.CREOSOTE_OIL);
    public static final DeferredBlock<dev.nooktech.cauldron.TecCauldronBlock> BENZENE_CAULDRON = cauldron("benzene_cauldron",
            dev.nooktech.cauldron.TecCauldrons.BENZENE);

    private static DeferredBlock<dev.nooktech.cauldron.TecCauldronBlock> cauldron(String id, net.minecraft.core.cauldron.CauldronInteraction.Dispatcher interactions) {
        return BLOCKS.registerBlock(id, p -> new dev.nooktech.cauldron.TecCauldronBlock(interactions, p),
                p -> p.mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2.0F).noOcclusion());
    }
    // the Reinforced Machine Chassis set down as a block, as Nookworks' Machine Chassis is (the user, 2026-11-08: 「機械シャーシは
    // 置けるので、強化機械シャーシも置けたら嬉しい」): its open steel frame and braces, as its item shows it, so it hides
    // nothing beside it (noOcclusion, as Nookworks' open machines); mined, sounding and shown on a map as a machine
    public static final DeferredBlock<Block> REINFORCED_MACHINE_CHASSIS = BLOCKS.registerSimpleBlock("reinforced_machine_chassis",
            p -> machine(p).noOcclusion());
    public static final DeferredBlock<Block> STEEL_BLOCK = BLOCKS.registerSimpleBlock("steel_block",
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL)
                    .instrument(NoteBlockInstrument.IRON_XYLOPHONE));
    // the steel decoration: rolled steel, a pickaxe's; not full blocks, so they let light by - and solid whatever their
    // shape (forceSolidOn), so water poured on a catwalk washes none of it away, as Nookworks' pipes
    public static final DeferredBlock<HBeamBlock> H_BEAM = BLOCKS.registerBlock("h_beam", HBeamBlock::new,
            p -> metal(p).mapColor(MapColor.COLOR_GRAY).noOcclusion().forceSolidOn());
    // Fine Glass (the user, 2026-11-05: 「ちゃんと設置できるブロックにして。当然板ガラスも作って」): glass as vanilla's is, clearer -
    // drawn translucent, near colourless, its faces joined between neighbours - and its pane; each gives itself back broken,
    // as it took a retort's work to make
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> FINE_GLASS = BLOCKS.registerBlock("fine_glass",
            net.minecraft.world.level.block.TransparentBlock::new, TecBlocks::glass);
    public static final DeferredBlock<net.minecraft.world.level.block.IronBarsBlock> FINE_GLASS_PANE = BLOCKS.registerBlock("fine_glass_pane",
            net.minecraft.world.level.block.IronBarsBlock::new, TecBlocks::glass);
    // nine Tempered Velarium Ingots, the Heavy Hammer's head (the user, 2026-11-05): as hard as Nookworks' velarium block
    public static final DeferredBlock<Block> TEMPERED_VELARIUM_BLOCK = BLOCKS.registerSimpleBlock("tempered_velarium_block",
            p -> p.mapColor(MapColor.COLOR_CYAN).strength(50.0F, 1200.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.NETHERITE_BLOCK));
    // the H-beam in the red-brown of its shop primer (錆止め塗装; the user, 2026-11-05: 「赤いのも作ってみて」), the same beam
    public static final DeferredBlock<HBeamBlock> PRIMED_H_BEAM = BLOCKS.registerBlock("primed_h_beam", HBeamBlock::new,
            p -> metal(p).mapColor(MapColor.TERRACOTTA_RED).noOcclusion().forceSolidOn());
    public static final DeferredBlock<CatwalkBlock> CATWALK = BLOCKS.registerBlock("catwalk", CatwalkBlock::new,
            p -> metal(p).mapColor(MapColor.COLOR_GRAY).strength(2.0F, 6.0F).noOcclusion().forceSolidOn());
    // the catwalk's stairs and ladder, of its steel (dev.nooktech.deco): solid as it is; the ladder pushed off as vanilla's
    public static final DeferredBlock<dev.nooktech.deco.SteelStairsBlock> STEEL_STAIRS = BLOCKS.registerBlock("steel_stairs",
            dev.nooktech.deco.SteelStairsBlock::new, p -> metal(p).mapColor(MapColor.COLOR_GRAY).strength(2.0F, 6.0F).noOcclusion().forceSolidOn());
    public static final DeferredBlock<dev.nooktech.deco.SteelLadderBlock> STEEL_LADDER = BLOCKS.registerBlock("steel_ladder",
            dev.nooktech.deco.SteelLadderBlock::new, p -> metal(p).mapColor(MapColor.COLOR_GRAY).strength(1.5F, 6.0F).noOcclusion().forceSolidOn()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    // the brace across a bay between H-beams (the user, 2026-12-13), of the beams' steel, as quick to take up as the catwalk
    public static final DeferredBlock<dev.nooktech.deco.SteelBraceBlock> STEEL_BRACE = BLOCKS.registerBlock("steel_brace",
            dev.nooktech.deco.SteelBraceBlock::new, p -> metal(p).mapColor(MapColor.COLOR_GRAY).strength(2.0F, 6.0F).noOcclusion().forceSolidOn());
    // the Large Experience Tank: a steel vessel of liquid experience, a keeper as Nookworks' tanks are (what it holds
    // kept in its item, no explosion breaking it), its windows lit by the liquid as theirs are
    public static final DeferredBlock<dev.nooktech.tank.LargeExperienceTankBlock> LARGE_EXPERIENCE_TANK = BLOCKS.registerBlock(
            "large_experience_tank", dev.nooktech.tank.LargeExperienceTankBlock::new, p -> keeper(p).mapColor(MapColor.COLOR_GRAY));

    // ---- the lava line (dev.nooktech.lava; the user, 2026-12-26): a pipe of steel on firebrick, quick to take up as
    // Nookworks' Copper Pipe is, its sight ports glowing while there is lava in it; a tank, a keeper as every tank, its
    // windows glowing with the lava in it
    public static final DeferredBlock<dev.nooktech.lava.LavaPipeBlock> LAVA_PIPE = BLOCKS.registerBlock("lava_pipe",
            dev.nooktech.lava.LavaPipeBlock::new, p -> steelLine(p).strength(1.5F, 6.0F).noOcclusion().forceSolidOn()
                    .lightLevel(state -> state.getValue(dev.nooktech.lava.LavaPipeBlock.LIT) ? dev.nooktech.lava.LavaPipeBlock.GLOW : 0));
    public static final DeferredBlock<dev.nooktech.lava.LavaTankBlock> LAVA_TANK = BLOCKS.registerBlock("lava_tank",
            dev.nooktech.lava.LavaTankBlock::new, p -> keeper(p).mapColor(MapColor.COLOR_GRAY).lightLevel(dev.nooktech.lava.LavaTankBlock::light));

    // ---- storage: the terminal a machine of dark steel, the cable a thin run of it (a pickaxe's, quick to take up)
    public static final DeferredBlock<dev.nooktech.storage.StorageTerminalBlock> STORAGE_TERMINAL = BLOCKS.registerBlock("storage_terminal",
            dev.nooktech.storage.StorageTerminalBlock::new, TecBlocks::machine);
    public static final DeferredBlock<dev.nooktech.storage.StorageCableBlock> STORAGE_CABLE = BLOCKS.registerBlock("storage_cable",
            dev.nooktech.storage.StorageCableBlock::new, p -> steelLine(p).strength(1.0F, 4.8F).noOcclusion().forceSolidOn());
    // the Audio Cable: a thin rubber-sheathed line, soft to break
    public static final DeferredBlock<dev.nooktech.monitor.AudioCableBlock> AUDIO_CABLE = BLOCKS.registerBlock("audio_cable",
            dev.nooktech.monitor.AudioCableBlock::new, p -> steelLine(p).strength(0.6F, 3.0F).noOcclusion().forceSolidOn());
    // the Stock Sensor: a small box on a cable's plug, of the cable's metal; solid whatever its shape, as the cable is
    public static final DeferredBlock<dev.nooktech.storage.StockSensorBlock> STOCK_SENSOR = BLOCKS.registerBlock("stock_sensor",
            dev.nooktech.storage.StockSensorBlock::new, p -> steelLine(p).strength(1.0F, 4.8F).noOcclusion().forceSolidOn());
    // the Signal Display: a block of dark steel showing the signal it is given on its screen (the user, 2026-11-25)
    public static final DeferredBlock<dev.nooktech.signal.SignalDisplayBlock> SIGNAL_DISPLAY = BLOCKS.registerBlock("signal_display",
            dev.nooktech.signal.SignalDisplayBlock::new, p -> machine(p).isRedstoneConductor(TecBlocks::never));

    /**
     * A fire lights what is round it while it burns, as Nookworks' Generator gives light: a brick furnace's door, built whole
     * and working; the Sinter Machine's bed, the Converter's mouth and the Arc Furnace's arc while they work.
     */
    private static int fireLight(net.minecraft.world.level.block.state.BlockState state) {
        boolean formed = !state.hasProperty(BrickFurnaceBlock.FORMED) || state.getValue(BrickFurnaceBlock.FORMED);
        return formed && state.getValue(MachineBlockEntity.RUNNING) ? 13 : 0;
    }

    /** Steel, as Nookworks' machines and its Iron Workbench are (its ModBlocks.metalProperties). */
    /** Glass's properties, as vanilla's glass and its pane have them. */
    private static BlockBehaviour.Properties glass(BlockBehaviour.Properties p) {
        return p.instrument(NoteBlockInstrument.HAT).strength(0.3F).sound(BlockSoundSets.GLASS).noOcclusion()
                .isValidSpawn(TecBlocks::never).isRedstoneConductor(TecBlocks::never).isSuffocating(TecBlocks::never);
    }

    private static boolean never(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    private static boolean never(BlockState state, BlockGetter level, BlockPos pos, EntityType<?> type) {
        return false;
    }

    static BlockBehaviour.Properties metal(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL);
    }

    /**
     * A piece of a line - a pipe, a cable and its sensor, a shaft and its gearboxes - which a bare hand takes up too, as
     * Nookworks' pipes and Energy Cable are (the user, 2026-11-06: 「ケーブルは素手でも落ちる」); a pickaxe only quicker.
     * Machines and the structural steel keep wanting a pickaxe. In steel, or in a hopper's black iron ({@link #ironLine}).
     */
    static BlockBehaviour.Properties steelLine(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(BlockSoundSets.METAL);
    }

    /** A hopper's black iron, the Long Hopper's: as hard as a hopper, sounding as one (vanilla's hopper is metal). */
    static BlockBehaviour.Properties ironLine(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.COLOR_BLACK).strength(3.0F, 4.8F).sound(BlockSoundSets.METAL);
    }

    /** A machine of dark steel, as Nookworks' are: it mines, sounds and shows on a map as theirs do beside it. */
    static BlockBehaviour.Properties machine(BlockBehaviour.Properties p) {
        return metal(p);
    }

    /**
     * A machine that keeps a liquid in its item when it is broken, as Nookworks' keepers (its ModBlocks.keeperProperties,
     * the user's rule there) - and a battery, whose whole worth is the charge its item keeps: it drops to any tool or a
     * bare hand, and no explosion breaks it, as the Storage Barrels, so what it holds is never lost to a missing pickaxe
     * or a creeper. A pickaxe is still the quick way.
     */
    static BlockBehaviour.Properties keeper(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(3.0F, ModBlocks.KEEPER_BLAST_RESISTANCE).sound(BlockSoundSets.METAL);
    }

    /**
     * Spruce, as Nookworks' Crate is wood: an axe's, a bass under a note block, set alight by lava beside it - but not
     * flammable of itself, so a fire eats no feed (Nookworks' Planter and barrels are not either). The Utility Pole burns
     * as a wooden fence does, by its own odds (UtilityPoleBlock#getBurnOdds; the r25 check of 2026-11-28).
     */
    static BlockBehaviour.Properties spruce(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.PODZOL).instrument(NoteBlockInstrument.BASS).strength(2.0F).sound(BlockSoundSets.WOOD).ignitedByLava();
    }

    /**
     * A packed Storage Barrel set down (dev.nooktech.packing): wrapped as a barrel is, a barrel's strength and an axe's, its
     * packing muffling it; never pushed by a piston, which would leave what it holds behind or twice.
     */
    public static final DeferredBlock<dev.nooktech.packing.PackedBarrelBlock> PACKED_STORAGE_BARREL = BLOCKS.registerBlock("packed_storage_barrel",
            dev.nooktech.packing.PackedBarrelBlock::new, p -> p.mapColor(MapColor.COLOR_BROWN).instrument(NoteBlockInstrument.BASS)
                    .strength(2.5F).sound(BlockSoundSets.WOOL).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE).noOcclusion());

    private TecBlocks() {}
}
