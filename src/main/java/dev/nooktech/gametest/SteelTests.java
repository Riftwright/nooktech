package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.TecNetwork;
import dev.nooktech.advancement.TecStats;
import dev.nooktech.deco.CatwalkBlock;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.ConverterBlockEntity;
import dev.nooktech.steel.DesulfurizerBlockEntity;
import dev.nooktech.steel.FurnaceGuide;
import dev.nooktech.steel.FurnaceWorks;
import dev.nooktech.steel.SinterMachineBlockEntity;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.experience.Move;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** The steelworks (dev.nooktech.steel), the Tar Still (dev.nooktech.tar) and the steel decoration (dev.nooktech.deco). */
final class SteelTests {
    static void register() {
        test("structure_a_coke_oven_bakes_coal_into_coke_tar_and_sulfur", 600, SteelTests::cokeOven);
        test("structure_a_coke_ovens_bricks_take_coal_and_give_tar", 100, SteelTests::cokeOvenBricks);
        test("structure_a_blast_furnace_smelts_raw_iron_with_coke_and_flux", 600, SteelTests::blastFurnaceOre);
        test("structure_a_blast_furnace_smelts_sinter_without_flux", 400, SteelTests::blastFurnaceSinter);
        test("structure_a_blast_furnace_broken_keeps_what_its_lump_still_serves", SteelTests::blastFurnaceKeepsFlux);
        test("structure_a_built_blast_furnace_stands_its_works_and_nothing_falls_into_its_shaft", 200, SteelTests::blastFurnaceWorks);
        test("structure_a_built_coke_oven_stands_its_standpipe", 100, SteelTests::cokeOvenWorks);
        test("structure_a_broken_brick_stops_a_furnace", 100, SteelTests::brokenBrick);
        test("the_sinter_machine_bakes_iron_dust_and_limestone_into_sinter", 400, SteelTests::sinter);
        test("the_converter_blows_pig_iron_into_steel", 600, SteelTests::converter);
        test("the_arc_furnace_melts_scrap_with_a_graphite_electrode", 400, SteelTests::arcFurnace);
        test("the_arc_furnace_hides_its_electrodes_under_a_loading_arm", SteelTests::arcRig);
        test("the_arc_furnace_glows_while_it_runs_and_its_icon_fits_its_slot", SteelTests::arcGlow);
        test("the_arc_furnaces_heat_climbs_its_electrodes_unevenly_and_goes_round_them", SteelTests::arcHeat);
        test("a_coke_oven_bakes_a_block_of_coal_as_nine_coal", 200, SteelTests::cokeOvenBlock);
        test("a_blast_furnace_smelts_a_block_of_raw_iron_as_nine", 200, SteelTests::blastFurnaceBlock);
        test("the_arc_furnace_melts_two_scrap_a_steel_and_waits_for_the_second", 200, SteelTests::arcShort);
        test("a_desulfurizer_scrubs_coal_and_not_charcoal", SteelTests::desulfurizer);
        test("a_desulfurizer_shows_one_gauge_from_any_corner_in_shaded_brass", SteelTests::desulfurizerLook);
        test("the_tar_still_distils_coal_tar_under_its_tower", 400, SteelTests::tarStill);
        test("a_copper_pipe_carries_coal_tar", SteelTests::pipeCarriesTar);
        test("the_tar_still_takes_tar_by_the_bottle_and_a_click_draws_nothing", SteelTests::stillBottles);
        test("the_tar_stills_bottles_can_be_set_down_in_their_colours", SteelTests::bottlesSetDown);
        test("a_cut_flower_in_a_set_down_bottle_of_tar_creosote_or_benzene_is_a_twig_at_once", SteelTests::bottlesSpoilFlowers);
        test("a_catwalk_rails_its_open_sides_only", SteelTests::catwalk);
        test("a_catwalk_is_bare_steel_capped_in_brass_and_stands_in_a_frame", SteelTests::catwalkLook);
        test("a_steel_ingot_is_gunmetal_with_mill_streaks_not_a_bright_bar", SteelTests::steelIngot);
        test("an_h_beam_lies_along_the_face_it_is_set_against", SteelTests::hBeam);
        test("h_beams_meeting_show_their_joints", SteelTests::hBeamJoints);
        test("the_tar_still_never_sends_creosote_down_its_tar_line", 600, SteelTests::stillTarLine);
        test("the_tar_still_marks_a_tar_inlet_only_where_tar_really_came_in", SteelTests::stillInlets);
        test("the_tar_still_waits_for_a_whole_batch_and_says_so", SteelTests::stillShort);
        test("the_tar_stills_front_has_a_thermometer_not_a_dial", SteelTests::stillFront);
        test("a_desulfurizer_runs_while_its_generator_burns_coal", 200, SteelTests::desulfurizerRuns);
        test("blast_furnace_charged_through_its_throat", 200, SteelTests::blastFurnaceThroat);
        test("blast_furnace_icon_runs_its_iron_down_the_whole_runner", SteelTests::blastFurnaceRunner);
        test("blast_furnace_reads_what_its_lump_still_serves", SteelTests::blastFurnaceLumpLine);
        test("structure_an_unbuilt_furnace_shows_every_brick_it_wants_at_once", SteelTests::guide);
        test("structure_a_furnaces_guide_stays_while_it_is_being_built", SteelTests::guideStays);
        test("structure_a_built_blast_furnace_wants_nothing_its_works_in_its_shaft", 200, SteelTests::guideOver);
        test("structure_two_furnaces_side_by_side_know_each_others_bricks", 100, SteelTests::sideBySide);
        test("the_sinter_machine_waits_for_a_whole_batch_and_says_so", SteelTests::sinterShort);
        test("the_arc_furnaces_arms_meet_their_clamps_face_to_face", SteelTests::arcArms);
        test("the_converter_is_heard_and_seen_finishing_each_blow", 400, SteelTests::converterFinishes);
        test("the_arc_furnace_at_x16_is_heard_finishing_but_never_chatters", 200, SteelTests::arcFinishes);
        test("structure_a_blast_furnace_is_heard_and_seen_tapping_its_pig_iron", 400, SteelTests::blastFurnaceTaps);
        test("the_tar_still_boils_in_its_sight_glass_while_it_runs", SteelTests::stillBoils);
        test("the_converter_blows_steel_faster_with_a_gear", 160, SteelTests::converterGear);
        test("the_power_setting_speeds_the_sinter_machine_arc_furnace_and_tar_still", 60, SteelTests::powerSetting);
        test("structure_a_furnaces_works_keep_out_of_a_claim_and_off_whoever_stands_there", SteelTests::worksMakeWay);
        test("structure_a_coke_oven_has_a_work_sound_of_its_own_and_a_blast_furnace_roars", SteelTests::furnaceSounds);
        test("structure_a_furnace_thuds_once_built_and_once_broken_and_never_when_loaded", 300, SteelTests::furnaceThuds);
        test("the_tar_still_rings_once_its_tower_tops_out_and_not_set_under_one", 100, SteelTests::stillTopsOut);
        test("structure_an_unbuilt_furnace_says_its_shape_under_where_it_falls_short", SteelTests::saysShape);
        test("structure_a_furnaces_bricks_are_reckoned_from_its_door_as_their_list_says", SteelTests::bricksReckoned);
        test("structure_a_bricks_furnace_is_remembered_only_while_it_holds", 300, SteelTests::bricksRemembered);
    }

    /**
     * Not built, a brick furnace's status says on hover what it is to be under where it falls short (TecStatus#unbuilt):
     * the Coke Oven's cube, the Blast Furnace's hearth and shaft, each a line of its own and written in every language -
     * a place alone left a player without JEI, which is optional, guessing at the rest of the shape.
     */
    static void saysShape(GameTestHelper helper) {
        List<JsonObject> languages = new ArrayList<>();
        for (String code : DataTests.LANGUAGES) {
            languages.add(DataTests.read("/assets/nooktech/lang/" + code + ".json"));
        }
        Map<BrickStructure, TecLayout> layouts = Map.of(BrickStructure.COKE_OVEN, TecLayout.COKE_OVEN, BrickStructure.BLAST_FURNACE, TecLayout.BLAST_FURNACE);
        int x = 1;
        for (BrickStructure structure : List.of(BrickStructure.COKE_OVEN, BrickStructure.BLAST_FURNACE)) {
            BlockPos pos = new BlockPos(x, 1, 1);
            x += 3;
            build(helper, structure, pos, structure == BrickStructure.COKE_OVEN ? TecBlocks.COKE_OVEN.get() : TecBlocks.BLAST_FURNACE.get());
            BlockPos at = helper.absolutePos(pos);
            helper.getLevel().setBlockAndUpdate(structure.bricks(at, Direction.NORTH).getLast(), Blocks.AIR.defaultBlockState());
            Component line = TecStatus.unbuilt(helper.getLevel(), at, layouts.get(structure));
            String shape = TecStatus.shapeKey(structure);
            check(helper, line != null && line.getContents() instanceof TranslatableContents where
                    && where.getKey().equals("gui.nooktech.status.not_formed.detail.brick"), structure + ": where it falls short first: " + line);
            List<Component> after = line.getSiblings();
            check(helper, after.size() == 2 && after.get(0).getString().equals("\n") && after.get(1).getContents() instanceof TranslatableContents said
                    && said.getKey().equals(shape), structure + ": its shape on a line of its own under that: " + after);
            check(helper, languages.stream().allMatch(lang -> lang != null && lang.has(shape)), structure + ": its shape in all eight languages");
        }
        helper.succeed();
    }

    /**
     * Built and working, the Coke Oven - sealed, baking on its own gas - has a quieter sound of its own, and the Blast
     * Furnace roars with its blast; neither is heard while not built, or idle.
     */
    static void furnaceSounds(GameTestHelper helper) {
        for (BrickFurnaceBlock furnace : List.of(TecBlocks.COKE_OVEN.get(), TecBlocks.BLAST_FURNACE.get())) {
            BlockState working = furnace.defaultBlockState().setValue(BrickFurnaceBlock.FORMED, true).setValue(MachineBlockEntity.RUNNING, true);
            SoundEvent sound = furnace == TecBlocks.COKE_OVEN.get() ? TecSounds.COKE_OVEN_RUN.get() : TecSounds.FURNACE_ROAR.get();
            check(helper, furnace.workSound(working) == sound, furnace + " heard working as " + sound.location() + ": " + furnace.workSound(working));
            check(helper, furnace.workSound(working.setValue(BrickFurnaceBlock.FORMED, false)) == null
                    && furnace.workSound(working.setValue(MachineBlockEntity.RUNNING, false)) == null, furnace + " silent not built, or idle");
        }
        helper.succeed();
    }

