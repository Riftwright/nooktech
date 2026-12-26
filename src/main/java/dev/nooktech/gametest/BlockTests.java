package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.hopper.LongHopperIntakeBlock;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.hopper.LongHopperOutletBlock;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.PowerMeterBlock;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import dev.nooktech.wire.UtilityPoleBlock;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The add-on's blocks as blocks, doing for the world what Nookworks' do: the energy networks and comparators told when a
 * machine is set down or taken away, the Wrench turning them, a side-less pipe given only what comes out below, their
 * sounds while they work, their solidity under 26.3's tags, no way through the thin ones for a mob, shapes as drawn.
 */
final class BlockTests {
    static void register() {
        test("a_machine_set_against_a_generator_is_powered_at_once", 40, BlockTests::poweredAtOnce);
        test("a_comparator_reading_a_machine_through_a_block_drops_when_it_is_broken", 60, BlockTests::comparatorDrops);
        test("the_wrench_turns_the_add_on_machines_as_nookworks_own", BlockTests::wrenchTurns);
        test("asked_from_no_side_a_machine_gives_out_only_what_comes_out_below", BlockTests::sidelessGivesOutBelow);
        test("the_add_on_sounds_are_whole_and_subtitled", BlockTests::soundsAreWhole);
        test("machines_sound_only_while_they_work", BlockTests::soundWhileWorking);
        test("every_block_keeps_its_solidity_under_the_motion_tags", BlockTests::solidity);
        test("every_block_entity_block_has_one_in_every_state", BlockTests::blockEntityInEveryState);
        test("pipes_posts_and_machines_are_no_way_through", BlockTests::noWayThrough);
        test("a_large_batterys_upper_half_answers_as_its_lower", BlockTests::largeBatteryPart);
        test("belts_and_poles_follow_a_mirror", BlockTests::mirrored);
        test("hopper_parts_and_poles_are_shaped_as_drawn", BlockTests::shapesAsDrawn);
        test("a_breakers_motor_and_a_quarrys_sheave_stand_out_as_drawn", BlockTests::partsStandOut);
        test("a_breakers_cutter_and_the_lower_cabinets_feet_draw_no_face_and_no_lit_nub", BlockTests::noFaceNoNub);
        test("back_corners_pair_no_side_feature_into_eyes", BlockTests::backs);
        test("a_breakers_hazard_band_runs_each_dash_over_its_edge", BlockTests::hazardBand);
        test("a_batterys_foot_rim_shows_its_frame_not_its_lit_gauge", BlockTests::batteryRim);
        test("a_running_chunk_loaders_windows_glow_with_its_crystal", BlockTests::chunkLoaderGlow);
        test("a_poles_crossarm_braces_are_grey_steel_straps", BlockTests::braces);
    }

    /**
     * A Creative Generator pushes power to what touches it by a reach it keeps for a second or two: an Electric Sifter set
     * against it has it look again at once (TecMachineBlock#onPlace), as Nookworks' own machines do.
     */
    static void poweredAtOnce(GameTestHelper helper) {
        BlockPos generator = new BlockPos(3, 1, 3);
        BlockPos sifter = generator.east();
        helper.setBlock(generator, ModBlocks.CREATIVE_GENERATOR.get());
        helper.runAfterDelay(4, () -> helper.setBlock(sifter, TecBlocks.ELECTRIC_SIFTER.get()));
        helper.runAfterDelay(8, () -> {
            check(helper, helper.getBlockEntity(sifter, ElectricSifterBlockEntity.class).energyStored() > 0,
                    "the sifter set against a running generator should have power within a few ticks, not a reach's time later");
            helper.succeed();
        });
    }