    /**
     * A Coke Oven built while loaded is heard once (formedAt, with its smoke), not at each look it takes at its brickwork; a
     * brick taken out, heard once falling short (unformedAt); laid again, heard built again. Saved and loaded built, as a
     * world opened finds it, it says nothing: what it was is saved.
     */
    static void furnaceThuds(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        check(helper, oven.formedAt() == -1 && oven.unformedAt() == -1, "nothing heard before its first look");
        BlockPos brick = helper.absolutePos(FRONT).east();
        int looks = 2 * CokeOvenBlockEntity.CHECK_EVERY + 5;
        long[] heard = new long[1];
        CokeOvenBlockEntity[] loaded = new CokeOvenBlockEntity[1];
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    check(helper, oven.formed() && oven.formedAt() >= 0 && oven.unformedAt() == -1, "built and heard so: " + oven.formedAt());
                    heard[0] = oven.formedAt();
                })
                .thenExecuteAfter(looks, () -> {
                    check(helper, oven.formedAt() == heard[0], "heard built once, not at each look: " + oven.formedAt());
                    helper.getLevel().setBlockAndUpdate(brick, Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(() -> check(helper, !oven.formed(), "a brick out"))
                .thenExecute(() -> {
                    check(helper, oven.unformedAt() >= 0 && oven.formedAt() == heard[0], "heard falling short: " + oven.unformedAt());
                    heard[0] = oven.unformedAt();
                })
                .thenExecuteAfter(looks, () -> {
                    check(helper, oven.unformedAt() == heard[0], "heard falling short once: " + oven.unformedAt());
                    helper.getLevel().setBlockAndUpdate(brick, Blocks.NETHER_BRICKS.defaultBlockState());
                })
                .thenWaitUntil(() -> check(helper, oven.formed(), "laid again"))
                .thenExecute(() -> {
                    check(helper, oven.formedAt() > heard[0], "heard built again: " + oven.formedAt());
                    loaded[0] = SaveTests.reload(helper, FRONT, CokeOvenBlockEntity.class);
                })
                .thenExecuteAfter(looks, () -> check(helper, loaded[0].formed() && loaded[0].formedAt() == -1 && loaded[0].unformedAt() == -1,
                        "loaded built, it says nothing: " + loaded[0].formedAt() + ", " + loaded[0].unformedAt()))
                .thenSucceed();
    }

    /**
     * Its Condenser set last on its two columns, the Tar Still's tower is heard topping out once (toppedAt), not at each
     * tick it stands; a still set under a tower already standing - as a world opened finds one - says nothing.
     */
    static void stillTopsOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        BlockPos under = new BlockPos(4, 1, 1);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        // the other tower stands first, on a stone the still takes the place of
        helper.setBlock(under, Blocks.STONE);
        for (int i = 1; i <= TarStillBlockEntity.COLUMNS; i++) {
            helper.setBlock(pos.above(i), ModBlocks.DISTILLATION_COLUMN.get());
            helper.setBlock(under.above(i), ModBlocks.DISTILLATION_COLUMN.get());
        }
        helper.setBlock(under.above(TarStillBlockEntity.COLUMNS + 1), ModBlocks.CONDENSER.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        long[] heard = new long[1];
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    check(helper, still.toppedAt() == -1, "nothing heard while its tower is short");
                    helper.setBlock(pos.above(TarStillBlockEntity.COLUMNS + 1), ModBlocks.CONDENSER.get());
                    helper.setBlock(under, TecBlocks.TAR_STILL.get());
                })
                .thenExecuteAfter(3, () -> {
                    check(helper, still.toppedAt() >= 0, "its tower heard topping out");
                    heard[0] = still.toppedAt();
                })
                .thenExecuteAfter(20, () -> {
                    check(helper, still.toppedAt() == heard[0], "heard once: " + still.toppedAt());
                    TarStillBlockEntity late = helper.getBlockEntity(under, TarStillBlockEntity.class);
                    check(helper, late.machineStatus() != TecStatus.NOT_FORMED && late.toppedAt() == -1,
                            "a still set under a standing tower works it and says nothing: " + late.machineStatus() + ", " + late.toppedAt());
                })
                .thenSucceed();
    }

    /** Builds {@code structure} of Nether Bricks round a controller {@code block} at {@code controller}, facing north. */
    static void build(GameTestHelper helper, BrickStructure structure, BlockPos controller, Block block) {
        BlockPos at = helper.absolutePos(controller);
        Direction front = Direction.NORTH;
        for (BlockPos brick : structure.bricks(at, front)) {
            helper.getLevel().setBlockAndUpdate(brick, Blocks.NETHER_BRICKS.defaultBlockState());
        }
        for (BlockPos hollow : structure.inside(at, front)) {
            helper.getLevel().setBlockAndUpdate(hollow, Blocks.AIR.defaultBlockState());
        }
        helper.setBlock(controller, block.defaultBlockState().setValue(TecMachineBlock.FACING, front));
    }

    static final BlockPos FRONT = new BlockPos(3, 1, 1);

    /**
     * Two coal in a built Coke Oven, seven already baked since its last sulfur: two coke and 200 mB of tar, and the eighth
     * coal's sulfur dust; its door shows it built. Nothing burnt besides: no power in it at all.
     */
    static void cokeOven(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        oven.primeBaked(CokeOvenBlockEntity.COAL_PER_SULFUR - 1);
        oven.setItem(CokeOvenBlockEntity.INPUT, new ItemStack(Items.COAL, 2));
        helper.succeedWhen(() -> {
            check(helper, oven.formed() && helper.getBlockState(FRONT).getValue(BrickFurnaceBlock.FORMED), "built whole, and shown so");
            check(helper, oven.getItem(CokeOvenBlockEntity.COKE).getCount() == 2, "two coke: " + oven.getItem(CokeOvenBlockEntity.COKE));
            check(helper, oven.tarStored() == 2 * CokeOvenBlockEntity.TAR_PER_COAL, "200 mB of tar: " + oven.tarStored());
            check(helper, oven.getItem(CokeOvenBlockEntity.SULFUR).is(ModItems.SULFUR_DUST.get())
                    && oven.getItem(CokeOvenBlockEntity.SULFUR).getCount() == 1, "a sulfur dust for the eighth coal");
        });
    }

    /**
     * A block of coal in a built Coke Oven, nothing baked since its last sulfur (the user, 2026-10-31: a coal block should go
     * in): it takes it, bakes it for nine coals' time and gives nine coke, 900 mB of tar and the eighth coal's sulfur dust.
     */
    static void cokeOvenBlock(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        check(helper, oven.canPlaceItem(CokeOvenBlockEntity.INPUT, new ItemStack(Items.COAL_BLOCK)), "it takes a block of coal");
        oven.setItem(CokeOvenBlockEntity.INPUT, new ItemStack(Items.COAL_BLOCK));
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    check(helper, oven.guiProgressMax() == 9 * CokeOvenBlockEntity.job(), "nine coals' time: " + oven.guiProgressMax());
                    oven.primeProgress(9 * CokeOvenBlockEntity.job() - 10);
                })
                .thenWaitUntil(() -> check(helper, oven.getItem(CokeOvenBlockEntity.COKE).getCount() == 9, "nine coke: " + oven.getItem(CokeOvenBlockEntity.COKE)))
                .thenExecute(() -> {
                    check(helper, oven.getItem(CokeOvenBlockEntity.INPUT).isEmpty(), "the block used");
                    check(helper, oven.tarStored() == 9 * CokeOvenBlockEntity.TAR_PER_COAL, "900 mB of tar: " + oven.tarStored());
                    check(helper, oven.getItem(CokeOvenBlockEntity.SULFUR).getCount() == 1, "the eighth coal's sulfur: " + oven.getItem(CokeOvenBlockEntity.SULFUR));
                })
                .thenSucceed();
    }

    /**
     * A block of raw iron in a built Blast Furnace (the user, 2026-11-01, as the Coke Oven takes a block of coal): it takes
     * it as nine charges in one go. With five coke it waits for nine and says so; with nine coke and one lump (eight
     * charges' flux) it still waits; with a second lump it smelts it for nine charges' time into nine pig iron and four
     * slag, the nine coke gone, both lumps taken and the second serving seven more. Its status line - in every language -
     * and its JEI page say so.
     */
    static void blastFurnaceBlock(GameTestHelper helper) {
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        check(helper, furnace.canPlaceItem(BlastFurnaceBlockEntity.ORE, new ItemStack(Items.RAW_IRON_BLOCK)), "it takes a block of raw iron");
        furnace.setItem(BlastFurnaceBlockEntity.ORE, new ItemStack(Items.RAW_IRON_BLOCK));
        furnace.setItem(BlastFurnaceBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 5));
        furnace.setItem(BlastFurnaceBlockEntity.FLUX, new ItemStack(TecItems.LIMESTONE_LUMP.get()));
        int nine = 9 * Math.max(1, dev.nookworks.machine.MachineTuning.time(BlastFurnaceBlockEntity.TICKS_RAW));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, furnace.formed(), "built"))
                .thenExecuteAfter(2, () -> {
                    check(helper, furnace.machineStatus() == TecStatus.MISSING_INGREDIENTS, "five coke for nine charges: waits: " + furnace.machineStatus());
                    check(helper, furnace.guiProgressMax() == nine, "nine charges' time: " + furnace.guiProgressMax());
                    furnace.setItem(BlastFurnaceBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 9));
                })
                .thenExecuteAfter(2, () -> {
                    check(helper, furnace.machineStatus() == TecStatus.MISSING_INGREDIENTS, "a lump fluxes eight, not nine: waits: " + furnace.machineStatus());
                    check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).isEmpty() && furnace.guiProgress() == 0, "nothing smelted meanwhile");
                    furnace.setItem(BlastFurnaceBlockEntity.FLUX, new ItemStack(TecItems.LIMESTONE_LUMP.get(), 2));
                })
                .thenExecuteAfter(2, () -> {
                    check(helper, furnace.machineStatus() == TecStatus.RUNNING, "all nine charges' coke and flux in: smelting: " + furnace.machineStatus());
                    furnace.primeProgress(nine - 10);
                })
                .thenWaitUntil(() -> check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).getCount() == 9,
                        "nine pig iron: " + furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON)))
                .thenExecute(() -> {
                    check(helper, furnace.getItem(BlastFurnaceBlockEntity.ORE).isEmpty(), "the block used");
                    check(helper, furnace.getItem(BlastFurnaceBlockEntity.COKE).isEmpty(), "a coke a charge, nine: " + furnace.getItem(BlastFurnaceBlockEntity.COKE));
                    check(helper, furnace.getItem(BlastFurnaceBlockEntity.FLUX).isEmpty() && furnace.fluxLeft() == 2 * BlastFurnaceBlockEntity.CHARGES_PER_LUMP - 9,
                            "both lumps taken, the second serving seven more: " + furnace.getItem(BlastFurnaceBlockEntity.FLUX) + ", " + furnace.fluxLeft());
                    check(helper, furnace.getItem(BlastFurnaceBlockEntity.SLAG).getCount() == 9 / BlastFurnaceBlockEntity.PIG_PER_SLAG,
                            "a slag every second pig iron, four of nine: " + furnace.getItem(BlastFurnaceBlockEntity.SLAG));
                    check(helper, furnace.tappedAt() >= 0, "its iron heard and seen run out");
                    String key = "gui.nooktech.status.blast_furnace.missing_ingredients.detail";
                    for (String code : DataTests.LANGUAGES) {
                        check(helper, DataTests.read("/assets/nooktech/lang/" + code + ".json").has(key), "its line in " + code);
                    }
                    if (TecGameTests.jei()) {
                        var block = dev.nooktech.compat.jei.ProcessCategory.blastFurnace().stream()
                                .filter(r -> r.inputs().get(0).stream().anyMatch(s -> s.is(Items.RAW_IRON_BLOCK))).findFirst().orElse(null);
                        check(helper, block != null && block.outputs().get(0).is(TecItems.PIG_IRON.get()) && block.outputs().get(0).getCount() == 9
                                && block.inputs().get(1).stream().allMatch(s -> s.getCount() == 9) && block.ticks() == 9 * BlastFurnaceBlockEntity.TICKS_RAW,
                                "its JEI page shows the block as nine charges: " + block);
                    }
                })
                .thenSucceed();
    }

    /** The works blocks standing in a box of the arena, by where they are. */
    private static java.util.List<BlockPos> works(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1) {
        java.util.List<BlockPos> found = new java.util.ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            if (helper.getBlockState(pos).is(TecBlocks.FURNACE_WORKS.get())) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    /**
     * A Blast Furnace built (the user, 2026-10-31: one could fall into its shaft, and walk through its white pipes): its
     * throat stands filled to its charge's top, four pixels under the roof, and its pipes over the back of its roof and down
     * its back stand as works; a pig set over its throat stays on the charge; a brick taken out, they are gone.
     */
    static void blastFurnaceWorks(GameTestHelper helper) {
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        BlockPos throat = new BlockPos(3, 4, 2);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, furnace.formed() && helper.getBlockState(throat).is(TecBlocks.FURNACE_WORKS.get()),
                        "built, its throat stands filled"))
                .thenExecute(() -> {
                    double top = helper.getBlockState(throat).getCollisionShape(helper.getLevel(), helper.absolutePos(throat)).max(Direction.Axis.Y);
                    check(helper, Math.abs(top - 12 / 16.0) < 1e-6, "to its charge's top: " + top);
                    java.util.List<BlockPos> roof = works(helper, 2, 5, 3, 4, 6, 3);
                    java.util.List<BlockPos> back = works(helper, 2, 2, 4, 4, 5, 4);
                    check(helper, roof.size() >= 3 && back.size() >= 3, "its pipes stand over its roof's back and down its back: " + roof + " " + back);
                    var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new net.minecraft.world.phys.Vec3(3.5, 5.6, 2.5));
                    helper.runAfterDelay(30, () -> check(helper, pig.getY() >= helper.absolutePos(throat).getY() + 0.74,
                            "a pig over its throat stays on the charge: y " + (pig.getY() - helper.absolutePos(throat).getY())));
                })
                .thenExecuteAfter(40, () -> helper.setBlock(new BlockPos(2, 2, 1), Blocks.AIR))
                .thenWaitUntil(() -> check(helper, !furnace.formed() && works(helper, 1, 1, 0, 5, 7, 5).isEmpty(),
                        "a brick out, its works are gone: " + works(helper, 1, 1, 0, 5, 7, 5)))
                .thenSucceed();
    }

    /** A Coke Oven built stands its standpipe over its roof's back, and its gooseneck down its back. */
    static void cokeOvenWorks(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        helper.succeedWhen(() -> {
            check(helper, oven.formed(), "built");
            check(helper, works(helper, 2, 4, 3, 4, 5, 4).size() >= 2, "its standpipe stands as works: " + works(helper, 1, 1, 0, 5, 7, 5));
        });
    }

    /** A brick of a built oven is the oven to a hopper and a pipe: coal put in at its top goes in, its tar comes out at its side. */
    static void cokeOvenBricks(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        BlockPos top = helper.absolutePos(FRONT).above(2).south();
        helper.runAfterDelay(25, () -> {
            var items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, top, Direction.UP);
            check(helper, items != null, "a brick of the built oven takes items");
            try (Transaction transaction = Transaction.openRoot()) {
                check(helper, items.insert(ItemResource.of(Items.COAL), 5, transaction) == 5, "five coal in at its top");
                transaction.commit();
            }
            check(helper, oven.getItem(CokeOvenBlockEntity.INPUT).getCount() == 5, "into the oven");
            helper.setBlock(new BlockPos(0, 1, 6), Blocks.NETHER_BRICKS);
            var lone = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(new BlockPos(0, 1, 6)), Direction.UP);
            check(helper, lone == null, "a brick in no furnace takes nothing");
            var tar = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, top.east(), Direction.EAST);
            check(helper, tar != null, "its tar is drawn at any brick");
            helper.succeed();
        });
    }

    /**
     * Two raw iron, two coke and a limestone lump in a built Blast Furnace: two pig iron and a slag, the lump serving six
     * more charges; no lump and ore, it says so.
     */
    static void blastFurnaceOre(GameTestHelper helper) {
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        furnace.setItem(BlastFurnaceBlockEntity.ORE, new ItemStack(Items.RAW_IRON, 2));
        furnace.setItem(BlastFurnaceBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 2));
        helper.runAfterDelay(30, () -> check(helper, furnace.machineStatus() == TecStatus.NO_FLUX, "ore and no flux: " + furnace.machineStatus()));
        helper.runAfterDelay(31, () -> furnace.setItem(BlastFurnaceBlockEntity.FLUX, new ItemStack(TecItems.LIMESTONE_LUMP.get())));
        helper.succeedWhen(() -> {
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).getCount() == 2, "two pig iron");
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.SLAG).getCount() == 1, "a slag");
            check(helper, furnace.fluxLeft() == BlastFurnaceBlockEntity.CHARGES_PER_LUMP - 2, "the lump serving six more");
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.COKE).isEmpty(), "a coke a charge");
        });
    }

    /**
     * What a lump already taken still serves goes with a Blast Furnace broken (its item keeps it) and is its own again
     * when it is set down: lost, up to seven-eighths of a lump went with every move.
     */
    static void blastFurnaceKeepsFlux(GameTestHelper helper) {
        ItemStack carried = new ItemStack(TecItems.BLAST_FURNACE.get());
        carried.set(dev.nooktech.registry.TecComponents.FLUX_LEFT.get(), 5);
        helper.setBlock(FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        furnace.applyComponentsFromItemStack(carried);
        check(helper, furnace.fluxLeft() == 5, "set down, the lump's five charges are its own: " + furnace.fluxLeft());
        BlockPos at = helper.absolutePos(FRONT);
        java.util.List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(helper.getLevel().getBlockState(at), helper.getLevel(), at, furnace, null, ItemStack.EMPTY);
        check(helper, drops.size() == 1 && drops.get(0).getOrDefault(dev.nooktech.registry.TecComponents.FLUX_LEFT.get(), 0) == 5,
                "broken, its item keeps them: " + drops);
        helper.succeed();
    }

    /**
     * Two sinter smelted, a hundred ticks a charge: each pig iron is heard and seen run out of the tap hole (tappedAt) on
     * the tick it comes, never without one, and nothing before the first.
     */
    static void blastFurnaceTaps(GameTestHelper helper) {
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        furnace.setItem(BlastFurnaceBlockEntity.ORE, new ItemStack(TecItems.SINTER.get(), 2));
        furnace.setItem(BlastFurnaceBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 2));
        int[] pig = {0};
        long[] last = {-1};
        List<Long> taps = new ArrayList<>();
        helper.onEachTick(() -> {
            int now = furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).getCount();
            long at = furnace.tappedAt();
            if (now > pig[0]) {
                check(helper, at >= 0 && at != last[0], "pig iron " + now + " heard as it came");
                taps.add(at);
            } else {
                check(helper, at == last[0], "a tap heard with no pig iron, at " + at);
            }
            pig[0] = now;
            last[0] = at;
        });
        helper.succeedWhen(() -> check(helper, pig[0] == 2 && taps.size() == 2, "two pig iron, each heard: " + pig[0] + ", " + taps));
    }

    /**
     * A built furnace's works stand only where they may. Not into a claim its owner could not break in: the gooseneck's
     * foot behind the Coke Oven's back wall, out of its brickwork, claimed - left air. Not round whoever stands in their
     * way: an armor stand on its roof where the standpipe rises - those cells wait, the rest stand; the stand gone, they
     * stand at the next look.
     */
    static void worksMakeWay(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        oven.setOwner(UUID.randomUUID());
        BlockPos door = helper.absolutePos(FRONT);
        Set<BlockPos> footprint = new HashSet<>();
        BrickStructure.COKE_OVEN.bricks(door, Direction.NORTH).forEach(brick -> footprint.add(brick.atY(0)));
        Map<BlockPos, VoxelShape> cells = FurnaceWorks.cells(BrickStructure.COKE_OVEN, door, Direction.NORTH);
        List<BlockPos> claimed = cells.keySet().stream().filter(c -> !footprint.contains(c.atY(0)) && c.getY() == door.getY() + 3).toList();
        check(helper, !claimed.isEmpty(), "the gooseneck's foot behind its back wall, to claim");
        Vec3 roof = BrickStructure.point(door, Direction.NORTH, 8, 48, 8);
        var stand = helper.spawn(EntityTypes.ARMOR_STAND, helper.relativeVec(roof));
        AABB standing = stand.getBoundingBox();
        Consumer<BreakBlockEvent> claim = event -> {
            if (claimed.contains(event.getPos())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            CokeOvenBlockEntity.serverTick(helper.getLevel(), door, helper.getLevel().getBlockState(door), oven);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        check(helper, oven.formed(), "built");
        List<BlockPos> waiting = new ArrayList<>();
        int stood = 0;
        for (Map.Entry<BlockPos, VoxelShape> cell : cells.entrySet()) {
            BlockPos at = cell.getKey();
            boolean works = FurnaceWorks.isWorks(helper.getLevel().getBlockState(at));
            if (claimed.contains(at)) {
                check(helper, !works, "no works set in the claim at " + at);
            } else if (cell.getValue().bounds().move(at.getX(), at.getY(), at.getZ()).intersects(standing)) {
                check(helper, !works, "no works set round the stand at " + at);
                waiting.add(at);
            } else {
                check(helper, works, "works set clear of the claim and the stand at " + at);
                stood++;
            }
        }
        check(helper, !waiting.isEmpty() && stood > 0, "some works waiting on the stand, the rest stood: " + waiting.size() + ", " + stood);
        stand.discard();
        oven.checkSoon();
        CokeOvenBlockEntity.serverTick(helper.getLevel(), door, helper.getLevel().getBlockState(door), oven);
        for (BlockPos at : waiting) {
            check(helper, FurnaceWorks.isWorks(helper.getLevel().getBlockState(at)), "the stand gone, its works stand at " + at);
        }
        helper.succeed();
    }

    /** Sinter needs no lump, and smelts in half the time. */
    static void blastFurnaceSinter(GameTestHelper helper) {
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        furnace.setItem(BlastFurnaceBlockEntity.ORE, new ItemStack(TecItems.SINTER.get(), 2));
        furnace.setItem(BlastFurnaceBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 2));
        helper.succeedWhen(() -> check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).getCount() == 2, "two pig iron of sinter"));
    }

    /** A brick of a built furnace taken away: it says it is not built, and its door goes dark. */
    static void brokenBrick(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        helper.runAfterDelay(25, () -> {
            check(helper, oven.formed(), "built");
            helper.getLevel().setBlockAndUpdate(helper.absolutePos(FRONT).east(), Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(60, () -> {
            check(helper, !oven.formed() && oven.machineStatus() == TecStatus.NOT_FORMED, "not built: " + oven.machineStatus());
            check(helper, !helper.getBlockState(FRONT).getValue(BrickFurnaceBlock.FORMED), "shown so");
            helper.succeed();
        });
    }

    /** Four iron dust and two limestone powder: four sinter, into the chest under it. */
    static void sinter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.SINTER_MACHINE.get());
        SinterMachineBlockEntity machine = helper.getBlockEntity(pos, SinterMachineBlockEntity.class);
        machine.setItem(SinterMachineBlockEntity.IRON, new ItemStack(TecItems.IRON_DUST.get(), 4));
        machine.setItem(SinterMachineBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_POWDER.get(), 2));
        helper.onEachTick(() -> machine.energy().set(SinterMachineBlockEntity.CAPACITY));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, TecItems.SINTER.get()) == 4, "four sinter");
        });
    }

    /** Five pig iron: five steel and a slag (the fourth's). */
    static void converter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.CONVERTER.get());
        ConverterBlockEntity machine = helper.getBlockEntity(pos, ConverterBlockEntity.class);
        machine.setItem(ConverterBlockEntity.INPUT, new ItemStack(TecItems.PIG_IRON.get(), 5));
        helper.onEachTick(() -> machine.energy().set(ConverterBlockEntity.CAPACITY));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, TecItems.STEEL_INGOT.get()) == 5, "five steel");
            check(helper, TecGameTests.countIn(chest, TecItems.SLAG.get()) == 1, "a slag for the fourth");
        });
    }

    /**
     * Three pig iron blown at x1, eighty ticks a steel: each blow is heard and seen done (finishedAt) on the tick its steel
     * comes, never without one, and nothing before the first.
     */
    static void converterFinishes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.CONVERTER.get());
        ConverterBlockEntity machine = helper.getBlockEntity(pos, ConverterBlockEntity.class);
        machine.setItem(ConverterBlockEntity.INPUT, new ItemStack(TecItems.PIG_IRON.get(), 3));
        check(helper, machine.finishedAt() == -1, "nothing heard before it has blown");
        int[] steel = {0};
        long[] last = {-1};
        List<Long> shows = new ArrayList<>();
        helper.onEachTick(() -> {
            machine.energy().set(ConverterBlockEntity.CAPACITY);
            int now = countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), TecItems.STEEL_INGOT.get());
            long at = machine.finishedAt();
            if (now > steel[0]) {
                check(helper, at >= 0 && at != last[0], "steel " + now + " heard as it came");
                shows.add(at);
            } else {
                check(helper, at == last[0], "a blow heard with no steel come of it, at " + at);
            }
            steel[0] = now;
            last[0] = at;
        });
        helper.succeedWhen(() -> check(helper, steel[0] == 3 && shows.size() == 3, "three blows, each heard: " + steel[0] + ", " + shows));
    }

    /**
     * The Converter's blower turns, so it takes a speed gear and not the power setting: a Diamond Sorter Gear blows it at
     * the gear's x4 for the gear's x5.6 the power, drawn whole every working tick - nothing between blows - and five pig
     * iron come out steel in a hundred ticks or so (the four hundred they take at x1 is past this test's end). The power
     * setting is nothing to it: set, it stays at x1.
     */
    static void converterGear(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.CONVERTER.get());
        ConverterBlockEntity machine = helper.getBlockEntity(pos, ConverterBlockEntity.class);
        machine.setPowerStep(4);
        check(helper, machine.powerStep() == 0, "the power setting nothing to a geared machine: " + machine.powerStep());
        machine.setItem(ConverterBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, machine.factor().speed() == 4 && machine.factor().energy() == 5.6, "the gear's factor: " + machine.factor());
        double rate = dev.nookworks.machine.MachineTuning.workEnergyExact(ConverterBlockEntity.FE_PER_TICK) * 5.6;
        check(helper, Math.abs(machine.energyPerTick() - rate) < 1.0E-9 && machine.guiEnergyRate() == (int) Math.round(rate),
                "its power the gear's times over: " + machine.energyPerTick() + " FE/t, shown " + machine.guiEnergyRate());
        machine.energy().set(ConverterBlockEntity.CAPACITY);
        machine.setItem(ConverterBlockEntity.INPUT, new ItemStack(TecItems.PIG_IRON.get(), 5));
        int cost = (int) Math.ceil(rate);
        boolean[] drew = {false};
        helper.onEachTick(() -> {
            int drawn = ConverterBlockEntity.CAPACITY - machine.energyStored();
            check(helper, drawn == 0 || drawn == cost, "a working tick draws " + cost + " FE, or nothing: " + drawn);
            drew[0] |= drawn == cost;
            machine.energy().set(ConverterBlockEntity.CAPACITY);
        });
        helper.succeedWhen(() -> {
            int steel = countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), TecItems.STEEL_INGOT.get());
            check(helper, steel == 5 && drew[0], "five steel at x4: " + steel);
        });
    }

    /**
     * The power setting on the steelworks' heat machines: at its last step (x16, clamped there however far it is set) the
     * Sinter Machine and the Arc Furnace go sixteen times as fast for its x32 the power, shown so on their screens; the Tar
     * Still's batch takes a sixteenth of its time, never under a tick; and a Sinter Machine at x16 bakes two batches in
     * a few dozen ticks (at x1 they take two hundred, past this test's end).
     */
    static void powerSetting(GameTestHelper helper) {
        BlockPos sinterAt = new BlockPos(1, 2, 1);
        helper.setBlock(sinterAt.below(), Blocks.CHEST);
        helper.setBlock(sinterAt, TecBlocks.SINTER_MACHINE.get());
        SinterMachineBlockEntity sinter = helper.getBlockEntity(sinterAt, SinterMachineBlockEntity.class);
        helper.setBlock(new BlockPos(3, 2, 1), TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity arc = helper.getBlockEntity(new BlockPos(3, 2, 1), ArcFurnaceBlockEntity.class);
        helper.setBlock(new BlockPos(5, 2, 1), TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(new BlockPos(5, 2, 1), TarStillBlockEntity.class);
        sinter.setPowerStep(99);
        arc.setPowerStep(4);
        still.setPowerStep(4);
        check(helper, sinter.powerStep() == 4, "set past its last step, the setting stays at its last: " + sinter.powerStep());
        for (var machine : List.of(sinter, arc)) {
            int fe = machine == sinter ? SinterMachineBlockEntity.FE_PER_TICK : ArcFurnaceBlockEntity.FE_PER_TICK;
            double rate = dev.nookworks.machine.MachineTuning.workEnergyExact(fe) * 32;
            check(helper, machine.factor().speed() == 16 && machine.factor().energy() == 32, "x16 for x32 the power: " + machine.factor());
            check(helper, Math.abs(machine.energyPerTick() - rate) < 1.0E-9 && machine.guiEnergyRate() == (int) Math.round(rate),
                    "its power shown x32: " + machine.guiEnergyRate());
        }
        int batch = Math.max(1, (int) Math.round(dev.nookworks.machine.MachineTuning.time(TarStillBlockEntity.TICKS) / 16.0));
        check(helper, still.job() == batch && still.powerStep() == 4, "the Tar Still's batch a sixteenth of its time: " + still.job() + " ticks");
        sinter.setItem(SinterMachineBlockEntity.IRON, new ItemStack(TecItems.IRON_DUST.get(), 4));
        sinter.setItem(SinterMachineBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_POWDER.get(), 2));
        helper.onEachTick(() -> sinter.energy().set(SinterMachineBlockEntity.CAPACITY));
        helper.succeedWhen(() -> {
            int made = countIn(helper.getBlockEntity(sinterAt.below(), ChestBlockEntity.class), TecItems.SINTER.get());
            check(helper, made == 4, "two batches of sinter at x16: " + made);
        });
    }

    /**
     * Twelve steel's scrap melted at x16, a steel every few ticks: its melts are heard and seen done, but never twice within
     * FINISH_GAP ticks - one finishing sound after another would run on into a drone.
     */
    static void arcFinishes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity machine = helper.getBlockEntity(pos, ArcFurnaceBlockEntity.class);
        machine.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(ModRecycling.SCRAP.get(), 12 * ArcFurnaceBlockEntity.SCRAP_PER_STEEL));
        machine.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        machine.setPowerStep(4);
        List<Long> shows = new ArrayList<>();
        helper.onEachTick(() -> {
            machine.energy().set(ArcFurnaceBlockEntity.CAPACITY);
            long at = machine.finishedAt();
            if (at >= 0 && (shows.isEmpty() || shows.get(shows.size() - 1) != at)) {
                shows.add(at);
            }
        });
        helper.succeedWhen(() -> {
            int steel = countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), TecItems.STEEL_INGOT.get());
            check(helper, steel == 12, "twelve steel: " + steel);
            check(helper, shows.size() >= 2 && shows.size() < steel, "heard now and then, not every melt: " + shows);
            for (int i = 1; i < shows.size(); i++) {
                check(helper, shows.get(i) - shows.get(i - 1) >= dev.nooktech.steel.SteelMachineBlockEntity.FINISH_GAP,
                        "two finishes heard too close together: " + shows);
            }
        });
    }

    /**
     * Scrap and no electrode: it waits and says so; with a graphite electrode, four scrap melt two to a steel into two steel
     * and a slag (every second steel: what is not iron goes off as slag), the scrap all gone, the electrode two points down.
     */
    static void arcFurnace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity machine = helper.getBlockEntity(pos, ArcFurnaceBlockEntity.class);
        machine.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(ModRecycling.SCRAP.get(), 2 * ArcFurnaceBlockEntity.SCRAP_PER_STEEL));
        helper.onEachTick(() -> machine.energy().set(ArcFurnaceBlockEntity.CAPACITY));
        helper.runAfterDelay(10, () -> {
            check(helper, machine.machineStatus() == TecStatus.NO_ELECTRODE, "no electrode: " + machine.machineStatus());
            machine.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, TecItems.STEEL_INGOT.get()) == 2, "two steel: " + TecGameTests.countIn(chest, TecItems.STEEL_INGOT.get()));
            check(helper, TecGameTests.countIn(chest, TecItems.SLAG.get()) == 2 / ArcFurnaceBlockEntity.STEEL_PER_SLAG,
                    "a slag for the second steel: " + TecGameTests.countIn(chest, TecItems.SLAG.get()));
            check(helper, machine.getItem(ArcFurnaceBlockEntity.INPUT).isEmpty(), "two scrap a steel, all four used: " + machine.getItem(ArcFurnaceBlockEntity.INPUT));
            check(helper, machine.getItem(ArcFurnaceBlockEntity.ELECTRODE).getDamageValue() == 2, "the electrode two points down");
        });
    }

    /**
     * Two scrap melt into a steel (the user, 2026-11-01: scrap is mixed metal, so what is not iron goes off as slag; a scrap
     * a steel made copper junk about three times the best steel ore). Nothing in, it is idle; one scrap and an electrode,
     * it waits for a second and says so, melting nothing and wearing nothing; its screen's line - in every language - and
     * its JEI page say two.
     */
    static void arcShort(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity machine = helper.getBlockEntity(pos, ArcFurnaceBlockEntity.class);
        machine.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        helper.onEachTick(() -> machine.energy().set(ArcFurnaceBlockEntity.CAPACITY));
        helper.runAfterDelay(3, () -> {
            check(helper, machine.machineStatus() == TecStatus.IDLE, "nothing in: idle: " + machine.machineStatus());
            machine.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(ModRecycling.SCRAP.get(), ArcFurnaceBlockEntity.SCRAP_PER_STEEL - 1));
        });
        helper.runAfterDelay(6, () -> {
            check(helper, machine.machineStatus() == TecStatus.MISSING_INGREDIENTS, "one scrap: waits for a second: " + machine.machineStatus());
        });
        helper.runAfterDelay(120, () -> {
            check(helper, machine.machineStatus() == TecStatus.MISSING_INGREDIENTS, "still waiting: " + machine.machineStatus());
            check(helper, machine.getItem(ArcFurnaceBlockEntity.INPUT).getCount() == ArcFurnaceBlockEntity.SCRAP_PER_STEEL - 1
                    && machine.getItem(ArcFurnaceBlockEntity.STEEL).isEmpty()
                    && countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), TecItems.STEEL_INGOT.get()) == 0,
                    "nothing melted: " + machine.getItem(ArcFurnaceBlockEntity.INPUT));
            check(helper, machine.getItem(ArcFurnaceBlockEntity.ELECTRODE).getDamageValue() == 0, "the electrode unworn");
            String key = "gui.nooktech.status.arc_furnace.missing_ingredients.detail";
            for (String code : DataTests.LANGUAGES) {
                check(helper, DataTests.read("/assets/nooktech/lang/" + code + ".json").has(key), "its line in " + code);
            }
            String line = DataTests.read("/assets/nooktech/lang/en_us.json").get(key).getAsString();
            check(helper, ArcFurnaceBlockEntity.SCRAP_PER_STEEL == 2 && line.startsWith("Two Scrap"), "its line says the scrap a steel takes: " + line);
            if (TecGameTests.jei()) {
                var page = dev.nooktech.compat.jei.ProcessCategory.arcFurnace();
                check(helper, page.size() == 1 && page.get(0).inputs().get(0).stream().allMatch(s -> s.is(ModRecycling.SCRAP.get())
                        && s.getCount() == ArcFurnaceBlockEntity.SCRAP_PER_STEEL), "its JEI page shows two scrap a steel: " + page);
            }
            helper.succeed();
        });
    }

    /** A Desulfurizer on a Generator: two hundred coal give some dust (one in eight, so about 25), charcoal none. */
    static void desulfurizer(GameTestHelper helper) {
        BlockPos gen = new BlockPos(1, 1, 1);
        helper.setBlock(gen, ModBlocks.GENERATOR.get());
        helper.setBlock(gen.above(), TecBlocks.DESULFURIZER.get());
        DesulfurizerBlockEntity stack = helper.getBlockEntity(gen.above(), DesulfurizerBlockEntity.class);
        for (int i = 0; i < 64; i++) {
            DesulfurizerBlockEntity.scrub(helper.getLevel(), helper.absolutePos(gen), new ItemStack(Items.CHARCOAL));
        }
        check(helper, stack.getItem(DesulfurizerBlockEntity.RESULT).isEmpty(), "charcoal gives no sulfur");
        for (int i = 0; i < 200; i++) {
            DesulfurizerBlockEntity.scrub(helper.getLevel(), helper.absolutePos(gen), new ItemStack(Items.COAL));
        }
        int dust = stack.getItem(DesulfurizerBlockEntity.RESULT).getCount();
        check(helper, stack.getItem(DesulfurizerBlockEntity.RESULT).is(ModItems.SULFUR_DUST.get()) && dust >= 8 && dust <= 50,
                "about one coal in eight: " + dust);
        // full with nowhere to go - a stack lying in its flue, a stack waiting inside - it says it is blocked, not waiting
        // for smoke; with no Generator under it, Jade says what its screen says
        stack.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 64));
        helper.runAfterDelay(12, () -> stack.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 64)));
        helper.runAfterDelay(40, () -> {
            check(helper, stack.machineStatus() == TecStatus.OUTPUT_BLOCKED, "a full stack is blocked: " + stack.machineStatus());
            check(helper, !key(stack.status()).equals("gui.nooktech.desulfurizer.no_generator"), "on a Generator, Jade asks for none");
            stack.setItem(DesulfurizerBlockEntity.RESULT, ItemStack.EMPTY);
            helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM).forEach(net.minecraft.world.entity.item.ItemEntity::discard);
            helper.setBlock(gen, Blocks.STONE);
            helper.runAfterDelay(2, () -> {
                check(helper, stack.machineStatus() == TecStatus.IDLE && key(stack.status()).equals("gui.nooktech.desulfurizer.no_generator"),
                        "with no Generator under it, Jade says so: " + key(stack.status()));
                helper.succeed();
            });
        });
    }

    private static String key(Component line) {
        return line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString();
    }

    /**
     * The Desulfurizer's column carries its level gauge on two opposite faces (north, south) and the plain plate on the
     * other two, so any corner, two faces side by side, shows one gauge (a glass on every face, two at once, read as eyes
     * on a pale head); its brass tops in mid brass, under the highlight its sides' top edges take, and its flange's side
     * falling to a shaded foot (all highlight, top and sides, it read as gold trim on white plastic).
     */
    static void desulfurizerLook(GameTestHelper helper) {
        JsonObject m = model("block/desulfurizer");
        BufferedImage sheet = image("/assets/nooktech/textures/block/desulfurizer.png");
        boolean column = false;
        for (JsonElement e : m.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            JsonObject faces = el.getAsJsonObject("faces");
            String name = el.get("name").getAsString();
            if (name.equals("column")) {
                column = true;
                for (String side : List.of("north", "east", "south", "west")) {
                    String tex = texture(m, faces.getAsJsonObject(side));
                    boolean gauge = side.equals("north") || side.equals("south");
                    check(helper, tex.equals(gauge ? "nooktech:block/desulfurizer" : "nooktech:block/desulfurizer_column"),
                            "the column's " + side + " face " + (gauge ? "carries the gauge" : "is plain") + ": " + tex);
                    BufferedImage face = image("/assets/" + tex.replace(":", "/textures/") + ".png");
                    int dark = 0;
                    for (int y = 0; y < 9; y++) {
                        for (int x = 0; x < 10; x++) {
                            int c = face.getRGB(x, y);
                            dark += Math.max(c >> 16 & 0xFF, Math.max(c >> 8 & 0xFF, c & 0xFF)) < 90 ? 1 : 0;
                        }
                    }
                    check(helper, gauge ? dark > 0 : dark == 0, side + ": " + dark + " dark pixels of glass on its face");
                }
            }
            if ((name.equals("base flange") || name.equals("band") || name.equals("rim")) && faces.has("up")) {
                JsonArray uv = faces.getAsJsonObject("up").getAsJsonArray("uv");
                int top = sheet.getRGB(uv.get(0).getAsInt(), uv.get(1).getAsInt());
                int edge = sheet.getRGB(0, name.equals("band") ? 12 : name.equals("rim") ? 15 : 13);
                check(helper, (top & 0xFFFFFF) != (edge & 0xFFFFFF) && luma(top) < luma(edge),
                        name + ": its top in mid brass, under its side's lit edge: " + Integer.toHexString(top));
            }
        }
        check(helper, column, "it has its column");
        for (int x = 1; x < 11; x++) {
            check(helper, luma(sheet.getRGB(x, 14)) < luma(sheet.getRGB(x, 13)) || x == 2 || x == 5 || x == 8,
                    "the flange's side falls to a shaded foot at " + x);
        }
        helper.succeed();
    }

    static int luma(int c) {
        return (c >> 16 & 0xFF) * 3 + (c >> 8 & 0xFF) * 6 + (c & 0xFF);
    }

    /**
     * The Steel Ingot, on the same bar as Nookworks' Zinc Ingot, is told from it: a cool gunmetal whose ridge stays well
     * under zinc's near-white (one step under zinc's ramp, the two were twins on the hotbar), bluer than it is red (pig
     * iron's grey is neutral), its lit top streaked along its length as the mill rolled it - more than one shade on the
     * top face's middle line.
     */
    static void steelIngot(GameTestHelper helper) {
        BufferedImage ingot = image("/assets/nooktech/textures/item/steel_ingot.png");
        int brightest = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int c = ingot.getRGB(x, y);
                if ((c >>> 24) > 0) {
                    brightest = Math.max(brightest, Math.max(c >> 16 & 0xFF, Math.max(c >> 8 & 0xFF, c & 0xFF)));
                    check(helper, (c & 0xFF) >= (c >> 16 & 0xFF), "cool, not neutral grey, at " + x + "," + y);
                }
            }
        }
        check(helper, brightest <= 210, "no near-white ridge: " + brightest);
        java.util.Set<Integer> top = new java.util.HashSet<>();
        for (int[] p : new int[][] {{5, 5}, {6, 5}, {6, 4}, {8, 5}, {8, 6}, {10, 6}}) {
            top.add(ingot.getRGB(p[0], p[1]));
        }
        check(helper, top.size() >= 2, "its top streaked: " + top.size() + " shades");
        helper.succeed();
    }

    /**
     * 500 mB of tar under a whole tower: two pitch and 200 mB of creosote, the 500 mB distilled counted to its owner; with
     * no tower it waits, not built.
     */
    static void tarStill(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        still.setOwner(owner.getUUID());
        check(helper, Move.insert(still.fluids(), FluidResource.of(TecFluids.COAL_TAR.get()), 500) == 500, "tar piped in");
        helper.onEachTick(() -> still.energy().set(20_000));
        helper.runAfterDelay(10, () -> {
            check(helper, still.machineStatus() == TecStatus.NOT_FORMED, "no tower: " + still.machineStatus());
            helper.setBlock(pos.above(), ModBlocks.DISTILLATION_COLUMN.get());
            helper.setBlock(pos.above(2), ModBlocks.DISTILLATION_COLUMN.get());
            helper.setBlock(pos.above(3), ModBlocks.CONDENSER.get());
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, TecItems.PITCH.get()) == 2, "two pitch");
            check(helper, still.creosoteStored() == 2 * TarStillBlockEntity.CREOSOTE_PER_BATCH, "200 mB of creosote: " + still.creosoteStored());
            check(helper, TecStats.value(owner, TecStats.TAR_DISTILLED) == 2 * TarStillBlockEntity.TAR_PER_BATCH,
                    "500 mB of tar counted: " + TecStats.value(owner, TecStats.TAR_DISTILLED));
        });
    }

    /**
     * Bottles at the Tar Still, a quarter of a bucket each, as at Nookworks' Copper Tank: a bottle of coal tar poured in,
     * and an empty bottle draws nothing back out by a click - neither its tar nor, since 2026-11-08's rule, its creosote
     * (drawn in its screen's Liquid tab: TabTests).
     */
    static void stillBottles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(pos);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), Direction.UP, at, false);
        java.util.function.Function<ItemStack, ItemStack> click = stack -> {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            helper.getBlockState(pos).useItemOn(stack, helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            return player.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND);
        };
        ItemStack back = click.apply(new ItemStack(TecFluids.COAL_TAR_BOTTLE.get()));
        check(helper, still.tarStored() == TecFluids.BOTTLE && back.is(Items.GLASS_BOTTLE), "a tar bottle poured in: " + still.tarStored() + ", " + back);
        back = click.apply(new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(Items.GLASS_BOTTLE) && still.tarStored() == TecFluids.BOTTLE, "no creosote yet, and its tar is not drawn: " + back);
        still.primeCreosote(500);
        back = click.apply(new ItemStack(Items.GLASS_BOTTLE));
        check(helper, back.is(Items.GLASS_BOTTLE) && still.creosoteStored() == 500, "nor its creosote: " + back + ", " + still.creosoteStored());
        helper.succeed();
    }

    /**
     * An Arc Furnace's electrode rig stands up into the block over it, so it is drawn only with air over it: under a
     * Loading Arm, a hopper feeding it or a slab it is not (they would stand through its rods), and the block taken away,
     * it is again. Set under an arm already there, it starts hidden.
     */
    static void arcRig(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.ARC_FURNACE.get());
        check(helper, helper.getBlockState(pos).getValue(BrickFurnaceBlock.ArcFurnace.RIG), "a lone arc furnace shows its electrodes");
        helper.setBlock(pos.above(), TecBlocks.LOADING_ARM.get());
        check(helper, !helper.getBlockState(pos).getValue(BrickFurnaceBlock.ArcFurnace.RIG), "under a loading arm its rig is hidden");
        helper.setBlock(pos.above(), Blocks.AIR);
        check(helper, helper.getBlockState(pos).getValue(BrickFurnaceBlock.ArcFurnace.RIG), "the arm taken away, the rig is back");
        helper.setBlock(pos.above(), Blocks.HOPPER);
        check(helper, !helper.getBlockState(pos).getValue(BrickFurnaceBlock.ArcFurnace.RIG), "under a hopper feeding it its rig is hidden");
        helper.setBlock(pos.above(), Blocks.SMOOTH_STONE_SLAB);
        check(helper, !helper.getBlockState(pos).getValue(BrickFurnaceBlock.ArcFurnace.RIG), "under a slab, as under anything, it is hidden");
        helper.setBlock(pos.above(), Blocks.AIR);
        check(helper, helper.getBlockState(pos).getValue(BrickFurnaceBlock.ArcFurnace.RIG), "the slab taken away, the rig is back");
        BlockPos under = new BlockPos(3, 1, 1);
        helper.setBlock(under.above(), TecBlocks.LOADING_ARM.get());
        BlockPos at = helper.absolutePos(under);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), Direction.UP, at, false); // at is air: it places there
        var context = new net.minecraft.world.item.context.BlockPlaceContext(helper.getLevel(), null, net.minecraft.world.InteractionHand.MAIN_HAND,
                new ItemStack(TecBlocks.ARC_FURNACE.get()), hit);
        BlockState placed = TecBlocks.ARC_FURNACE.get().getStateForPlacement(context);
        check(helper, placed != null && !placed.getValue(BrickFurnaceBlock.ArcFurnace.RIG), "set under an arm, it starts with its rig hidden");
        helper.succeed();
    }

    /** Nookworks' Copper Pipe takes coal tar and creosote oil, as it takes its oils (mixin.CopperPipeMixin). */
    static void pipeCarriesTar(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.COPPER_PIPE.get());
        var pipe = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.UP);
        check(helper, pipe != null, "a pipe takes liquids");
        check(helper, Move.insert(pipe, FluidResource.of(TecFluids.COAL_TAR.get()), 100) > 0, "a pipe takes coal tar");
        helper.succeed();
    }

    /**
     * A Coke Oven's tar piped to a Tar Still's north side - the worst case, the line coming in where a creosote outlet
     * would be - its tower whole, power, and no taker for its creosote: no pipe of the tar line ever holds creosote, and
     * its tank fills until it says so (pushed into its own supply line, the creosote filled the line and the whole coke
     * line stood jammed). Then a Copper Tank set west of it takes its creosote, and the tar line still carries tar only.
     */
    static void stillTarLine(GameTestHelper helper) {
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(FRONT, CokeOvenBlockEntity.class);
        dev.nookworks.fluid.Tanks.set((net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler) oven.fluids(), TecFluids.COAL_TAR.get(),
                CokeOvenBlockEntity.TAR_CAPACITY);
        // a pipe set to pull at the oven's east brick, and the line round to the still's north side
        List<BlockPos> line = List.of(new BlockPos(5, 1, 2), new BlockPos(5, 1, 3), new BlockPos(5, 1, 4));
        for (BlockPos pipe : line) {
            helper.setBlock(pipe, ModBlocks.COPPER_PIPE.get());
        }
        dev.nookworks.fluid.FluidPipeBlockEntity puller = helper.getBlockEntity(line.get(0), dev.nookworks.fluid.FluidPipeBlockEntity.class);
        BlockPos pos = new BlockPos(5, 1, 5);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        helper.setBlock(pos.above(), ModBlocks.DISTILLATION_COLUMN.get());
        helper.setBlock(pos.above(2), ModBlocks.DISTILLATION_COLUMN.get());
        helper.setBlock(pos.above(3), ModBlocks.CONDENSER.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        still.setPowerStep(4);
        boolean[] primed = {false};
        helper.onEachTick(() -> {
            still.energy().set(20_000);
            for (BlockPos pipe : line) {
                var held = helper.getBlockEntity(pipe, dev.nookworks.fluid.FluidPipeBlockEntity.class).resource();
                check(helper, held.isEmpty() || held.getFluid() != TecFluids.CREOSOTE_OIL.get(), "creosote in the tar line at " + pipe);
            }
            // the line's tar in, its north side marked: forty batches' creosote but ten, to fill its tank sooner
            if (!primed[0] && still.tarInlet(Direction.NORTH)) {
                primed[0] = true;
                still.primeCreosote(TarStillBlockEntity.CREOSOTE_CAPACITY - 10 * TarStillBlockEntity.CREOSOTE_PER_BATCH);
            }
        });
        BlockPos outlet = new BlockPos(4, 1, 5);
        helper.startSequence()
                // a pipe is set to pull only at what gives liquids: the oven's brick, once the oven stands built
                .thenWaitUntil(() -> check(helper, oven.formed(), "the oven built"))
                .thenExecute(() -> {
                    for (int i = 0; i < 3 && !puller.pullsFrom(Direction.WEST); i++) {
                        puller.cycle(helper.getLevel(), Direction.WEST);
                    }
                    check(helper, puller.pullsFrom(Direction.WEST), "the first pipe pulls at the oven's brick");
                })
                .thenWaitUntil(() -> check(helper, still.machineStatus() == TecStatus.TANK_FULL, "its tank fills, nowhere to go: "
                        + still.machineStatus() + ", " + still.creosoteStored() + " mB"))
                .thenExecute(() -> {
                    check(helper, still.tarInlet(Direction.NORTH) && !still.tarInlet(Direction.WEST), "its tar inlet the north side only");
                    helper.setBlock(outlet, ModBlocks.COPPER_TANK.get());
                })
                .thenWaitUntil(() -> {
                    var tank = helper.getBlockEntity(outlet, dev.nookworks.fluid.CopperTankBlockEntity.class).fluidHandler();
                    check(helper, tank.getAmountAsInt(0) >= 2 * TarStillBlockEntity.CREOSOTE_PER_BATCH
                            && tank.getResource(0).getFluid() == TecFluids.CREOSOTE_OIL.get(), "the tank west takes its creosote: " + tank.getAmountAsInt(0));
                })
                .thenSucceed();
    }

    /**
     * Its tar inlets: an offer of tar at a side called off marks nothing, one that goes in marks that side; a bucket or a
     * bottle (no side) marks none; a side is forgotten when nothing there takes liquids any more, or the block there
     * changes - a tank put where the pipe was is a creosote outlet again.
     */
    static void stillInlets(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        BlockPos at = helper.absolutePos(pos);
        FluidResource tar = FluidResource.of(TecFluids.COAL_TAR.get());
        var east = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, at, Direction.EAST);
        try (Transaction offer = Transaction.openRoot()) {
            check(helper, east.insert(tar, 100, offer) == 100, "the east side takes tar");
        }
        check(helper, !still.tarInlet(Direction.EAST) && still.tarStored() == 0, "an offer called off marks nothing");
        try (Transaction pour = Transaction.openRoot()) {
            east.insert(tar, 100, pour);
            pour.commit();
        }
        check(helper, still.tarInlet(Direction.EAST) && still.tarStored() == 100, "tar in at the east marks the east");
        Move.insert(still.fluids(), tar, 100);
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST)) {
            check(helper, !still.tarInlet(side), "tar in by bucket marks no side: " + side);
        }
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    check(helper, !still.tarInlet(Direction.EAST), "nothing east takes liquids: forgotten");
                    helper.setBlock(pos.west(), ModBlocks.COPPER_PIPE.get());
                    var west = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, at, Direction.WEST);
                    try (Transaction pour = Transaction.openRoot()) {
                        west.insert(tar, 100, pour);
                        pour.commit();
                    }
                })
                .thenExecuteAfter(2, () -> {
                    check(helper, still.tarInlet(Direction.WEST), "a pipe's tar in at the west marks the west, kept while the pipe stands");
                    helper.setBlock(pos.west(), ModBlocks.COPPER_TANK.get());
                })
                .thenExecuteAfter(2, () -> check(helper, !still.tarInlet(Direction.WEST), "a tank where the pipe was: forgotten"))
                .thenSucceed();
    }

    /**
     * Some tar in, short of a batch, under a whole tower: it says it waits for the rest, not that it has nothing - and its
     * screen's line names the batch's amount, the figure the still works by.
     */
    static void stillShort(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.TAR_STILL.get());
        helper.setBlock(pos.above(), ModBlocks.DISTILLATION_COLUMN.get());
        helper.setBlock(pos.above(2), ModBlocks.DISTILLATION_COLUMN.get());
        helper.setBlock(pos.above(3), ModBlocks.CONDENSER.get());
        TarStillBlockEntity still = helper.getBlockEntity(pos, TarStillBlockEntity.class);
        helper.onEachTick(() -> still.energy().set(20_000));
        helper.runAfterDelay(3, () -> {
            check(helper, still.machineStatus() == TecStatus.IDLE, "no tar: idle: " + still.machineStatus());
            Move.insert(still.fluids(), FluidResource.of(TecFluids.COAL_TAR.get()), TarStillBlockEntity.TAR_PER_BATCH - 1);
        });
        helper.runAfterDelay(6, () -> {
            check(helper, still.machineStatus() == TecStatus.MISSING_INGREDIENTS, "short of a batch: says so: " + still.machineStatus());
            String line = DataTests.read("/assets/nooktech/lang/en_us.json").get("gui.nooktech.status.tar_still.missing_ingredients.detail")
                    .getAsString();
            check(helper, line.contains(TarStillBlockEntity.TAR_PER_BATCH + " mB"), "its line names a batch's tar: " + line);
            helper.succeed();
        });
    }

    /**
     * The Tar Still's front reads a thermometer beside its sight glass - a red column up a tube on a pale plate, its bulb
     * at the foot - and no round dial (a pale face beside the tall glass read as an eye); its sides' and back's louvres,
     * and the Sinter Machine's, clear of the frame's bottom rim; its back a bolted hatch.
     */
    static void stillFront(GameTestHelper helper) {
        BufferedImage front = image("/assets/nooktech/textures/block/tar_still_front.png");
        for (int y = 4; y <= 7; y++) {
            int c = front.getRGB(10, y);
            check(helper, (c >> 16 & 0xFF) > 2 * (c >> 8 & 0xFF), "the thermometer's red at 10," + y + ": " + Integer.toHexString(c));
        }
        int tube = front.getRGB(10, 3);
        check(helper, luma(tube) < luma(front.getRGB(9, 3)), "its tube dark against the pale plate");
        // the last louvre's slit (the darkest of it) on row 12, or the Sinter Machine's one on row 11: row 13 above the
        // rim no slit, so no lip lies on the rim's row 14
        for (String name : List.of("tar_still_side", "tar_still_back", "sinter_machine_front")) {
            BufferedImage face = image("/assets/nooktech/textures/block/" + name + ".png");
            int slit = name.startsWith("sinter") ? 11 : 12;
            for (int x = 4; x <= 8; x++) {
                check(helper, luma(face.getRGB(x, 13)) > luma(face.getRGB(x, slit)), name + ": no louvre's slit over the frame's rim at " + x);
            }
        }
        BufferedImage back = image("/assets/nooktech/textures/block/tar_still_back.png");
        check(helper, luma(back.getRGB(5, 3)) > luma(back.getRGB(7, 5)) && luma(back.getRGB(7, 8)) < luma(back.getRGB(7, 5)),
                "its back's hatch lit along its top, shaded along its foot");
        helper.succeed();
    }

    /**
     * The Tar Still shows its work besides its two-pixel lamp: while it runs, and only then, whichever way it faces, a
     * model lays its sight glass's tar column over again with a sheet of tar boiling - over the glass between its brass
     * rails, a hair out from the panel - six frames, three ticks each, a bubble rising a row a frame from the glass's
     * foot to its surface; the sheet opaque all over (its smaller mipmaps stay tar).
     */
    static void stillBoils(GameTestHelper helper) {
        int boiling = 0;
        for (JsonElement e : blockstate("tar_still").getAsJsonArray("multipart")) {
            JsonObject part = e.getAsJsonObject();
            if (part.getAsJsonObject("apply").get("model").getAsString().equals("nooktech:block/tar_still_boil")) {
                JsonObject when = part.getAsJsonObject("when");
                check(helper, when.has("running") && when.get("running").getAsString().equals("true"), "it boils only while it runs: " + when);
                boiling++;
            }
        }
        check(helper, boiling == 4, "it boils whichever way it faces: " + boiling + " of 4");
        JsonObject model = model("block/tar_still_boil");
        JsonArray elements = model.getAsJsonArray("elements");
        check(helper, elements.size() == 1, "one sight glass");
        JsonObject glass = elements.get(0).getAsJsonObject();
        double[] from = xyz(glass, "from");
        double[] to = xyz(glass, "to");
        check(helper, from[0] == 5 && to[0] == 6 && from[1] == 4 && to[1] == 10, "over the glass's column, rows 6..11");
        check(helper, from[2] > 15 && from[2] < 15.1 && to[2] == from[2], "a hair out from the front panel");
        JsonObject south = glass.getAsJsonObject("faces").getAsJsonObject("south");
        check(helper, texture(model, south).equals("nooktech:block/tar_still_sight_boil"), "the boiling sheet on it");
        JsonArray uv = south.getAsJsonArray("uv");
        check(helper, uv.get(0).getAsDouble() == 5 && uv.get(1).getAsDouble() == 6 && uv.get(2).getAsDouble() == 6
                && uv.get(3).getAsDouble() == 12, "the sheet's column read where the front's glass is: " + uv);
        BufferedImage front = image("/assets/nooktech/textures/block/tar_still_front.png");
        for (int y = 6; y <= 11; y++) {
            check(helper, luma(front.getRGB(5, y)) < luma(front.getRGB(4, y)) && luma(front.getRGB(5, y)) < luma(front.getRGB(6, y)),
                    "the front's glass between its brass rails at row " + y);
        }
        BufferedImage boil = image("/assets/nooktech/textures/block/tar_still_sight_boil.png");
        check(helper, boil.getWidth() == 16 && boil.getHeight() == 6 * 16, "six frames: " + boil.getWidth() + "x" + boil.getHeight());
        for (int y = 0; y < boil.getHeight(); y++) {
            for (int x = 0; x < 16; x++) {
                check(helper, (boil.getRGB(x, y) >>> 24) == 255, "the boiling sheet opaque at " + x + "," + y);
            }
        }
        for (int f = 0; f < 6; f++) {
            int tar = boil.getRGB(5, f * 16 + (11 - f == 6 ? 7 : 6));
            for (int y = 6; y <= 11; y++) {
                boolean bubble = y == 11 - f;
                int c = boil.getRGB(5, f * 16 + y);
                check(helper, bubble == (luma(c) > luma(tar) + 200),
                        "frame " + f + ": its bubble at row " + (11 - f) + " only, row " + y + ": " + Integer.toHexString(c));
            }
        }
        JsonObject meta = DataTests.read("/assets/nooktech/textures/block/tar_still_sight_boil.png.mcmeta");
        check(helper, meta != null && meta.getAsJsonObject("animation").get("frametime").getAsInt() == 3, "three ticks a frame");
        helper.succeed();
    }

    /**
     * A Desulfurizer runs while the Generator under it burns coal - lit, its status running - and waits, idle, while one
     * burns charcoal (it stood dark, waiting for coal smoke, while coal burned under it); full with nowhere to go, it is
     * blocked; with no Generator under it, Jade says so.
     */
    static void desulfurizerRuns(GameTestHelper helper) {
        BlockPos coal = new BlockPos(1, 1, 1);
        BlockPos charcoal = new BlockPos(4, 1, 1);
        for (BlockPos gen : List.of(coal, charcoal)) {
            helper.setBlock(gen, ModBlocks.GENERATOR.get());
            helper.setBlock(gen.above(), TecBlocks.DESULFURIZER.get());
        }
        helper.getBlockEntity(coal, dev.nookworks.machine.GeneratorBlockEntity.class).setItem(0, new ItemStack(Items.COAL, 4));
        helper.getBlockEntity(charcoal, dev.nookworks.machine.GeneratorBlockEntity.class).setItem(0, new ItemStack(Items.CHARCOAL, 4));
        DesulfurizerBlockEntity onCoal = helper.getBlockEntity(coal.above(), DesulfurizerBlockEntity.class);
        DesulfurizerBlockEntity onCharcoal = helper.getBlockEntity(charcoal.above(), DesulfurizerBlockEntity.class);
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    check(helper, helper.getBlockState(coal).getValue(dev.nookworks.block.GeneratorBlock.LIT)
                            && helper.getBlockState(charcoal).getValue(dev.nookworks.block.GeneratorBlock.LIT), "both Generators burn");
                    check(helper, onCoal.machineStatus() == TecStatus.RUNNING, "over coal it runs: " + onCoal.machineStatus());
                    check(helper, onCharcoal.machineStatus() == TecStatus.IDLE, "over charcoal it waits: " + onCharcoal.machineStatus());
                    onCoal.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 64));
                })
                .thenExecuteAfter(12, () -> onCoal.setItem(DesulfurizerBlockEntity.RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), 64)))
                .thenExecuteAfter(4, () -> {
                    check(helper, onCoal.machineStatus() == TecStatus.OUTPUT_BLOCKED, "full, its flue full, blocked: " + onCoal.machineStatus());
                    onCoal.setItem(DesulfurizerBlockEntity.RESULT, ItemStack.EMPTY);
                    helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM).forEach(net.minecraft.world.entity.item.ItemEntity::discard);
                    helper.setBlock(coal, Blocks.STONE);
                })
                .thenExecuteAfter(2, () -> check(helper, onCoal.machineStatus() == TecStatus.IDLE
                        && key(onCoal.status()).equals("gui.nooktech.desulfurizer.no_generator"), "no Generator: Jade says so: " + key(onCoal.status())))
                .thenSucceed();
    }

    /**
     * A hopper over a built Blast Furnace's throat - drawn as the mouth it is charged through - charges it: its raw iron
     * goes into the furnace's ore (the throat's works block took nothing, and the hopper stood full over it).
     */
    static void blastFurnaceThroat(GameTestHelper helper) {
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        BlockPos throat = BrickStructure.at(helper.absolutePos(FRONT), Direction.NORTH, 0, 3, 1);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, furnace.formed() && dev.nooktech.steel.FurnaceWorks.isWorks(helper.getLevel().getBlockState(throat)),
                        "built, its throat filled by its works"))
                .thenExecute(() -> {
                    check(helper, helper.getLevel().getCapability(Capabilities.Item.BLOCK, throat, Direction.UP) != null, "its throat takes items");
                    helper.getLevel().setBlockAndUpdate(throat.above(), Blocks.HOPPER.defaultBlockState());
                    if (helper.getLevel().getBlockEntity(throat.above()) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity hopper) {
                        hopper.setItem(0, new ItemStack(Items.RAW_IRON, 2));
                    }
                })
                .thenWaitUntil(() -> check(helper, furnace.getItem(BlastFurnaceBlockEntity.ORE).getCount() == 2,
                        "two raw iron charged through its throat: " + furnace.getItem(BlastFurnaceBlockEntity.ORE)))
                .thenSucceed();
    }

    /**
     * A Blast Furnace whose lump serves five more charges says so in Jade - its flux slot may stand empty meanwhile - and
     * one with no lump taken says nothing of it.
     */
    static void blastFurnaceLumpLine(GameTestHelper helper) {
        helper.setBlock(FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(FRONT, BlastFurnaceBlockEntity.class);
        List<Component> none = new ArrayList<>();
        furnace.readout(none::add);
        check(helper, none.stream().noneMatch(line -> key(line).equals("gui.nooktech.blast_furnace.lump_left")), "no lump taken: no line");
        ItemStack carried = new ItemStack(TecItems.BLAST_FURNACE.get());
        carried.set(dev.nooktech.registry.TecComponents.FLUX_LEFT.get(), 5);
        furnace.applyComponentsFromItemStack(carried);
        List<Component> lines = new ArrayList<>();
        furnace.readout(lines::add);
        Component lump = lines.stream().filter(line -> key(line).equals("gui.nooktech.blast_furnace.lump_left")).findFirst().orElse(null);
        check(helper, lump != null && lump.getContents() instanceof TranslatableContents t && t.getArgs().length == 2
                && t.getArgs()[0].equals(5) && t.getArgs()[1].equals(BlastFurnaceBlockEntity.CHARGES_PER_LUMP), "five of eight left: " + lump);
        helper.succeed();
    }

    /**
     * Lit, the Blast Furnace's tap hole runs its iron down the whole runner, orange at its head to deep red at its foot - lit
     * at its head only, a bright ring with a dark stem off it read as a magnifying glass on the item.
     */
    static void blastFurnaceRunner(GameTestHelper helper) {
        BufferedImage lit = image("/assets/nooktech/textures/block/blast_furnace_front_lit.png");
        int[][] runner = {{10, 11}, {10, 12}, {11, 12}, {11, 13}, {12, 13}, {13, 13}, {13, 14}, {14, 14}};
        int last = Integer.MAX_VALUE;
        for (int[] p : runner) {
            int c = lit.getRGB(p[0], p[1]);
            check(helper, (c >> 16 & 0xFF) > 100 && (c >> 16 & 0xFF) > 2 * (c & 0xFF), "iron in the runner at " + p[0] + "," + p[1]);
            check(helper, luma(c) <= last, "cooling down the runner at " + p[0] + "," + p[1]);
            last = luma(c);
        }
        helper.succeed();
    }

    /**
     * What an unbuilt furnace's user is shown (FurnaceGuide): with only its door, every brick of it and nothing in the way;
     * part built, the places still without a brick - one holding what a brick set there would replace among them - and,
     * apart from them, a brick's place taken by another block and the block in its hollow. An Iron Tap where no outlet may
     * be is in the way too.
     */
    static void guide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos door = helper.absolutePos(FRONT);
        Direction north = Direction.NORTH;
        for (BrickStructure structure : BrickStructure.values()) {
            BlockPos open = door.above(40);
            BrickStructure.Shortfall all = structure.shortOf(level, open, north);
            check(helper, all.missing().equals(Set.copyOf(structure.bricks(open, north))) && all.missing().size() == structure.brickCount()
                    && all.blocked().isEmpty(), structure + " with only its door wants every brick at once: " + all);
        }
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        check(helper, BrickStructure.COKE_OVEN.shortOf(level, door, north).none(), "a whole one wants nothing");
        BlockPos side = BrickStructure.at(door, north, -1, 1, 0);
        BlockPos replaced = BrickStructure.at(door, north, 0, 2, 1);
        BlockPos taken = BrickStructure.at(door, north, 1, 1, 1);
        BlockPos hollow = BrickStructure.at(door, north, 0, 1, 1);
        level.setBlockAndUpdate(side, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(replaced, Blocks.LIGHT.defaultBlockState());
        level.setBlockAndUpdate(taken, Blocks.COBBLESTONE.defaultBlockState());
        level.setBlockAndUpdate(hollow, Blocks.DIRT.defaultBlockState());
        BrickStructure.Shortfall left = BrickStructure.COKE_OVEN.shortOf(level, door, north);
        check(helper, left.missing().equals(Set.of(side, replaced)), "the two places wanting a brick: " + left.missing());
        check(helper, left.blocked().equals(Set.of(taken, hollow)), "cobblestone in a brick's place and dirt in the hollow, in the way: " + left.blocked());
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos tap = BrickStructure.at(door, north, 1, 1, 1);
        level.setBlockAndUpdate(tap, TecBlocks.IRON_TAP.get().defaultBlockState());
        BrickStructure.Shortfall tapped = BrickStructure.BLAST_FURNACE.shortOf(level, door, north);
        check(helper, tapped.missing().isEmpty() && tapped.blocked().equals(Set.of(tap)), "an Iron Tap in the hearth's course is in the way: " + tapped);
        helper.succeed();
    }

    /**
     * How long it is shown: half a minute from the last change to the brickwork, a screen open over the view holding its
     * time, following the bricks as they are laid; turned by a Wrench, its door wants the bricks of its new front. Over
     * when the furnace stands whole, its door is gone or the player has gone off.
     */
    static void guideStays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos door = helper.absolutePos(FRONT);
        build(helper, BrickStructure.COKE_OVEN, FRONT, TecBlocks.COKE_OVEN.get());
        BlockPos first = BrickStructure.at(door, Direction.NORTH, -1, 1, 0);
        BlockPos second = BrickStructure.at(door, Direction.NORTH, 1, 2, 2);
        level.setBlockAndUpdate(first, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(second, Blocks.AIR.defaultBlockState());
        Vec3 eye = Vec3.atCenterOf(door).add(0, 1, -4);
        FurnaceGuide guide = new FurnaceGuide(door);
        check(helper, FurnaceGuide.LIFE == 600 && guide.tick(level, eye, false) && guide.life() == FurnaceGuide.LIFE, "shown, half a minute left: " + guide.life());
        for (int i = 0; i < 100; i++) {
            guide.tick(level, eye, false);
        }
        check(helper, guide.life() == FurnaceGuide.LIFE - 100, "a hundred ticks on, a hundred less: " + guide.life());
        for (int i = 0; i < 1000; i++) {
            check(helper, guide.tick(level, eye, true), "kept behind a screen, however long it is open");
        }
        check(helper, guide.life() == FurnaceGuide.LIFE - 100, "a screen open holds its time: " + guide.life());
        level.setBlockAndUpdate(first, Blocks.NETHER_BRICKS.defaultBlockState());
        check(helper, guide.tick(level, eye, false) && guide.left().missing().equals(Set.of(second)) && guide.life() == FurnaceGuide.LIFE,
                "a brick laid is wanted no more, and its time starts again: " + guide.left() + ", " + guide.life());
        for (int i = 1; i < FurnaceGuide.LIFE; i++) {
            check(helper, guide.tick(level, eye, false), "still shown " + i + " ticks after");
        }
        check(helper, !guide.tick(level, eye, false), "gone half a minute after the last brick");
        check(helper, !new FurnaceGuide(door).tick(level, eye.add(0, 0, -FurnaceGuide.REACH), false), "gone with its player gone off");
        FurnaceGuide turned = new FurnaceGuide(door);
        turned.tick(level, eye, false);
        level.setBlockAndUpdate(door, level.getBlockState(door).setValue(TecMachineBlock.FACING, Direction.EAST));
        check(helper, turned.tick(level, eye, false) && turned.left().equals(BrickStructure.COKE_OVEN.shortOf(level, door, Direction.EAST))
                && turned.left().missing().size() > 1, "its door turned, the bricks of its new front: " + turned.left());
        level.setBlockAndUpdate(door, level.getBlockState(door).setValue(TecMachineBlock.FACING, Direction.NORTH));
        check(helper, turned.tick(level, eye, false), "and back");
        level.setBlockAndUpdate(second, Blocks.RED_NETHER_BRICKS.defaultBlockState());
        check(helper, !turned.tick(level, eye, false), "over once it stands whole");
        level.setBlockAndUpdate(second, Blocks.AIR.defaultBlockState());
        FurnaceGuide gone = new FurnaceGuide(door);
        check(helper, gone.tick(level, eye, false), "a brick taken out, shown again");
        level.setBlockAndUpdate(door, Blocks.AIR.defaultBlockState());
        check(helper, !gone.tick(level, eye, false), "over with its door gone");
        helper.succeed();
    }

    /** A Blast Furnace standing built, its works in its shaft: they are not in its way, and its door shows nothing. */
    static void guideOver(GameTestHelper helper) {
        build(helper, BrickStructure.BLAST_FURNACE, FRONT, TecBlocks.BLAST_FURNACE.get());
        BlockPos door = helper.absolutePos(FRONT);
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(FRONT).getValue(BrickFurnaceBlock.FORMED), "built");
            check(helper, BrickStructure.BLAST_FURNACE.inside(door, Direction.NORTH).stream().anyMatch(pos -> FurnaceWorks.isWorks(helper.getLevel().getBlockState(pos))),
                    "its works in its shaft");
            check(helper, BrickStructure.BLAST_FURNACE.shortOf(helper.getLevel(), door, Direction.NORTH).none()
                    && !new FurnaceGuide(door).tick(helper.getLevel(), Vec3.atCenterOf(door), false), "nothing wanted, nothing shown");
        });
    }

    /**
     * Two Coke Ovens side by side, each built: a brick of one is known as a built furnace's from its blocks alone (what the
     * renderer asks to leave out the steelwork with no room between them); a loose Nether Brick is no furnace's.
     */
    static void sideBySide(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(4, 1, 1);
        build(helper, BrickStructure.COKE_OVEN, a, TecBlocks.COKE_OVEN.get());
        build(helper, BrickStructure.COKE_OVEN, b, TecBlocks.COKE_OVEN.get());
        helper.setBlock(new BlockPos(1, 1, 5), Blocks.NETHER_BRICKS);
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(a).getValue(BrickFurnaceBlock.FORMED) && helper.getBlockState(b).getValue(BrickFurnaceBlock.FORMED),
                    "both built");
            BlockPos ofB = helper.absolutePos(b).west().above();
            check(helper, helper.absolutePos(b).equals(BrickStructure.builtController(helper.getLevel(), ofB)), "a brick of the second is the second's");
            BlockPos ofA = helper.absolutePos(a).east().above(2);
            check(helper, helper.absolutePos(a).equals(BrickStructure.builtController(helper.getLevel(), ofA)), "and one of the first, the first's");
            check(helper, BrickStructure.builtController(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 5))) == null,
                    "a loose brick is no furnace's");
        });
    }

    /**
     * Whether a block is one of a furnace's bricks is worked out from where it stands from the door (BrickStructure#holds,
     * which a hopper's or a pipe's question at a brick and the renderer ask): as the list of its bricks says, for either
     * furnace facing any way, all round it.
     */
    static void bricksReckoned(GameTestHelper helper) {
        BlockPos door = new BlockPos(100, 64, -100);
        for (BrickStructure structure : BrickStructure.values()) {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                List<BlockPos> bricks = structure.bricks(door, front);
                for (BlockPos pos : BlockPos.betweenClosed(door.offset(-4, -2, -4), door.offset(4, 6, 4))) {
                    check(helper, structure.holds(door, front, pos) == bricks.contains(pos),
                            structure + " facing " + front + ": " + pos.subtract(door) + " reckoned as its list says");
                }
            }
        }
        helper.succeed();
    }

    /**
     * A server remembers where a brick's furnace was found (BrickStructure#furnaceAt: the hoppers and pipes at its bricks
     * ask again and again) only while that holds. Two Coke Ovens built with a wall between them: the wall's brick is the
     * first's, as a look round finds it first, and remembered so. The first a brick short forgets its bricks': the wall's
     * brick is the second's, the first's own no furnace's. Built again, the wall's brick is the first's again; its door
     * broken and set again, its brick is the new door's, never the one gone; that door turned before it looks again, its
     * brick is no longer taken for its own.
     */
    static void bricksRemembered(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(3, 1, 1);
        build(helper, BrickStructure.COKE_OVEN, a, TecBlocks.COKE_OVEN.get());
        build(helper, BrickStructure.COKE_OVEN, b, TecBlocks.COKE_OVEN.get());
        var level = helper.getLevel();
        BlockPos wall = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos own = helper.absolutePos(new BlockPos(0, 2, 2));
        BlockPos gap = helper.absolutePos(new BlockPos(0, 1, 1));
        CokeOvenBlockEntity first = helper.getBlockEntity(a, CokeOvenBlockEntity.class);
        CokeOvenBlockEntity second = helper.getBlockEntity(b, CokeOvenBlockEntity.class);
        CokeOvenBlockEntity[] door = new CokeOvenBlockEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, first.formed() && second.formed(), "both built, a wall between them"))
                .thenExecute(() -> {
                    check(helper, BrickStructure.furnaceAt(level, wall) == first, "the wall's brick the first's, found first");
                    check(helper, helper.absolutePos(a).equals(BrickStructure.foundController(level, wall)), "and remembered so");
                    check(helper, BrickStructure.furnaceAt(level, wall) == first && level.getCapability(Capabilities.Item.BLOCK, wall, Direction.UP) != null,
                            "asked again, the same");
                    check(helper, BrickStructure.furnaceAt(level, own) == first, "the first's own brick the first's");
                    level.setBlockAndUpdate(gap, Blocks.AIR.defaultBlockState());
                })
                .thenWaitUntil(() -> check(helper, !first.formed(), "the first a brick short"))
                .thenExecute(() -> {
                    check(helper, BrickStructure.foundController(level, wall) == null && BrickStructure.foundController(level, own) == null,
                            "its bricks' furnace forgotten");
                    check(helper, BrickStructure.furnaceAt(level, wall) == second, "the wall's brick now the second's");
                    check(helper, BrickStructure.furnaceAt(level, own) == null && level.getCapability(Capabilities.Item.BLOCK, own, Direction.UP) == null,
                            "the first's own no furnace's");
                    level.setBlockAndUpdate(gap, Blocks.NETHER_BRICKS.defaultBlockState());
                })
                .thenWaitUntil(() -> check(helper, first.formed(), "the first built again"))
                .thenExecute(() -> {
                    check(helper, BrickStructure.foundController(level, wall) == null, "the wall's brick forgotten as the first was built");
                    check(helper, BrickStructure.furnaceAt(level, wall) == first, "the wall's brick the first's again, as a look round finds it");
                    check(helper, BrickStructure.furnaceAt(level, own) == first, "and its own the first's");
                    helper.setBlock(a, Blocks.AIR);
                    check(helper, BrickStructure.foundController(level, wall) == null && BrickStructure.foundController(level, own) == null,
                            "its door gone, its bricks' furnace forgotten");
                    helper.setBlock(a, TecBlocks.COKE_OVEN.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
                    door[0] = helper.getBlockEntity(a, CokeOvenBlockEntity.class);
                })
                .thenWaitUntil(() -> check(helper, door[0].formed(), "the new door built"))
                .thenExecute(() -> {
                    check(helper, door[0] != first && BrickStructure.furnaceAt(level, own) == door[0], "the brick the new door's");
                    // turned (a wrench) while still shown built: what was found at its brick no longer holds
                    helper.setBlock(a, helper.getBlockState(a).setValue(TecMachineBlock.FACING, Direction.SOUTH));
                    check(helper, helper.getBlockEntity(a, CokeOvenBlockEntity.class) == door[0] && door[0].formed(), "the same door, turned");
                    check(helper, BrickStructure.furnaceAt(level, own) == null && BrickStructure.foundController(level, own) == null,
                            "its brick behind it no longer taken for its own, nor kept");
                })
                .thenSucceed();
    }

    /** Iron dust in, no limestone: the Sinter Machine waits for the rest; nothing in, it is idle. */
    static void sinterShort(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, TecBlocks.SINTER_MACHINE.get());
        SinterMachineBlockEntity machine = helper.getBlockEntity(pos, SinterMachineBlockEntity.class);
        helper.onEachTick(() -> machine.energy().set(SinterMachineBlockEntity.CAPACITY));
        helper.runAfterDelay(3, () -> {
            check(helper, machine.machineStatus() == TecStatus.IDLE, "nothing in: idle: " + machine.machineStatus());
            machine.setItem(SinterMachineBlockEntity.IRON, new ItemStack(TecItems.IRON_DUST.get(), 4));
        });
        helper.runAfterDelay(6, () -> {
            check(helper, machine.machineStatus() == TecStatus.MISSING_INGREDIENTS, "iron and no limestone: waits for it: " + machine.machineStatus());
            helper.succeed();
        });
    }

    /**
     * Each electrode arm runs from the crossbar to its clamp's face and stops there, placed and on the item: run on into
     * the clamp, its top and underside lay in the clamp's own and flickered.
     */
    static void arcArms(GameTestHelper helper) {
        for (String name : List.of("block/arc_furnace_electrodes", "block/arc_furnace_electrodes_item")) {
            List<double[][]> clamps = new ArrayList<>();
            List<double[][]> arms = new ArrayList<>();
            for (JsonElement e : model(name).getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                double[][] box = {xyz(el, "from"), xyz(el, "to")};
                if (el.get("name").getAsString().equals("clamp")) {
                    clamps.add(box);
                } else if (el.get("name").getAsString().equals("arm")) {
                    arms.add(box);
                }
            }
            check(helper, arms.size() == 3 && clamps.size() == 3, name + ": three arms and three clamps");
            for (int i = 0; i < 3; i++) {
                check(helper, arms.get(i)[1][2] == clamps.get(i)[0][2], name + ": arm " + i + " ends at its clamp's face: "
                        + arms.get(i)[1][2] + " / " + clamps.get(i)[0][2]);
            }
        }
        helper.succeed();
    }

    /** A lone catwalk rails all four sides; one beside it, and a wall, leave theirs open. */
    static void catwalk(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        place(helper, pos, TecBlocks.CATWALK.get().defaultBlockState());
        BlockState lone = helper.getBlockState(pos);
        check(helper, lone.getValue(CatwalkBlock.NORTH) && lone.getValue(CatwalkBlock.EAST) && lone.getValue(CatwalkBlock.SOUTH)
                && lone.getValue(CatwalkBlock.WEST), "a lone catwalk rails every side");
        place(helper, pos.east(), TecBlocks.CATWALK.get().defaultBlockState());
        helper.setBlock(pos.north(), Blocks.STONE);
        BlockState joined = helper.getBlockState(pos);
        check(helper, !joined.getValue(CatwalkBlock.EAST), "open toward the next catwalk");
        check(helper, !joined.getValue(CatwalkBlock.NORTH), "open toward a wall");
        check(helper, joined.getValue(CatwalkBlock.SOUTH) && joined.getValue(CatwalkBlock.WEST), "railed where it would be fallen from");
        check(helper, joined.getValue(CatwalkBlock.POST_SW) && !joined.getValue(CatwalkBlock.POST_SE),
                "a post where its rails meet, none where its rail runs on into the next one's");
        // made an L: the catwalk at its bend stands the post its neighbours' rails end at, on its inside corner
        place(helper, pos.east().south(), TecBlocks.CATWALK.get().defaultBlockState());
        BlockState bend = helper.getBlockState(pos.east());
        check(helper, bend.getValue(CatwalkBlock.POST_SW) && bend.getValue(CatwalkBlock.POST_NE), "posts at an L's inside and outside corners");
        check(helper, !helper.getBlockState(pos).getValue(CatwalkBlock.POST_SE), "and no second post beside the inside one");
        helper.succeed();
    }

    /**
     * An H-beam's shape: lying, as tall as its block, its flanges twelve pixels wide; the box round its H, so a look at
     * its open side between the flanges stops on it (beams set side by side); its state holds its axis (rotating a lying
     * one swaps x and z).
     */
    static void hBeam(GameTestHelper helper) {
        BlockState lying = TecBlocks.H_BEAM.get().defaultBlockState().setValue(dev.nooktech.deco.HBeamBlock.AXIS, Direction.Axis.X);
        check(helper, lying.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90).getValue(dev.nooktech.deco.HBeamBlock.AXIS)
                == Direction.Axis.Z, "turned, a beam along x lies along z");
        helper.setBlock(new BlockPos(1, 1, 1), lying);
        var shape = helper.getBlockState(new BlockPos(1, 1, 1)).getShape(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)));
        check(helper, shape.max(Direction.Axis.Y) == 1.0 && shape.min(Direction.Axis.Y) == 0.0, "its flanges top and bottom");
        check(helper, shape.min(Direction.Axis.Z) == 2 / 16.0 && shape.max(Direction.Axis.Z) == 14 / 16.0, "twelve pixels wide");
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        var hit = shape.clip(new net.minecraft.world.phys.Vec3(at.getX() + 0.5, at.getY() + 0.3, at.getZ() - 1.0),
                new net.minecraft.world.phys.Vec3(at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.4), at);
        check(helper, hit != null && hit.getDirection() == Direction.NORTH, "a look at its open side stops on it: " + hit);
        helper.succeed();
    }

    /**
     * Beams meeting show how they are joined: a beam butted end on against a girder's open side frames into it (a fin
     * plate, the girder's side joint set by how the beam lies); one against a column's open side likewise; a beam whose end
     * butts on a column's flange carries an end plate at that end; taken away, the joints go; a Primed H-Beam joins as one.
     */
    static void hBeamJoints(GameTestHelper helper) {
        BlockState beam = TecBlocks.H_BEAM.get().defaultBlockState();
        var axis = dev.nooktech.deco.HBeamBlock.AXIS;
        BlockPos girder = new BlockPos(1, 1, 1);
        helper.setBlock(girder, beam.setValue(axis, Direction.Axis.X));
        helper.setBlock(girder.south(), beam.setValue(axis, Direction.Axis.Z));
        check(helper, helper.getBlockState(girder).getValue(dev.nooktech.deco.HBeamBlock.SIDE_HI)
                == dev.nooktech.deco.HBeamBlock.Joint.ACROSS, "a beam framed into the girder's south side: " + helper.getBlockState(girder));
        check(helper, helper.getBlockState(girder).getValue(dev.nooktech.deco.HBeamBlock.SIDE_LO)
                == dev.nooktech.deco.HBeamBlock.Joint.NONE, "nothing at its north side");
        helper.setBlock(girder.south(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        check(helper, helper.getBlockState(girder).getValue(dev.nooktech.deco.HBeamBlock.SIDE_HI)
                == dev.nooktech.deco.HBeamBlock.Joint.NONE, "taken away, the joint goes");
        helper.setBlock(girder.north(), TecBlocks.PRIMED_H_BEAM.get().defaultBlockState().setValue(axis, Direction.Axis.Z));
        check(helper, helper.getBlockState(girder).getValue(dev.nooktech.deco.HBeamBlock.SIDE_LO)
                == dev.nooktech.deco.HBeamBlock.Joint.ACROSS, "a primed beam frames in as a plain one: " + helper.getBlockState(girder));

        BlockPos column = new BlockPos(3, 1, 3);
        BlockPos onFlange = column.south();
        helper.setBlock(onFlange, beam.setValue(axis, Direction.Axis.Z));
        helper.setBlock(column, beam);
        helper.setBlock(column.east(), beam.setValue(axis, Direction.Axis.X));
        check(helper, helper.getBlockState(column).getValue(dev.nooktech.deco.HBeamBlock.SIDE_HI)
                == dev.nooktech.deco.HBeamBlock.Joint.ALONG, "a girder framed into the column's web: " + helper.getBlockState(column));
        check(helper, helper.getBlockState(onFlange).getValue(dev.nooktech.deco.HBeamBlock.END_LO),
                "a girder butting on the column's flange carries an end plate: " + helper.getBlockState(onFlange));

        // laid across another, flange to flange: each shows the nuts bolting them
        BlockPos lower = new BlockPos(1, 1, 5);
        helper.setBlock(lower, beam.setValue(axis, Direction.Axis.X));
        helper.setBlock(lower.above(), beam.setValue(axis, Direction.Axis.Z));
        check(helper, helper.getBlockState(lower).getValue(dev.nooktech.deco.HBeamBlock.CROSS_HI), "the lower beam bolted at its top");
        BlockState upper = dev.nooktech.deco.HBeamBlock.fitted(helper.getBlockState(lower.above()), helper.getLevel(), helper.absolutePos(lower.above()));
        check(helper, upper.getValue(dev.nooktech.deco.HBeamBlock.CROSS_LO), "the upper beam bolted at its bottom");

        // a splice stays only while a beam runs on in line
        BlockPos run = new BlockPos(5, 1, 1);
        helper.setBlock(run, beam.setValue(axis, Direction.Axis.X).setValue(dev.nooktech.deco.HBeamBlock.SPLICE_HI, true));
        helper.setBlock(run.east(), beam.setValue(axis, Direction.Axis.X).setValue(dev.nooktech.deco.HBeamBlock.SPLICE_LO, true));
        check(helper, helper.getBlockState(run).getValue(dev.nooktech.deco.HBeamBlock.SPLICE_HI), "spliced to the beam in line");
        helper.setBlock(run.east(), beam.setValue(axis, Direction.Axis.Z));
        check(helper, !helper.getBlockState(run).getValue(dev.nooktech.deco.HBeamBlock.SPLICE_HI), "no beam in line, no splice");
        helper.succeed();
    }

    /**
     * An Arc Furnace shows it is burning: its lit model lays the door's sill slot again over the lit front at full light,
     * so it glows at night with or without its rig; with its rig and running, each electrode's foot glows (a part of its
     * blockstate for every facing): a skin round the rod's four sides a hair out from them, no top or bottom, from the
     * roof up past the cabinet's rim (so it shows at night from standing height), at full light, one texel a pixel, in a
     * texture of its own that the game animates - no opaque collar wider than the rod (it read as plastic cuffs); the
     * rod's joint stands clear over the glow. Its item's rig is shorter than the placed one's, and the inventory's view
     * keeps all of it inside the slot.
     */
    static void arcGlow(GameTestHelper helper) {
        JsonObject lit = model("block/arc_furnace_lit");
        boolean sill = false;
        for (JsonElement e : lit.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            JsonObject south = el.getAsJsonObject("faces").getAsJsonObject("south");
            if (el.has("light_emission") && el.get("light_emission").getAsInt() == 15 && south != null
                    && texture(lit, south).equals("nooktech:block/arc_furnace_front_lit")) {
                JsonArray uv = south.getAsJsonArray("uv");
                sill |= uv.get(1).getAsDouble() == 12 && uv.get(3).getAsDouble() == 13 && xyz(el, "from")[2] > 15;
            }
        }
        check(helper, sill, "the lit model lays the sill slot (row 12 of the lit front) over the front at full light");
        JsonArray parts = blockstate("arc_furnace").getAsJsonArray("multipart");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            boolean arc = false;
            for (JsonElement e : parts) {
                JsonObject when = e.getAsJsonObject().getAsJsonObject("when");
                arc |= when != null && when.get("facing").getAsString().equals(facing.getSerializedName())
                        && when.has("rig") && when.get("rig").getAsString().equals("true")
                        && when.has("running") && when.get("running").getAsString().equals("true")
                        && e.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString().equals("nooktech:block/arc_furnace_arc");
            }
            check(helper, arc, "facing " + facing + ", with its rig and running, the arc glows at the electrodes' feet");
        }
        JsonObject arc = model("block/arc_furnace_arc");
        JsonArray feet = arc.getAsJsonArray("elements");
        List<double[][]> rods = new ArrayList<>();
        for (JsonElement e : model("block/arc_furnace_electrodes").getAsJsonArray("elements")) {
            if (e.getAsJsonObject().get("name").getAsString().equals("electrode")) {
                rods.add(new double[][] {xyz(e.getAsJsonObject(), "from"), xyz(e.getAsJsonObject(), "to")});
            }
        }
        check(helper, feet.size() == 3 && rods.size() == 3, "a glowing foot on each of the three electrodes: " + feet.size());
        for (JsonElement e : feet) {
            JsonObject foot = e.getAsJsonObject();
            double[] f = xyz(foot, "from");
            double[] t = xyz(foot, "to");
            check(helper, foot.get("light_emission").getAsInt() == 15, "the glow at full light");
            check(helper, f[1] == 15 && t[1] >= 17 && t[1] <= 19, "from the roof up past the rim (16): " + f[1] + ".." + t[1]);
            JsonObject faces = foot.getAsJsonObject("faces");
            check(helper, faces.size() == 4 && !faces.has("up") && !faces.has("down"), "the rod's four sides only: " + faces.keySet());
            for (String side : faces.keySet()) {
                JsonObject face = faces.getAsJsonObject(side);
                JsonArray uv = face.getAsJsonArray("uv");
                check(helper, texture(arc, face).equals("nooktech:block/arc_electrode_heat"), "the glow's own texture: " + texture(arc, face));
                check(helper, Math.abs(uv.get(3).getAsDouble() - uv.get(1).getAsDouble() - (t[1] - f[1])) < 1.0E-6
                        && Math.abs(uv.get(2).getAsDouble() - uv.get(0).getAsDouble() - (t[0] - f[0])) < 0.2, "one texel a pixel: " + uv);
            }
            boolean onRod = false;
            for (double[][] rod : rods) {
                double out = rod[0][0] - f[0];
                onRod |= out > 0 && out <= 0.1 && Math.abs(t[0] - rod[1][0] - out) < 1.0E-6
                        && Math.abs(rod[0][2] - f[2] - out) < 1.0E-6 && Math.abs(t[2] - rod[1][2] - out) < 1.0E-6;
            }
            check(helper, onRod, "a hair out round an electrode, no collar: " + f[0] + "," + f[2]);
        }
        check(helper, SteelTests.class.getResource("/assets/nooktech/textures/block/arc_electrode_heat.png.mcmeta") != null,
                "the glow flickers (its texture animated)");
        BufferedImage heat = image("/assets/nooktech/textures/block/arc_electrode_heat.png");
        check(helper, heat != null && heat.getHeight() > heat.getWidth() && heat.getHeight() % heat.getWidth() == 0, "its frames one under another");
        // the rod's joint (its darkest row up the rod's side, rows 0..7 of arc_electrode, the top first) over the glow: the
        // rod's nine rows run from y 24 down to the roof
        BufferedImage rod = image("/assets/nooktech/textures/block/arc_electrode.png");
        int joint = 0;
        for (int y = 0; y < 8; y++) {
            joint = (rod.getRGB(1, y) & 0xFF) < (rod.getRGB(1, joint) & 0xFF) ? y : joint;
        }
        double jointFoot = 24 - joint - 1;
        check(helper, jointFoot >= xyz(feet.get(0).getAsJsonObject(), "to")[1], "the rod's joint clear over its glowing foot: " + jointFoot);
        // the item: its rig two pixels shorter, so the inventory can show it nearly as large as the other cabinets
        JsonObject item = model("block/arc_furnace_item");
        double top = 0;
        for (JsonElement e : item.getAsJsonArray("elements")) {
            top = Math.max(top, xyz(e.getAsJsonObject(), "to")[1]);
        }
        check(helper, top <= 22, "its item's rig shorter than the placed one's (24): " + top);
        JsonObject gui = model("item/arc_furnace").getAsJsonObject("display").getAsJsonObject("gui");
        double scale = gui.getAsJsonArray("scale").get(0).getAsDouble();
        check(helper, scale > 0.55, "its icon larger than the full rig let it be (0.535): " + scale);
        for (Vector3f corner : corners(item, gui)) {
            check(helper, Math.abs(corner.x) <= 8 && Math.abs(corner.y) <= 8, "its icon inside the slot: " + corner);
        }
        helper.succeed();
    }

    /**
     * An Arc Furnace's electrode feet glow raggedly, not in three flat bands of paint round each rod (cream, orange, rust:
     * a striped totem close up): in every frame of the heat sheet each of its three rows - the graphite going red, the
     * orange, the white-hot root - has more than one colour round the rod (its first ten columns, the rod's four faces
     * at 2.5 each), the foot row white-hot nearly all round, and the sheet opaque (its smaller mipmaps stay glow). The
     * tongue of heat goes round the rod from frame to frame: its hottest column in the top row is somewhere else in
     * each. Each rod's four faces take the sheet's columns in turn round it, and the three rods start at columns of
     * their own, so they neither show one face four times nor flicker as one.
     */
    static void arcHeat(GameTestHelper helper) {
        BufferedImage heat = image("/assets/nooktech/textures/block/arc_electrode_heat.png");
        int frames = heat.getHeight() / 16;
        check(helper, frames == 4, "four frames of heat: " + frames);
        List<Integer> tongues = new ArrayList<>();
        for (int f = 0; f < frames; f++) {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    check(helper, (heat.getRGB(x, f * 16 + y) >>> 24) == 255, "the heat sheet opaque at " + x + "," + (f * 16 + y));
                }
            }
            for (int row = 0; row < 3; row++) {
                List<Integer> colours = new ArrayList<>();
                for (int x = 0; x < 10; x++) {
                    int c = heat.getRGB(x, f * 16 + row) & 0xFFFFFF;
                    if (!colours.contains(c)) {
                        colours.add(c);
                    }
                }
                check(helper, colours.size() > 1, "frame " + f + ", row " + row + ": not one flat band round the rod");
            }
            int white = 0;
            int hottest = 0;
            for (int x = 0; x < 10; x++) {
                white += luma(heat.getRGB(x, f * 16 + 2)) >= 2000 ? 1 : 0;
                hottest = luma(heat.getRGB(x, f * 16)) > luma(heat.getRGB(hottest, f * 16)) ? x : hottest;
            }
            check(helper, white >= 7, "frame " + f + ": its foot white-hot nearly all round: " + white + " of 10");
            check(helper, !tongues.contains(hottest), "frame " + f + ": the tongue of heat gone on round the rod: column " + hottest);
            tongues.add(hottest);
        }
        List<Double> starts = new ArrayList<>();
        for (JsonElement e : model("block/arc_furnace_arc").getAsJsonArray("elements")) {
            JsonObject faces = e.getAsJsonObject().getAsJsonObject("faces");
            double first = faces.getAsJsonObject("north").getAsJsonArray("uv").get(0).getAsDouble();
            String[] round = {"north", "west", "south", "east"};
            for (int k = 0; k < 4; k++) {
                JsonArray uv = faces.getAsJsonObject(round[k]).getAsJsonArray("uv");
                check(helper, Math.abs(uv.get(0).getAsDouble() - (first + 2.5 * k)) < 1.0E-6 && uv.get(2).getAsDouble() <= 16,
                        "a rod's " + round[k] + " face takes the heat's next columns round it: " + uv);
            }
            check(helper, !starts.contains(first), "each rod's glow starts at a column of its own: " + first);
            starts.add(first);
        }
        helper.succeed();
    }

    /**
     * A catwalk's rails, posts and toe board are bare dark steel (DECISIONS: steel decoration has no paint), each post
     * capped in brass, the cap's top in mid brass (in the highlight, a flat yellow dot), the item's caps as wide as its
     * posts (wider, a '+' at the icon's size). In an item frame its item definition shows a model of its own: the deck
     * face out, its grating to the room and its railing's side up, cut to a stub along the deck's top edge - nothing more
     * than a pixel and a half off the deck, nothing lying across the grating - all of it inside the frame and out from
     * the wall: stood in three quarters, its railing went edge on from one side and face on from the other.
     */
    static void catwalkLook(GameTestHelper helper) {
        BufferedImage rail = image("/assets/nooktech/textures/block/catwalk_rail.png");
        check(helper, rail != null, "the rail's texture is there");
        for (int y = 0; y < rail.getHeight(); y++) {
            for (int x = 0; x < rail.getWidth(); x++) {
                int c = rail.getRGB(x, y);
                int r = c >> 16 & 0xFF, g = c >> 8 & 0xFF, b = c & 0xFF;
                int hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
                check(helper, hi <= 100 && hi - lo <= 16, "the rails bare dark steel, unpainted, at " + x + "," + y + ": " + Integer.toHexString(c));
            }
        }
        for (String name : List.of("block/catwalk_rail", "block/catwalk_post", "item/catwalk", "item/catwalk_framed")) {
            JsonObject m = model(name);
            int posts = 0;
            int caps = 0;
            for (JsonElement e : m.getAsJsonArray("elements")) {
                JsonObject post = e.getAsJsonObject();
                if (!post.get("name").getAsString().equals("post")) {
                    continue;
                }
                posts++;
                double[] pf = xyz(post, "from");
                double[] pt = xyz(post, "to");
                for (JsonElement c : m.getAsJsonArray("elements")) {
                    JsonObject cap = c.getAsJsonObject();
                    double[] cf = xyz(cap, "from");
                    double[] ct = xyz(cap, "to");
                    JsonObject up = cap.getAsJsonObject("faces").getAsJsonObject("up");
                    if (cap.get("name").getAsString().equals("post cap") && cf[1] == pt[1] && ct[1] <= 16
                            && cf[0] <= pf[0] && ct[0] >= pt[0] && cf[2] <= pf[2] && ct[2] >= pt[2]
                            && texture(m, up).equals("nookworks:block/brass_fitting")) {
                        // brass_fitting's rows 0..1 its highlight, 2..4 its mid
                        check(helper, up.getAsJsonArray("uv").get(1).getAsDouble() >= 2 && up.getAsJsonArray("uv").get(3).getAsDouble() <= 5,
                                name + ": a cap's top in mid brass: " + up.getAsJsonArray("uv"));
                        check(helper, !name.equals("item/catwalk") || (cf[0] == pf[0] && ct[0] == pt[0] && cf[2] == pf[2] && ct[2] == pt[2]),
                                "the item's caps as wide as its posts");
                        caps++;
                        break;
                    }
                }
            }
            check(helper, posts > 0 && caps == posts, name + ": every post capped in brass (" + caps + " of " + posts + ")");
        }
        // its item definition: vanilla's select on the display context, the framed model in a frame, the item model elsewhere
        JsonObject definition = DataTests.read("/assets/nooktech/items/catwalk.json").getAsJsonObject("model");
        check(helper, definition.get("type").getAsString().equals("minecraft:select")
                && definition.get("property").getAsString().equals("minecraft:display_context"), "its item chooses by where it is shown");
        boolean framed = false;
        for (JsonElement e : definition.getAsJsonArray("cases")) {
            JsonObject c = e.getAsJsonObject();
            JsonElement when = c.get("when");
            boolean fixedCase = when.isJsonArray() ? when.getAsJsonArray().contains(new com.google.gson.JsonPrimitive("fixed"))
                    : when.getAsString().equals("fixed");
            framed |= fixedCase && c.getAsJsonObject("model").get("model").getAsString().equals("nooktech:item/catwalk_framed");
        }
        check(helper, framed, "in an item frame, its framed model");
        check(helper, definition.getAsJsonObject("fallback").get("model").getAsString().equals("nooktech:item/catwalk"),
                "elsewhere (the inventory, the hand), its item model");
        // the framed model, as ItemFrameRenderer places it: its display, half size, turned half round, a pixel out from the wall
        JsonObject item = model("item/catwalk_framed");
        JsonObject fixed = item.getAsJsonObject("display").getAsJsonObject("fixed");
        for (Vector3f corner : corners(item, fixed)) {
            float out = 1 - corner.z * 0.5F;
            check(helper, out > 0.5F && out < 3, "in a frame, all of it off the board and none far out: " + out);
            check(helper, Math.abs(corner.x * 0.5F) <= 5 && Math.abs(corner.y * 0.5F) <= 5, "in a frame, inside its board: " + corner);
        }
        Vector3f up = transform(fixed, new Vector3f(0, 1, 0), false).normalize();
        Vector3f north = transform(fixed, new Vector3f(0, 0, -1), false).normalize();
        check(helper, -up.z > 0.99F, "in a frame, its grating face out to the room: " + up);
        check(helper, north.y > 0.99F, "in a frame, its railing's side up: " + north);
        boolean grating = false;
        for (JsonElement e : item.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            double[] f = xyz(el, "from");
            double[] t = xyz(el, "to");
            grating |= el.get("name").getAsString().equals("grating") && f[0] <= 1 && t[0] >= 15 && f[2] <= 1 && t[2] >= 15;
            check(helper, t[1] <= 3.5, "nothing more than a pixel and a half off the deck: " + el.get("name") + " to " + t[1]);
            check(helper, t[1] <= 2 || t[2] <= 1.75, "nothing over the deck but along its top edge: " + el.get("name"));
        }
        check(helper, grating, "the whole grating there");
        helper.succeed();
    }

    /** One of our models (its path under models/, without .json), from the mod's resources. */
    static JsonObject model(String path) {
        return DataTests.read("/assets/nooktech/models/" + path + ".json");
    }

    static JsonObject blockstate(String name) {
        return DataTests.read("/assets/nooktech/blockstates/" + name + ".json");
    }

    static BufferedImage image(String path) {
        try (InputStream in = SteelTests.class.getResourceAsStream(path)) {
            return in == null ? null : ImageIO.read(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }

    static double[] xyz(JsonObject element, String key) {
        JsonArray a = element.getAsJsonArray(key);
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    /** The texture a face names, followed through the model's own texture keys. */
    static String texture(JsonObject model, JsonObject face) {
        String ref = face.get("texture").getAsString();
        JsonObject textures = model.getAsJsonObject("textures");
        while (ref.startsWith("#") && textures.has(ref.substring(1))) {
            ref = textures.get(ref.substring(1)).getAsString();
        }
        return ref;
    }

    /** A point of a model (in pixels, from its middle) as a display transform scales, turns and moves it (ItemTransform). */
    static Vector3f transform(JsonObject display, Vector3f v, boolean move) {
        JsonArray r = display.getAsJsonArray("rotation");
        JsonArray s = display.getAsJsonArray("scale");
        JsonArray t = display.getAsJsonArray("translation");
        Vector3f out = new Vector3f(v).mul(s.get(0).getAsFloat(), s.get(1).getAsFloat(), s.get(2).getAsFloat());
        new Matrix3f().rotationXYZ((float) Math.toRadians(r.get(0).getAsFloat()), (float) Math.toRadians(r.get(1).getAsFloat()),
                (float) Math.toRadians(r.get(2).getAsFloat())).transform(out);
        return move ? out.add(t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat()) : out;
    }

    /** Every corner of a model's elements, in pixels from its middle, as {@code display} shows it. */
    static List<Vector3f> corners(JsonObject model, JsonObject display) {
        List<Vector3f> out = new ArrayList<>();
        for (JsonElement e : model.getAsJsonArray("elements")) {
            double[] f = xyz(e.getAsJsonObject(), "from");
            double[] t = xyz(e.getAsJsonObject(), "to");
            for (int i = 0; i < 8; i++) {
                Vector3f p = new Vector3f((float) ((i & 1) == 0 ? f[0] : t[0]) - 8, (float) ((i & 2) == 0 ? f[1] : t[1]) - 8,
                        (float) ((i & 4) == 0 ? f[2] : t[2]) - 8);
                out.add(transform(display, p, true));
            }
        }
        return out;
    }

    private SteelTests() {}

    /** The Tar Still's bottles set down as Nookworks' own (its {@code nookworks:placed_bottle} map), in their liquids' colours. */
    static void bottlesSetDown(GameTestHelper helper) {
        check(helper, dev.nookworks.decor.BottleLook.liquid(new ItemStack(TecFluids.COAL_TAR_BOTTLE.get())) == 0xFF1C1814,
                "a bottle of coal tar is set down, black");
        check(helper, dev.nookworks.decor.BottleLook.liquid(new ItemStack(TecFluids.CREOSOTE_OIL_BOTTLE.get())) == 0xFF3A3414,
                "a bottle of creosote oil is set down, olive brown");
        helper.succeed();
    }

    /**
     * A Cut Flower stood in a set-down bottle of coal tar, creosote oil or benzene is a Dead Twig at once, as in
     * Nookworks' oils and wood vinegar (their {@code nookworks:placed_bottle} entries' {@code "vase": "spoils"}; the user,
     * 2026-12-01, through Nookworks' session: 「tec側にもクレオソート瓶とかあるはずだから、矛盾なく機能するように仕様を合わせて」),
     * and none of them works experience's wonders on it.
     */
    static void bottlesSpoilFlowers(GameTestHelper helper) {
        List<ItemStack> bottles = List.of(new ItemStack(TecFluids.COAL_TAR_BOTTLE.get()),
                new ItemStack(TecFluids.CREOSOTE_OIL_BOTTLE.get()), new ItemStack(TecFluids.BENZENE_BOTTLE.get()));
        for (ItemStack bottle : bottles) {
            check(helper, dev.nookworks.decor.Vases.of(bottle) == dev.nookworks.decor.Vases.Water.SPOILS,
                    "a flower spoils in " + bottle + ", not " + dev.nookworks.decor.Vases.of(bottle));
        }
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, dev.nookworks.registry.ModBlocks.PLACED_BOTTLES.get().defaultBlockState()
                .setValue(dev.nookworks.decor.PlacedBottlesBlock.BOTTLES, bottles.size()));
        var set = helper.getBlockEntity(at, dev.nookworks.decor.PlacedBottlesBlockEntity.class);
        for (ItemStack bottle : bottles) {
            check(helper, set.add(bottle), "set down: " + bottle);
        }
        for (int place = 0; place < bottles.size(); place++) {
            set.putFlower(place, dev.nookworks.decor.CutFlowers.of(Items.POPPY), 0);
            ItemStack stands = set.flower(place);
            check(helper, stands.is(dev.nookworks.registry.ModItems.DEAD_TWIG.get()),
                    "a poppy in " + set.bottle(place) + " is a twig at once: " + stands);
        }
        check(helper, !set.wonder(net.minecraft.util.RandomSource.create(7), 1, () -> true),
                "nothing in tar, creosote or benzene changes unseen, as in experience");
        helper.succeed();
    }
}