    /** A comparator reads a machine through a solid block; broken, the machine has the comparator told (as a furnace does). */
    static void comparatorDrops(GameTestHelper helper) {
        BlockPos machine = new BlockPos(1, 1, 3);
        BlockPos reader = machine.east(2);
        helper.setBlock(machine, TecBlocks.ELECTRIC_SIFTER.get());
        helper.setBlock(machine.east(), Blocks.STONE);
        helper.setBlock(reader, Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        helper.getBlockEntity(machine, ElectricSifterBlockEntity.class).setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 64));
        helper.runAfterDelay(10, () -> {
            check(helper, helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal() > 0,
                    "the comparator should read the gravel in the sifter through the stone");
            helper.setBlock(machine, Blocks.AIR);
        });
        helper.runAfterDelay(20, () -> {
            check(helper, helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal() == 0,
                    "with the sifter gone the comparator should read nothing");
            helper.succeed();
        });
    }

    /**
     * Nookworks' Wrench gives another mod's block the click first and turns it only if the block does nothing with it:
     * every add-on machine lets it by (not opening its screen), so a click turns it clockwise and a sneak-click back.
     */
    static void wrenchTurns(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        List<Block> machines = List.of(TecBlocks.ELECTRIC_SIFTER.get(), TecBlocks.FISHING_MACHINE.get(), TecBlocks.AUTO_BREWER.get(),
                TecBlocks.ENCHANTER.get(), TecBlocks.ENCHANTMENT_EXTRACTOR.get(), TecBlocks.FEEDER.get(), TecBlocks.WIRE_DRAWER.get(), TecBlocks.PUMPKIN_CARVER.get(), TecBlocks.AUTO_CRAFTER.get(), TecBlocks.CHUNK_LOADER.get(), TecBlocks.QUARRY.get(),
                TecBlocks.SINTER_MACHINE.get(), TecBlocks.CONVERTER.get(), TecBlocks.ARC_FURNACE.get(), TecBlocks.TAR_STILL.get(),
                TecBlocks.CENTRIFUGE.get(), TecBlocks.WOODCUTTER.get(), TecBlocks.POWERED_SMITHING_TABLE.get(), TecBlocks.POWERED_LOOM.get(),
                TecBlocks.TAPE_DECK.get());
        for (int i = 0; i < machines.size(); i++) {
            Block block = machines.get(i);
            BlockPos pos = new BlockPos(i % 7, 1, 1 + i / 7 * 2);
            helper.setBlock(pos, block.defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
            BlockPos at = helper.absolutePos(pos);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
            player.setShiftKeyDown(false);
            InteractionResult own = helper.getBlockState(pos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            check(helper, own == InteractionResult.PASS, block + " should let the Wrench's click by, not take it: " + own);
            InteractionResult turned = wrench.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            check(helper, turned.consumesAction() && helper.getBlockState(pos).getValue(TecMachineBlock.FACING) == Direction.EAST,
                    block + " should be turned clockwise by the Wrench, faces " + helper.getBlockState(pos).getValue(TecMachineBlock.FACING));
            player.setShiftKeyDown(true);
            InteractionResult back = wrench.getItem().onItemUseFirst(wrench, new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            check(helper, back.consumesAction() && helper.getBlockState(pos).getValue(TecMachineBlock.FACING) == Direction.NORTH,
                    block + " should be turned back by a sneak-click, faces " + helper.getBlockState(pos).getValue(TecMachineBlock.FACING));
        }
        helper.succeed();
    }

    /**
     * Another mod asking a machine's items from no side takes only what a hopper below would: the Electric Sifter's
     * results, never its gear, mesh or what it is sifting; nothing from a Long Hopper's intake, which gives out nowhere.
     */
    static void sidelessGivesOutBelow(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.ELECTRIC_SIFTER.get());
        ElectricSifterBlockEntity sifter = helper.getBlockEntity(pos, ElectricSifterBlockEntity.class);
        ItemStack gear = new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get());
        ItemStack mesh = new ItemStack(ModItems.BRASS_MESH.get());
        sifter.setItem(ElectricSifterBlockEntity.GEAR, gear.copy());
        sifter.setItem(ElectricSifterBlockEntity.MESH, mesh.copy());
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 4));
        sifter.setItem(ElectricSifterBlockEntity.FIRST_RESULT, new ItemStack(Items.FLINT, 3));
        var items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), null);
        check(helper, items != null, "the sifter should offer its items side-less");
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, items.extract(ElectricSifterBlockEntity.GEAR, ItemResource.of(gear), 1, transaction) == 0, "the gear stays in");
            check(helper, items.extract(ElectricSifterBlockEntity.MESH, ItemResource.of(mesh), 1, transaction) == 0, "the mesh stays in");
            check(helper, items.extract(ElectricSifterBlockEntity.INPUT, ItemResource.of(Items.GRAVEL), 4, transaction) == 0,
                    "what it is sifting stays in");
            check(helper, items.extract(ElectricSifterBlockEntity.FIRST_RESULT, ItemResource.of(Items.FLINT), 3, transaction) == 3,
                    "its results come out, as they would below");
        }
        BlockPos intakePos = new BlockPos(4, 1, 1);
        helper.setBlock(intakePos, TecBlocks.LONG_HOPPER_INTAKE.get());
        helper.getBlockEntity(intakePos, LongHopperIntakeBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        var intake = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(intakePos), null);
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, intake != null && intake.extract(0, ItemResource.of(Items.COBBLESTONE), 8, transaction) == 0,
                    "a Long Hopper's intake gives nothing out, side-less either");
        }
        helper.succeed();
    }

    /**
     * Every sound of the add-on's is in sounds.json, and nothing else is; its subtitle is written in all eight languages
     * (a missing one shows its key); a vanilla event it plays exists (a wrong name plays nothing at all).
     */
    static void soundsAreWhole(GameTestHelper helper) {
        JsonObject sounds = DataTests.read("/assets/" + NookTech.MODID + "/sounds.json");
        check(helper, sounds != null, "no sounds.json");
        List<JsonObject> languages = new ArrayList<>();
        for (String code : DataTests.LANGUAGES) {
            languages.add(DataTests.read("/assets/" + NookTech.MODID + "/lang/" + code + ".json"));
        }
        var registered = TecSounds.SOUND_EVENTS.getEntries();
        for (var holder : registered) {
            String name = holder.getId().getPath();
            check(helper, sounds.has(name), name + " is in sounds.json");
            if (name.startsWith("item.")) {
                // an item's sound is named after an item there is (before 1.0 two were after the Wire Rope's old item)
                Identifier item = Identifier.fromNamespaceAndPath(NookTech.MODID, name.split("\\.")[1]);
                check(helper, BuiltInRegistries.ITEM.containsKey(item), name + " is named after an item there is: " + item);
            }
            JsonObject entry = sounds.getAsJsonObject(name);
            String subtitle = entry.has("subtitle") ? entry.get("subtitle").getAsString() : "";
            check(helper, !subtitle.isEmpty() && languages.stream().allMatch(lang -> lang != null && lang.has(subtitle)),
                    name + " has a subtitle every language writes: " + subtitle);
            for (JsonElement element : entry.getAsJsonArray("sounds")) {
                JsonObject sound = element.getAsJsonObject();
                Identifier played = Identifier.parse(sound.get("name").getAsString());
                if (sound.has("type") && sound.get("type").getAsString().equals("event")) {
                    check(helper, BuiltInRegistries.SOUND_EVENT.containsKey(played), name + " plays " + played + ", which is there");
                } else {
                    // a file of ours (tools/sounds/gen_sounds.py): there (a missing one plays nothing), and mono - a
                    // stereo sound is not placed where it plays but heard everywhere at full volume
                    int channels = oggChannels("/assets/" + played.getNamespace() + "/sounds/" + played.getPath() + ".ogg");
                    check(helper, channels == 1, name + "'s file " + played + " is there and mono, has " + channels + " channels");
                }
            }
        }
        check(helper, sounds.size() == registered.size(), "sounds.json defines nothing that is not registered: "
                + sounds.size() + " entries, " + registered.size() + " sounds");
        helper.succeed();
    }

    /** The channels an Ogg Vorbis file has, from its identification header; -1 for no such file. */
    private static int oggChannels(String path) {
        try (var in = NookTech.class.getResourceAsStream(path)) {
            if (in == null) {
                return -1;
            }
            byte[] head = in.readNBytes(128);
            for (int i = 0; i + 11 < head.length; i++) {
                if (head[i] == 1 && head[i + 1] == 'v' && head[i + 2] == 'o' && head[i + 3] == 'r' && head[i + 4] == 'b'
                        && head[i + 5] == 'i' && head[i + 6] == 's') {
                    return head[i + 11]; // after the type, "vorbis" and four bytes of version
                }
            }
            return 0;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("cannot read " + path, e);
        }
    }

    /**
     * Every add-on machine that shows it is working sounds now and then while it works, and not while it stands, as
     * Nookworks' SoundTests asks of its own; a built structure only built. A battery is a silent cell, as a real one.
     * The Block Placer and the Storage Terminal make no sound at work: the user wanted none there (2026-12-26).
     */
    static void soundWhileWorking(GameTestHelper helper) {
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof TecMachineBlock machine) || !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NookTech.MODID)) {
                continue;
            }
            BlockState state = block.defaultBlockState();
            if (block instanceof BatteryBlock || block instanceof PowerMeterBlock) {
                check(helper, !state.hasProperty(MachineBlockEntity.RUNNING) && machine.workSound(state) == null,
                        block + " is silent and lampless (a battery, the meter: power passes through them unheard)");
                continue;
            }
            if (block instanceof dev.nooktech.deck.TapeDeckBlock) {
                // the Tape Deck has no sound of its own at work: what is heard is its song
                check(helper, machine.workSound(state.setValue(MachineBlockEntity.RUNNING, true)) == null, block + " sounds only its song");
                continue;
            }
            if (block instanceof dev.nooktech.automation.BlockPlacerBlock || block instanceof dev.nooktech.storage.StorageTerminalBlock) {
                // the block a Block Placer sets is heard, not the placer; a Storage Terminal's screen says nothing
                check(helper, machine.workSound(state.setValue(MachineBlockEntity.RUNNING, true)) == null, block + " makes no sound at work");
                continue;
            }
            if (state.hasProperty(BrickFurnaceBlock.FORMED)) {
                check(helper, machine.workSound(state.setValue(MachineBlockEntity.RUNNING, true)) == null, block + " is quiet unbuilt");
                state = state.setValue(BrickFurnaceBlock.FORMED, true);
            }
            check(helper, machine.workSound(state.setValue(MachineBlockEntity.RUNNING, false)) == null, block + " is quiet while it stands");
            check(helper, machine.workSound(state.setValue(MachineBlockEntity.RUNNING, true)) != null, block + " sounds while it works");
            checked++;
        }
        check(helper, checked >= 8, "the machines that work, " + checked + " of them");
        ConveyorBeltBlock belt = TecBlocks.CONVEYOR_BELT.get();
        check(helper, belt.workSound(belt.defaultBlockState()) == null && belt.workSound(belt.defaultBlockState().setValue(ConveyorBeltBlock.RUNNING, true)) != null,
                "a belt sounds only while it runs");
        helper.succeed();
    }

    /**
     * 26.3 reads what blocks motion (rain and snow, suffocation, a camera inside, a floor to teleport to, a flow turned)
     * and what a flood washes away from two block tags, where 26.2 worked both out from the shape: every block of the
     * add-on's keeps what 26.2 made of it - solid in any state, in #minecraft:blocks_motion; never solid and holding no
     * liquid, in #minecraft:washed_away_by_fluids (Nookworks' DataTests.blocksKeepTheirSolidity, for ours).
     */
    static void solidity(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(NookTech.MODID)) {
                continue;
            }
            BlockState state = block.defaultBlockState();
            if (block.getStateDefinition().getPossibleStates().stream().anyMatch(BlockState::isSolid)) {
                if (!state.is(BlockTags.BLOCKS_MOTION)) {
                    wrong.add(id + " is solid, but not in #minecraft:blocks_motion");
                }
            } else if (!(block instanceof LiquidBlockContainer) && !(block instanceof net.minecraft.world.level.block.LiquidBlock)
                    // a Coordinate Transporter's exit stands as an End portal does, which no flow washes away either
                    && !(block instanceof dev.nooktech.transport.TransporterExitBlock)
                    && !state.is(BlockTags.WASHED_AWAY_BY_FLUIDS)) {
                wrong.add(id + " is not solid, but not in #minecraft:washed_away_by_fluids");
            }
        }
        check(helper, wrong.isEmpty(), String.join(" | ", wrong));
        // and solid in every state, so a bucket poured on one - a straight pipe, a nozzle, a built structure's piece -
        // does not wash it away (vanilla lets a liquid replace whatever is not solid)
        List<String> washed = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NookTech.MODID)
                    && !(block instanceof net.minecraft.world.level.block.LiquidBlock)) {
                block.getStateDefinition().getPossibleStates().stream().filter(state -> state.canBeReplaced(Fluids.WATER)).findFirst()
                        .ifPresent(state -> washed.add(state.toString()));
            }
        }
        check(helper, washed.isEmpty(), "a bucket of water would wash these away: " + String.join(" | ", washed));
        helper.succeed();
    }

    /**
     * A mob plans no path through a pipe, a nozzle, a funnel, a post, a trestle or a machine (a built structure's pieces are no full
     * blocks), as through none of Nookworks' pipes or vanilla's hopper and lightning rod; nor through a belt since the r25 check
     * of 2026-11-28 - it is walked over, as a slab is, not walked into (BlockFixTests).
     */
    static void noWayThrough(GameTestHelper helper) {
        List<Block> solid = List.of(TecBlocks.LONG_HOPPER_PIPE.get(), TecBlocks.LONG_HOPPER_INTAKE.get(), TecBlocks.LONG_HOPPER_OUTLET.get(),
                TecBlocks.UTILITY_POLE.get(), TecBlocks.ZIPLINE_ANCHOR.get(), TecBlocks.COKE_OVEN.get(), TecBlocks.BLAST_FURNACE.get(),
                TecBlocks.CONVEYOR_TRESTLE.get());
        for (Block block : solid) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                for (PathComputationType type : PathComputationType.values()) {
                    if (state.isPathfindable(type)) {
                        check(helper, false, state + " should be no way through (" + type + ")");
                    }
                }
            }
        }
        check(helper, !TecBlocks.CONVEYOR_BELT.get().defaultBlockState().isPathfindable(PathComputationType.LAND),
                "a belt is walked over, not into");
        helper.succeed();
    }

    /**
     * Power drawn from a Large Battery's upper half is asked of claims as its lower half's owner's (Nookworks' MachineIO.Part).
     * Its upper half's empty block entity (since 2026-12-10) answers as owned by the lower half's owner: Nookworks 1.12.0
     * asks a part with a block entity of its own as that one, which owning nobody would have let a stranger's battery draw
     * from a claimed cable.
     */
    static void largeBatteryPart(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        LargeBatteryBlock battery = TecBlocks.LARGE_BATTERY.get();
        BlockState upper = battery.defaultBlockState().setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER);
        check(helper, battery instanceof MachineIO.Part, "the Large Battery should be one machine with its upper half");
        check(helper, ((MachineIO.Part) battery).body(upper, pos.above()).equals(pos), "the upper half's body is the lower half");
        check(helper, ((MachineIO.Part) battery).body(battery.defaultBlockState(), pos).equals(pos), "the lower half is its own");
        helper.setBlock(pos, battery.defaultBlockState());
        helper.setBlock(pos.above(), upper);
        java.util.UUID owner = java.util.UUID.randomUUID();
        ((dev.nookworks.feature.DrawRights.Owned) helper.getBlockEntity(pos, net.minecraft.world.level.block.entity.BlockEntity.class)).setOwner(owner);
        var top = helper.getBlockEntity(pos.above(), net.minecraft.world.level.block.entity.BlockEntity.class);
        check(helper, top instanceof dev.nooktech.machine.UpperPartBlockEntity && top instanceof dev.nookworks.feature.DrawRights.Owned owned
                && owner.equals(owned.owner()), "the upper half's block entity answers claims as owned by the lower half's owner: " + top);
        var anchor = TecBlocks.ZIPLINE_ANCHOR.get().newBlockEntity(BlockPos.ZERO,
                TecBlocks.ZIPLINE_ANCHOR.get().defaultBlockState().setValue(dev.nooktech.zipline.ZiplineAnchorBlock.PART, 1));
        check(helper, anchor instanceof dev.nooktech.machine.UpperPartBlockEntity && !(anchor instanceof dev.nookworks.feature.DrawRights.Owned),
                "a part of no machine (a Zipline Anchor's) owns nothing: " + anchor);
        helper.succeed();
    }

    /** Placed mirrored by a structure block or a schematic, a belt carries the mirrored way and a pole's crossarm lies so. */
    static void mirrored(GameTestHelper helper) {
        for (Mirror mirror : Mirror.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState belt = TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing)
                        .setValue(ConveyorBeltBlock.LEFT_DRIVE, true).mirror(mirror);
                check(helper, belt.getValue(ConveyorBeltBlock.FACING) == mirror.mirror(facing),
                        "a belt carrying " + facing + " mirrored " + mirror + " carries " + mirror.mirror(facing));
                check(helper, belt.getValue(ConveyorBeltBlock.LEFT_DRIVE) == (mirror == Mirror.NONE) && belt.getValue(ConveyorBeltBlock.RIGHT_DRIVE) == (mirror != Mirror.NONE),
                        "a belt's gearbox at its left mirrored " + mirror + " is at its " + (mirror == Mirror.NONE ? "left" : "right"));
                BlockState pole = TecBlocks.UTILITY_POLE.get().defaultBlockState().setValue(UtilityPoleBlock.FACING, facing).mirror(mirror);
                check(helper, pole.getValue(UtilityPoleBlock.FACING) == mirror.mirror(facing), "a pole facing " + facing + " mirrored " + mirror);
            }
        }
        helper.succeed();
    }

    /**
     * What a player points at is what is drawn: the outlet's collar two pixels deep, the intake's boss where a pipe joins
     * its funnel, the pole's shoe and its insulators, and the top pole's timber cut a pixel over its crossarm; and an
     * open intake's floor drawn whole, nothing of the pipe's arm under it coming up through it.
     */
    static void shapesAsDrawn(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(BlockPos.ZERO);
        VoxelShape outlet = TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState().setValue(LongHopperOutletBlock.FACING, Direction.NORTH)
                .getShape(helper.getLevel(), at);
        check(helper, !inside(outlet, 4.5, 8, 13.5) && inside(outlet, 4.5, 8, 14.5) && inside(outlet, 8, 8, 13.5),
                "the outlet's collar should be 14 to 16 deep and its body reach it, as drawn");
        BlockState intake = TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState();
        check(helper, !inside(intake.getShape(helper.getLevel(), at), 8, 6.5, 0.5), "an intake joined to nothing has no boss on its north");
        check(helper, inside(intake.setValue(LongHopperIntakeBlock.NORTH, true).getShape(helper.getLevel(), at), 8, 6.5, 0.5),
                "an intake joined north has its boss there");
        check(helper, inside(intake.getShape(helper.getLevel(), at), 1.5, 12, 8) && !inside(intake.getShape(helper.getLevel(), at), 0.5, 12, 8)
                && !inside(intake.getShape(helper.getLevel(), at), 2.5, 8, 8), "the intake's funnel steps in under its rim, as drawn");
        // looked down into an open intake, its floor shows nothing of the line under it: no part of a pipe's arm (nor of
        // the item's, which is drawn from it) reaches up through the floor inside the bowl (x, z 2..14) - its collar,
        // up to 12, came up beside the grate as a green bar
        double floorTop = at(element(DataTests.read("/assets/" + NookTech.MODID + "/models/block/long_hopper_intake_none.json"), "floor"), "to", 1);
        for (String model : List.of("block/long_hopper_intake_arm", "block/long_hopper_intake_x_arm", "item/long_hopper")) {
            int parts = 0;
            for (JsonElement e : DataTests.read("/assets/" + NookTech.MODID + "/models/" + model + ".json").getAsJsonArray("elements")) {
                JsonObject part = e.getAsJsonObject();
                String name = part.has("name") ? part.get("name").getAsString() : "";
                if (!name.equals("collar") && !name.equals("barrel")) {
                    continue;
                }
                boolean inBowl = at(part, "from", 0) < 14 && at(part, "to", 0) > 2 && at(part, "from", 2) < 14 && at(part, "to", 2) > 2;
                parts += inBowl ? 1 : 0;
                check(helper, !inBowl || at(part, "to", 1) < floorTop,
                        model + "'s " + name + " comes up through the intake's floor (" + floorTop + "): its top at " + at(part, "to", 1));
            }
            check(helper, parts > 0, model + " has its arm under the bowl");
        }
        BlockState pole = TecBlocks.UTILITY_POLE.get().defaultBlockState();
        check(helper, inside(pole.getShape(helper.getLevel(), at), 5.5, 1, 5.5), "the pole's shoe is part of it");
        check(helper, inside(pole.getShape(helper.getLevel(), at), 2, 15, 8), "and its insulator, over its crossarm");
        // the top pole's timber ends a pixel over its crossarm, drawn so and shaped so (run up to the block's top, a lone
        // pole read as a little figure, its head between white fists); a pole under another runs its full height
        JsonObject cut = element(DataTests.read("/assets/" + NookTech.MODID + "/models/block/utility_pole_shaft_top.json"), "pole");
        check(helper, cut != null && at(cut, "to", 1) == 13, "the top pole's timber is drawn ending a pixel over its crossarm (12)");
        JsonObject end = cut.getAsJsonObject("faces").getAsJsonObject("up");
        check(helper, end.get("texture").getAsString().equals("#top") && !end.has("cullface"), "its cut end shows its end grain, never culled");
        check(helper, inside(pole.getShape(helper.getLevel(), at), 8, 12.5, 8) && !inside(pole.getShape(helper.getLevel(), at), 8, 13.5, 8),
                "and its shape ends there too");
        check(helper, inside(pole.setValue(UtilityPoleBlock.TOP, false).getShape(helper.getLevel(), at), 8, 15.5, 8),
                "a pole with another on it runs up to the block's top, as drawn");
        boolean fullUnder = false;
        boolean cutOnTop = false;
        for (JsonElement e : DataTests.read("/assets/" + NookTech.MODID + "/blockstates/utility_pole.json").getAsJsonArray("multipart")) {
            JsonObject part = e.getAsJsonObject();
            String model = part.getAsJsonObject("apply").get("model").getAsString();
            String top = part.has("when") && part.getAsJsonObject("when").has("top") ? part.getAsJsonObject("when").get("top").getAsString() : "any";
            fullUnder |= model.equals(NookTech.MODID + ":block/utility_pole_shaft") && top.equals("false");
            cutOnTop |= model.equals(NookTech.MODID + ":block/utility_pole_shaft_top") && top.equals("true");
            check(helper, !model.startsWith(NookTech.MODID + ":block/utility_pole_shaft") || !top.equals("any"), "a shaft drawn on every pole: " + model);
        }
        check(helper, fullUnder && cutOnTop, "the full timber under another pole, the cut one on top");
        JsonObject item = element(DataTests.read("/assets/" + NookTech.MODID + "/models/block/utility_pole_item.json"), "pole");
        check(helper, item != null && at(item, "to", 1) == 13, "its item the top pole's, cut over its crossarm");
        // the shapes stand in the world as they are built: a pipe beside an intake joins it
        place(helper, new BlockPos(3, 2, 3), TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState());
        place(helper, new BlockPos(3, 2, 2), TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState());
        check(helper, helper.getBlockState(new BlockPos(3, 2, 3)).getValue(LongHopperIntakeBlock.NORTH), "the intake joins the pipe north of it");
        helper.succeed();
    }

    /**
     * The Block Breaker's motor stands two pixels out, flush with the frame's rims and culled with them against a block
     * behind it, so the brass lip along its sides shows over its band - whose ring is a pixel and a half wide round it -
     * whichever way the breaker points (half a pixel of lip over a pixel's ring broke into dots, seen from over one
     * pointing down). The Quarry's sheave housing is a pixel longer than its auger at each end along the beam, so it
     * overhangs it as a part of its own, and the beam's halves end at it.
     */
    static void partsStandOut(GameTestHelper helper) {
        // each model: the axis the motor stands out along, and the block's face it stands out to
        Object[][] breakers = {{"block_breaker", 2, 0.0}, {"block_breaker_vertical", 1, 0.0}, {"block_breaker_vertical_down", 1, 16.0}};
        for (Object[] b : breakers) {
            JsonObject model = DataTests.read("/assets/" + NookTech.MODID + "/models/block/" + b[0] + ".json");
            int axis = (Integer) b[1];
            double face = (Double) b[2];
            JsonObject motor = element(model, "motor");
            JsonObject band = element(model, "motor band");
            check(helper, motor != null && band != null, b[0] + " has its motor and its band");
            double near = face == 0 ? at(motor, "from", axis) : at(motor, "to", axis);
            double far = face == 0 ? at(motor, "to", axis) : at(motor, "from", axis);
            check(helper, near == face && Math.abs(far - near) == 2, b[0] + "'s motor stands two pixels out, to the block's face");
            int culled = 0;
            for (var f : motor.getAsJsonObject("faces").entrySet()) {
                JsonObject data = f.getValue().getAsJsonObject();
                if (data.has("cullface")) {
                    culled++;
                } else {
                    JsonArray uv = data.getAsJsonArray("uv");
                    check(helper, uv.get(1).getAsDouble() == 13 && uv.get(3).getAsDouble() == 15,
                            b[0] + "'s motor side " + f.getKey() + " shows its brass lip and fins (rows 13..15): " + uv);
                }
            }
            check(helper, culled == 1, b[0] + "'s motor is culled on its outer face alone, as the frame's rims are");
            double ring = ((at(band, "to", 0) - at(band, "from", 0)) - (at(motor, "to", 0) - at(motor, "from", 0))) / 2;
            check(helper, ring == 1.5, b[0] + "'s band shows a ring a pixel and a half wide round its motor: " + ring);
        }
        JsonObject quarry = DataTests.read("/assets/" + NookTech.MODID + "/models/block/quarry.json");
        JsonObject auger = element(DataTests.read("/assets/" + NookTech.MODID + "/models/block/quarry_auger.json"), "auger");
        JsonObject housing = element(quarry, "sheave housing");
        check(helper, housing != null && auger != null, "the quarry has its sheave housing and its auger");
        check(helper, at(housing, "from", 0) == at(auger, "from", 0) - 1 && at(housing, "to", 0) == at(auger, "to", 0) + 1,
                "the sheave housing is a pixel longer than the auger at each end along the beam");
        for (JsonElement e : quarry.getAsJsonArray("elements")) {
            JsonObject beam = e.getAsJsonObject();
            if ("crossbeam".equals(beam.has("name") ? beam.get("name").getAsString() : null)) {
                check(helper, at(beam, "to", 0) <= at(housing, "from", 0) || at(beam, "from", 0) >= at(housing, "to", 0),
                        "the crossbeam's halves end at the sheave housing, not through it");
            }
        }
        helper.succeed();
    }

    /**
     * The Block Breaker's cutter boss (its head sheet's columns 10..15, rows 0..5, round the hub at rows 2..3) has its
     * flutes at heights of their own: no more than one dark cut over the hub, so it cannot read as two eyes over a mouth.
     * A lower cabinet's foot rail (its front's row 14, which the foot rim stands proud with and shows as a lit ledge)
     * carries nothing lit: the Auto Crafter's plate foot on it is dark brass its whole width (its lit corner stood out on
     * the rim as a bright nub).
     */
    static void noFaceNoNub(GameTestHelper helper) {
        BufferedImage head = texture("block_breaker_head");
        check(helper, head != null, "the breaker's head sheet is there");
        int overHub = 0;
        for (int y = 0; y < 2; y++) {
            for (int x = 10; x < 16; x++) {
                overHub += luma(head.getRGB(x, y)) < 140 ? 1 : 0;
            }
        }
        check(helper, overHub <= 1, "no two dark flutes stand over the cutter's hub: " + overHub);
        for (String front : List.of("electric_sifter_front", "auto_brewer_front", "auto_brewer_front_lit", "enchanter_front",
                "enchantment_extractor_front", "wire_drawer_front", "pumpkin_carver_front", "pumpkin_carver_front_lit", "auto_crafter_front", "chunk_loader_front", "quarry_front",
                "centrifuge_front")) {
            BufferedImage image = texture(front);
            check(helper, image != null, front + " is there");
            for (int x = 2; x < 14; x++) {
                check(helper, luma(image.getRGB(x, 14)) <= 80, front + "'s foot rail is lit at column " + x + ": a nub on the foot rim's ledge");
            }
        }
        helper.succeed();
    }

    /**
     * Seen from a back corner, a machine's back and side stand either side of the corner post. The Fishing Machine, the
     * Storage Terminal, the Tar Still, the Enchantment Extractor and the Quarry each carry one round thing on their sides
     * (a reel, the socket's brass ring, the outlet's ring, the grinding wheel, the depth gauge): the same on the back
     * stood level with the side's, a pair of eyes (DECISIONS' face rule), so their backs are their own. Each back is
     * drawn in its sides' frame (the posts' inner faces take its edge columns), and nothing on its panel is brass or
     * near-white, as those round things are.
     */
    static void backs(GameTestHelper helper) {
        for (String name : List.of("fishing_machine", "storage_terminal", "tar_still", "enchantment_extractor", "quarry")) {
            JsonObject textures = DataTests.read("/assets/" + NookTech.MODID + "/models/block/" + name + ".json").getAsJsonObject("textures");
            String north = textures.get("north").getAsString();
            String east = textures.get("east").getAsString();
            check(helper, east.equals(textures.get("west").getAsString()) && !north.equals(east),
                    name + "'s back is its own, its sides alike: " + north + ", " + east);
            BufferedImage back = texture(north.substring(north.indexOf('/') + 1));
            BufferedImage side = texture(east.substring(east.indexOf('/') + 1));
            check(helper, back != null && side != null, name + "'s back and side are there");
            int top = 0;  // a lower cabinet's elevation starts down its texture, the rows over it clear
            while (top < 16 && (side.getRGB(0, top) >>> 24) == 0) {
                top++;
            }
            for (int y = top; y < 16; y++) {
                for (int x : new int[] {0, 1, 14, 15}) {
                    check(helper, back.getRGB(x, y) == side.getRGB(x, y), name + "'s back is drawn in its sides' frame at " + x + "," + y);
                }
                for (int x = 2; x < 14 && y >= top + 2 && y < 14; x++) {
                    int c = back.getRGB(x, y);
                    check(helper, ((c >> 16) & 0xFF) - (c & 0xFF) < 50 && luma(c) < 200,
                            name + "'s back has brass or white on its panel at " + x + "," + y);
                }
            }
        }
        // the Chunk Loader's sight strip stands at the back half of both sides (the west side drawn the other way along)
        // and its back has none, so no corner sets two windows level beside a post: the glowing strip and the porthole's
        // gem flanked its front-west post as eyes at night
        JsonObject chunk = DataTests.read("/assets/" + NookTech.MODID + "/models/block/chunk_loader.json").getAsJsonObject("textures");
        String chunkBack = chunk.get("north").getAsString();
        check(helper, !chunkBack.equals(chunk.get("east").getAsString()) && !chunkBack.equals(chunk.get("west").getAsString())
                && !chunk.get("east").getAsString().equals(chunk.get("west").getAsString()), "the Chunk Loader's back and two sides are its own");
        BufferedImage east = texture("chunk_loader_side");
        BufferedImage west = texture("chunk_loader_side_west");
        BufferedImage back = texture(chunkBack.substring(chunkBack.indexOf('/') + 1));
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // an east face's texture runs back to front, a west face's front to back: the back half is x >= 8 east, < 8 west
                check(helper, !crystal(east.getRGB(x, y)) || x >= 8, "the east strip in the back half at " + x + "," + y);
                check(helper, !crystal(west.getRGB(x, y)) || x < 8, "the west strip in the back half at " + x + "," + y);
                check(helper, !crystal(back.getRGB(x, y)), "no strip on the back at " + x + "," + y);
            }
        }
        // the Tar Still's top: its plate plain inside its brass ring (texkit's specks there read as two eyes and a mouth)
        BufferedImage top = texture("tar_still_top");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                check(helper, Math.hypot(x + 0.5 - 8, y + 0.5 - 8) >= 3 || top.getRGB(x, y) == top.getRGB(7, 7),
                        "the Tar Still's top plain inside its ring at " + x + "," + y);
            }
        }
        helper.succeed();
    }

    private static boolean crystal(int c) {
        return (c >>> 24) > 0 && (c & 0xFF) > ((c >> 16) & 0xFF) && ((c >> 8) & 0xFF) - ((c >> 16) & 0xFF) > 20;
    }

    /**
     * The Block Breaker's hazard band runs each dash on over its edge, yellow over yellow and black over black, on every
     * band of its three models (set facing a side, up and down): each band's broad face and its half-pixel edge sampled
     * either side of the line they share, where the game lays their uv (a north face's texture runs east to west, so the
     * lid's and the foot's edges, given their broad faces' uv, showed each dash the other colour - a checker).
     */
    static void hazardBand(GameTestHelper helper) {
        BufferedImage hazard = texture("block_breaker_hazard");
        check(helper, hazard != null, "the hazard texture is there");
        for (String name : List.of("block_breaker", "block_breaker_vertical", "block_breaker_vertical_down")) {
            int bands = 0;
            for (JsonElement e : DataTests.read("/assets/" + NookTech.MODID + "/models/block/" + name + ".json").getAsJsonArray("elements")) {
                JsonObject band = e.getAsJsonObject();
                if (!band.has("name") || !band.get("name").getAsString().equals("hazard band")) {
                    continue;
                }
                bands++;
                double[] f = SteelTests.xyz(band, "from");
                double[] t = SteelTests.xyz(band, "to");
                JsonObject faces = band.getAsJsonObject("faces");
                List<String> sides = new ArrayList<>(faces.keySet());
                check(helper, sides.size() == 2, name + ": a band shows its broad face and its edge: " + sides);
                String a = sides.get(0);
                String b = sides.get(1);
                int axisA = axis(a);
                int axisB = axis(b);
                int along = 3 - axisA - axisB;
                double[] edge = new double[3];
                edge[axisA] = outward(a) > 0 ? t[axisA] : f[axisA];
                edge[axisB] = outward(b) > 0 ? t[axisB] : f[axisB];
                for (double k = f[along] + 0.5; k < t[along]; k++) {
                    double[] onA = edge.clone();
                    double[] onB = edge.clone();
                    onA[along] = k;
                    onB[along] = k;
                    onA[axisB] -= outward(b) * 0.1;  // a breath into each face from the line they share
                    onB[axisA] -= outward(a) * 0.1;
                    int colourA = texel(hazard, uvAt(a, faces.getAsJsonObject(a), f, t, onA));
                    int colourB = texel(hazard, uvAt(b, faces.getAsJsonObject(b), f, t, onB));
                    check(helper, colourA == colourB, name + ": its " + a + "/" + b + " band's dash changes colour over its edge at " + k);
                }
            }
            check(helper, bands == 4, name + " has its four bands: " + bands);
        }
        helper.succeed();
    }

    /**
     * A battery's front foot rim (its face and the ledge it stands proud with) is drawn from its back's elevation, whose
     * foot rows are its front's pixel for pixel, but whose rows over them are grey slats: from the front's own, the game's
     * smaller mipmaps took in the gauge's lowest lit segment just over the foot, a dotted line of its green along the
     * ledge. So for the Battery and the Large Battery's lower half at every charge.
     */
    static void batteryRim(GameTestHelper helper) {
        for (int charge = 0; charge <= 6; charge++) {
            for (String name : List.of("battery_" + charge, "large_battery_lower_" + charge)) {
                JsonObject model = DataTests.read("/assets/" + NookTech.MODID + "/models/block/" + name + ".json");
                JsonObject rim = null;
                for (JsonElement e : model.getAsJsonArray("elements")) {
                    JsonObject el = e.getAsJsonObject();
                    if (el.get("name").getAsString().equals("rim") && at(el, "from", 0) == 2 && at(el, "from", 1) == 0 && at(el, "from", 2) == 14) {
                        rim = el;
                    }
                }
                check(helper, rim != null, name + " has its front foot rim");
                for (String face : List.of("south", "up")) {
                    String tex = rim.getAsJsonObject("faces").getAsJsonObject(face).get("texture").getAsString();
                    check(helper, tex.equals("#north"), name + "'s front foot rim's " + face + " face from its back: " + tex);
                }
                JsonObject textures = model.getAsJsonObject("textures");
                String backName = textures.get("north").getAsString();
                String frontName = textures.get("south").getAsString();
                BufferedImage back = texture(backName.substring(backName.indexOf('/') + 1));
                BufferedImage front = texture(frontName.substring(frontName.indexOf('/') + 1));
                for (int x = 2; x < 14; x++) {
                    for (int y = 12; y < 16; y++) {
                        int c = back.getRGB(x, y);
                        check(helper, y < 14 || c == front.getRGB(x, y), name + ": its back's foot is its front's at " + x + "," + y);
                        check(helper, ((c >> 8) & 0xFF) - ((c >> 16) & 0xFF) < 40, name + ": no gauge green over its back's foot at " + x + "," + y);
                    }
                }
            }
        }
        helper.succeed();
    }

    /**
     * A running Chunk Loader's windows glow with its caged crystal (they stayed dark while it glowed): a part of its
     * blockstate for every facing, running only, lays the crystal's glow over the front's porthole gem and the sides'
     * sight strip, a breath out from the panels at full light - every crystal pixel of the face under it glowing, and
     * nothing else but the porthole's dark glass round the gem, lit faintly (lit alone, the gem's eight pixels were a
     * plus sign in the dark); none of its brass. Its item shows it.
     */
    static void chunkLoaderGlow(GameTestHelper helper) {
        String glowModel = NookTech.MODID + ":block/chunk_loader_glow";
        JsonArray parts = DataTests.read("/assets/" + NookTech.MODID + "/blockstates/chunk_loader.json").getAsJsonArray("multipart");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int running = 0;
            int idle = 0;
            for (JsonElement e : parts) {
                JsonObject part = e.getAsJsonObject();
                JsonObject when = part.getAsJsonObject("when");
                if (part.getAsJsonObject("apply").get("model").getAsString().equals(glowModel)
                        && when.get("facing").getAsString().equals(facing.getSerializedName())) {
                    running += when.get("running").getAsString().equals("true") ? 1 : 0;
                    idle += when.get("running").getAsString().equals("true") ? 0 : 1;
                }
            }
            check(helper, running == 1 && idle == 0, "facing " + facing + ", the windows glow only while it runs: " + running + ", " + idle);
        }
        JsonObject glow = DataTests.read("/assets/" + NookTech.MODID + "/models/block/chunk_loader_glow.json");
        BufferedImage sheet = texture("chunk_loader_glow");
        List<String> windows = new ArrayList<>();
        for (JsonElement e : glow.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            check(helper, el.get("light_emission").getAsInt() == 15, "the windows glow at full light");
            JsonObject faces = el.getAsJsonObject("faces");
            check(helper, faces.size() == 1, "one window a quad");
            String side = faces.keySet().iterator().next();
            windows.add(side);
            int axis = axis(side);
            double plane = at(el, "from", axis);
            check(helper, plane == at(el, "to", axis) && Math.abs(plane - (outward(side) > 0 ? 15.05 : 0.95)) < 1.0E-6,
                    side + ": a breath out from the panel: " + plane);
            // the west side's strip is drawn six columns over (its texture runs the other way along); both in the back half
            BufferedImage under = texture(side.equals("south") ? "chunk_loader_front" : side.equals("west") ? "chunk_loader_side_west" : "chunk_loader_side");
            int shift = side.equals("west") ? -6 : 0;
            if (!side.equals("south")) {
                check(helper, at(el, "to", 2) <= 8, side + ": its strip glows in the back half: z " + at(el, "from", 2) + ".." + at(el, "to", 2));
            }
            JsonArray uv = faces.getAsJsonObject(side).getAsJsonArray("uv");
            int lit = 0;
            for (int y = uv.get(1).getAsInt(); y < uv.get(3).getAsInt(); y++) {
                for (int x = uv.get(0).getAsInt(); x < uv.get(2).getAsInt(); x++) {
                    int c = under.getRGB(x + shift, y);
                    boolean crystal = (c & 0xFF) > ((c >> 16) & 0xFF) && ((c >> 8) & 0xFF) - ((c >> 16) & 0xFF) > 20;
                    int g = sheet.getRGB(x, y);
                    boolean glows = (g >>> 24) > 0;
                    boolean faintGlass = !crystal && luma(c) < 40 && luma(g) < 70;
                    check(helper, crystal ? glows : !glows || faintGlass,
                            side + ": " + (glows ? "glow off the crystal and its glass" : "a crystal pixel not glowing") + " at " + x + "," + y);
                    lit += glows && crystal ? 1 : 0;
                }
            }
            check(helper, lit >= 6, side + ": the crystal's pixels glow: " + lit);
        }
        check(helper, windows.size() == 3 && windows.containsAll(List.of("south", "east", "west")), "the porthole and both strips: " + windows);
        check(helper, element(DataTests.read("/assets/" + NookTech.MODID + "/models/block/chunk_loader_item.json"), "crystal's glow") != null,
                "its item shows its windows glowing with its crystal");
        helper.succeed();
    }

    /**
     * A Utility Pole's crossarm braces are galvanised steel straps, half a pixel in the arm's plane and a pixel across
     * it, so seen with the arm end on - walking along a line - each shows its broad face as grey steel lit along an
     * edge (a half-pixel rod of the darkest machine steel read there as a black scratch on the timber); its narrow faces
     * grey too.
     */
    static void braces(GameTestHelper helper) {
        JsonObject arm = DataTests.read("/assets/" + NookTech.MODID + "/models/block/utility_pole_arm.json");
        check(helper, arm.getAsJsonObject("textures").get("brace").getAsString().equals(NookTech.MODID + ":block/utility_pole_brace"),
                "the braces in their own steel");
        BufferedImage steel = texture("utility_pole_brace");
        int straps = 0;
        for (JsonElement e : arm.getAsJsonArray("elements")) {
            JsonObject brace = e.getAsJsonObject();
            if (!brace.get("name").getAsString().equals("brace")) {
                continue;
            }
            straps++;
            check(helper, at(brace, "to", 0) - at(brace, "from", 0) == 0.5 && at(brace, "to", 2) - at(brace, "from", 2) == 1,
                    "a brace half a pixel in the arm's plane, a pixel across it");
            for (var face : brace.getAsJsonObject("faces").entrySet()) {
                JsonArray uv = face.getValue().getAsJsonObject().getAsJsonArray("uv");
                List<Integer> shades = new ArrayList<>();
                for (double u = uv.get(0).getAsDouble() + 0.25; u < uv.get(2).getAsDouble(); u += 0.5) {
                    int c = steel.getRGB((int) u, (int) uv.get(1).getAsDouble());
                    check(helper, luma(c) >= 100, "the brace's " + face.getKey() + " face grey steel, not near-black: " + Integer.toHexString(c));
                    if (!shades.contains(c)) {
                        shades.add(c);
                    }
                }
                boolean broad = face.getKey().equals("east") || face.getKey().equals("west");
                check(helper, !broad || (uv.get(2).getAsDouble() - uv.get(0).getAsDouble() == 1 && shades.size() == 2),
                        "its broad face a pixel of steel at a pixel a texel, lit along an edge: " + uv);
            }
        }
        check(helper, straps == 2, "a brace each side: " + straps);
        helper.succeed();
    }

    /** The axis a face looks along: 0 x, 1 y, 2 z. */
    private static int axis(String face) {
        return switch (face) {
            case "east", "west" -> 0;
            case "up", "down" -> 1;
            default -> 2;
        };
    }

    /** Whether a face looks along its axis (1) or against it (-1). */
    private static int outward(String face) {
        return face.equals("east") || face.equals("up") || face.equals("south") ? 1 : -1;
    }

    /**
     * The (u, v) the game draws at point {@code p} of the face {@code side} of the box f..t: the face's corners in the
     * game's order for its side (FaceInfo), each dealt a corner of its uv shifted round by its rotation (BlockFaceUV),
     * the point taken between them.
     */
    private static double[] uvAt(String side, JsonObject face, double[] f, double[] t, double[] p) {
        double[][] v = switch (side) {
            case "up" -> new double[][] {{f[0], t[1], f[2]}, {f[0], t[1], t[2]}, {t[0], t[1], t[2]}, {t[0], t[1], f[2]}};
            case "down" -> new double[][] {{f[0], f[1], t[2]}, {f[0], f[1], f[2]}, {t[0], f[1], f[2]}, {t[0], f[1], t[2]}};
            case "north" -> new double[][] {{t[0], t[1], f[2]}, {t[0], f[1], f[2]}, {f[0], f[1], f[2]}, {f[0], t[1], f[2]}};
            case "south" -> new double[][] {{f[0], t[1], t[2]}, {f[0], f[1], t[2]}, {t[0], f[1], t[2]}, {t[0], t[1], t[2]}};
            case "west" -> new double[][] {{f[0], t[1], f[2]}, {f[0], f[1], f[2]}, {f[0], f[1], t[2]}, {f[0], t[1], t[2]}};
            default -> new double[][] {{t[0], t[1], t[2]}, {t[0], f[1], t[2]}, {t[0], f[1], f[2]}, {t[0], t[1], f[2]}};
        };
        JsonArray uv = face.getAsJsonArray("uv");
        double u0 = uv.get(0).getAsDouble(), v0 = uv.get(1).getAsDouble(), u1 = uv.get(2).getAsDouble(), v1 = uv.get(3).getAsDouble();
        double[][] corner = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
        int shift = face.has("rotation") ? face.get("rotation").getAsInt() / 90 : 0;
        double[][] at = new double[4][];
        for (int i = 0; i < 4; i++) {
            at[i] = corner[(i + shift) % 4];
        }
        double a = 0, b = 0, aa = 0, bb = 0;
        for (int k = 0; k < 3; k++) {
            a += (p[k] - v[0][k]) * (v[3][k] - v[0][k]);
            aa += (v[3][k] - v[0][k]) * (v[3][k] - v[0][k]);
            b += (p[k] - v[0][k]) * (v[1][k] - v[0][k]);
            bb += (v[1][k] - v[0][k]) * (v[1][k] - v[0][k]);
        }
        a /= aa;
        b /= bb;
        return new double[] {at[0][0] + a * (at[3][0] - at[0][0]) + b * (at[1][0] - at[0][0]),
                at[0][1] + a * (at[3][1] - at[0][1]) + b * (at[1][1] - at[0][1])};
    }

    /** The texel of a 16-pixel texture under (u, v). */
    private static int texel(BufferedImage image, double[] uv) {
        return image.getRGB(Math.min(15, (int) Math.floor(uv[0])), Math.min(15, (int) Math.floor(uv[1])));
    }

    /** One of the mod's block textures, or null. */
    private static BufferedImage texture(String name) {
        try (InputStream in = BlockTests.class.getResourceAsStream("/assets/" + NookTech.MODID + "/textures/block/" + name + ".png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    /** A pixel's lightness, 0..255, as the eye weighs red, green and blue. */
    private static double luma(int argb) {
        return 0.3 * ((argb >> 16) & 0xFF) + 0.59 * ((argb >> 8) & 0xFF) + 0.11 * (argb & 0xFF);
    }

    /** The first of {@code model}'s elements named {@code name}, or null. */
    private static JsonObject element(JsonObject model, String name) {
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject element = e.getAsJsonObject();
            if (element.has("name") && element.get("name").getAsString().equals(name)) {
                return element;
            }
        }
        return null;
    }

    /** An element's {@code corner} ("from" or "to") along {@code axis}, in pixels. */
    private static double at(JsonObject element, String corner, int axis) {
        return element.getAsJsonArray(corner).get(axis).getAsDouble();
    }

    /** Whether a point, in pixels, is in the shape. */
    private static boolean inside(VoxelShape shape, double x, double y, double z) {
        return shape.toAabbs().stream().anyMatch(box -> box.contains(x / 16, y / 16, z / 16));
    }

    /**
     * Every block of the add-on's with block entities gives one in each of its states (Nookworks' rule of 2026-12-09, its
     * 2f930516): world generation sets a placeholder at every such block, and the chunk then asks the block for its
     * entity, logging a warning where it gives none - a structure that sets a two-block block's upper half did. The
     * Zipline Anchor's and Ropeway Station's upper parts and the Large Battery's upper half gave none until 2026-12-10;
     * they give UpperPartBlockEntity now.
     */
    static void blockEntityInEveryState(GameTestHelper helper) {
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (net.minecraft.world.level.block.Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
            if (!dev.nooktech.NookTech.MODID.equals(id.getNamespace()) || !(block instanceof net.minecraft.world.level.block.EntityBlock entityBlock)) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                try {
                    if (entityBlock.newBlockEntity(BlockPos.ZERO, state) == null) {
                        missing.add(state.toString());
                        break;
                    }
                } catch (RuntimeException e) {
                    missing.add(state + " (" + e + ")");
                    break;
                }
            }
        }
        check(helper, missing.isEmpty(), "no block entity for " + missing);
        helper.succeed();
    }

    private BlockTests() {}
}
