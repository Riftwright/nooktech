package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;
import static dev.nooktech.gametest.TecGameTests.testAlone;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.compat.jei.ProcessCategory;
import dev.nooktech.compat.jei.TecInfoPages;
import dev.nooktech.machine.Renewables;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.quench.BrineSalting;
import dev.nooktech.quench.SteelQuenching;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.SinterMachineBlockEntity;
import dev.nookworks.machine.CrushingRecipe;
import dev.nookworks.recycling.CompressorBlockEntity;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * 0.3.0's materials (DECISIONS, "0.3.0's content"): what Nookworks' Crusher and Compressor make of the steelworks' things
 * and what each is for - Slag Powder as bone meal, Coke Breeze in the Sinter Machine, Iron Pellets in the Blast Furnace,
 * Briquettes in a furnace, Graphite pressed into a Diamond under a velarium gear - and steel quenched in brine.
 */
final class MaterialTests {
    static void register() {
        test("the_crusher_grinds_slag_coke_and_coal_for_the_steelworks_not_scrap", MaterialTests::crushed);
        test("the_compressor_presses_nine_iron_dust_into_nine_iron_pellets", 200,
                helper -> RenewableTests.pressed(helper, TecItems.IRON_DUST.get(), TecItems.IRON_PELLETS.get(), 9));
        test("the_compressor_presses_nine_coal_dust_into_nine_briquettes", 200,
                helper -> RenewableTests.pressed(helper, TecItems.COAL_DUST.get(), TecItems.BRIQUETTE.get(), 9));
        test("the_compressor_presses_sixteen_graphite_into_a_diamond_only_under_a_velarium_gear", 300, MaterialTests::diamond);
        test("the_compressor_takes_no_graphite_without_a_velarium_gear", 100, MaterialTests::noDiamond);
        test("a_briquette_burns_longer_than_coal", MaterialTests::briquette);
        test("slag_powder_grows_a_crop_as_bone_meal_does", MaterialTests::slagPowder);
        test("a_dispenser_fertilizes_with_slag_powder", 100, MaterialTests::slagDispensed);
        test("structure_a_blast_furnace_smelts_iron_pellets_fast_but_with_flux", 400, MaterialTests::pellets);
        test("the_sinter_machine_makes_a_third_sinter_with_coke_breeze", 400, MaterialTests::breeze);
        test("coke_breeze_shift_clicks_into_the_sinter_machine", MaterialTests::breezeShiftClick);
        test("a_steel_ingot_heats_red_hot_in_a_furnace_and_a_blast_furnace", MaterialTests::heated);
        test("iron_dust_smelts_into_an_iron_ingot_in_a_furnace_and_a_blast_furnace", MaterialTests::ironDust);
        test("salt_turns_a_cauldron_of_water_to_brine_a_salt_a_level", MaterialTests::brine);
        test("a_hopper_salts_a_cauldron_of_water_into_brine_a_salt_a_level_and_takes_nothing_else", 200, MaterialTests::hopperSalts);
        test("a_dispenser_salts_a_cauldron_of_water_a_salt_a_shot", 100, MaterialTests::dispenserSalts);
        test("a_cached_connection_finds_the_salting_as_a_cauldron_fills_and_loses_it_as_it_empties", MaterialTests::cachedSalting);
        test("a_hopper_quenches_red_hot_steel_in_brine_into_hardened_steel", 200, MaterialTests::hopperQuench);
        test("red_hot_steel_falling_into_brine_is_quenched_and_cooled_steel_is_not", 200, MaterialTests::fallenIn);
        test("brine_spends_exactly_one_level_a_quench", 200, MaterialTests::oneLevelAQuench);
        test("red_hot_steel_burns_a_bare_hand_and_is_dropped", MaterialTests::burns);
        if (TecGameTests.jei()) {
            test("jei_shows_the_new_pressings_breeze_batch_and_pellet_charge", MaterialTests::jei);
        }
        testAlone("brine_takes_no_salt_with_the_steelworks_off", 20, MaterialTests::brineOff);
        test("salt_kept_for_a_cauldron_goes_when_its_water_changes_or_it_is_broken", MaterialTests::staleSalt);
        test("a_client_agrees_to_salt_on_a_cauldron_part_salted_by_machine", MaterialTests::clientSalt);
        test("a_dispenser_dips_red_hot_steel_into_brine_and_waits_while_it_cannot", 100, MaterialTests::dispenserQuench);
        test("brine_refuses_red_hot_steel_while_the_container_under_it_is_full", MaterialTests::fullBelow);
        test("the_compressible_tag_holds_every_pressing", MaterialTests::compressible);
        test("slag_powder_has_a_jei_page_for_its_use", MaterialTests::slagPage);
    }

    private static void crushedTo(GameTestHelper helper, Item from, Item to, int count) {
        CrushingRecipe crushed = CrushingRecipe.of(new ItemStack(from));
        check(helper, crushed != null && crushed.output().is(to) && crushed.output().getCount() == count,
                from + " crushes to " + count + " " + to + ": " + (crushed == null ? null : crushed.output()));
    }

    static void crushed(GameTestHelper helper) {
        crushedTo(helper, TecItems.SLAG.get(), TecItems.SLAG_POWDER.get(), 2);
        crushedTo(helper, TecItems.COKE.get(), TecItems.COKE_BREEZE.get(), 1);
        // no Scrap: two a dust, in the Centrifuge (X09-1); the Crusher's map gives one for one at least
        check(helper, CrushingRecipe.of(new ItemStack(ModRecycling.SCRAP.get())) == null, "Scrap is not crushed to a dust");
        crushedTo(helper, Items.COAL, TecItems.COAL_DUST.get(), 1);
        // coal crushed to dust in place of Nookworks' coal-to-dye: the dust crafts into the dye, one for one
        var level = helper.getLevel();
        var dye = level.getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(new ItemStack(TecItems.COAL_DUST.get()))), level);
        check(helper, dye.isPresent() && dye.get().value().assemble(
                net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(new ItemStack(TecItems.COAL_DUST.get())))).is(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("black_dye"))),
                "a coal dust crafts into a black dye");
        helper.succeed();
    }

    /** A powered Compressor over a chest. */
    private static CompressorBlockEntity compressor(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModRecycling.COMPRESSOR.get());
        CompressorBlockEntity press = helper.getBlockEntity(pos, CompressorBlockEntity.class);
        helper.onEachTick(() -> press.energy().set(10_000));
        return press;
    }

    /** Twenty graphite under a velarium gear: a diamond for sixteen, four left waiting. */
    static void diamond(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        CompressorBlockEntity press = compressor(helper, pos);
        press.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        check(helper, press.canPlaceItem(0, new ItemStack(TecItems.GRAPHITE.get())), "with a velarium gear, it takes graphite");
        press.setItem(0, new ItemStack(TecItems.GRAPHITE.get(), 20));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.DIAMOND) == 1, "a diamond: " + countIn(chest, Items.DIAMOND));
            check(helper, press.getItem(0).getCount() == 20 - Renewables.GRAPHITE_PER_DIAMOND, "sixteen taken: " + press.getItem(0));
        });
    }

    /**
     * No gear, or a diamond one: no graphite goes in through its faces (a hopper's), and graphite put in by hand presses
     * nothing. A hand may put it in at its screen (its client is not told what is fitted, and judges as the machine does).
     */
    static void noDiamond(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        CompressorBlockEntity press = compressor(helper, pos);
        ItemStack graphite = new ItemStack(TecItems.GRAPHITE.get());
        check(helper, !press.canPlaceItemThroughFace(0, graphite, Direction.UP), "with no gear, no graphite through its faces");
        check(helper, press.canPlaceItem(0, graphite), "though a hand may put it in at its screen");
        // the screen says it waits for the gear by this rule (MachineScreenMixin: the fitting is a slot it is sent)
        check(helper, Renewables.gate(graphite) == Renewables.Gate.VELARIUM && !Renewables.gate(graphite).admits(ItemStack.EMPTY)
                && Renewables.gate(graphite).admits(new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()))
                && Renewables.gate(new ItemStack(Items.IRON_NUGGET)) == Renewables.Gate.NONE, "graphite asks for a velarium gear");
        press.getData(TecAttachments.UPGRADES.get()).setPart(new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, !press.canPlaceItemThroughFace(0, graphite, Direction.UP), "nor with a diamond gear");
        press.setItem(0, new ItemStack(TecItems.GRAPHITE.get(), 32));
        helper.runAfterDelay(80, () -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.DIAMOND) == 0 && press.getItem(0).getCount() == 32, "nothing pressed");
            helper.succeed();
        });
    }

    /** A briquette burns 1,920 ticks, a fifth longer than coal's 1,600; coke the 1,200 its notes give it. */
    static void briquette(GameTestHelper helper) {
        CookingFuel fuel = new ItemStack(TecItems.BRIQUETTE.get()).get(DataComponents.COOKING_FUEL);
        check(helper, fuel != null && fuel.burnTime().equals(new ResolvableInt.Constant(dev.nooktech.registry.TecFuels.BRIQUETTE_TICKS))
                && dev.nooktech.registry.TecFuels.BRIQUETTE_TICKS == 1600 * 6 / 5, "a briquette burns 1,920 ticks");
        check(helper, burns(Items.COAL, ContextIntProviders.COOKING_TIME_COAL), "coal 1,600");
        check(helper, burns(TecItems.COKE.get(), ContextIntProviders.COOKING_TIME_BOATS), "coke 1,200");
        helper.succeed();
    }

    private static boolean burns(Item item, net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider> time) {
        CookingFuel fuel = new ItemStack(item).get(DataComponents.COOKING_FUEL);
        return fuel != null && fuel.burnTime().equals(ResolvableInt.fromKey(time));
    }

    /** Wheat just sown, on farmland. */
    private static BlockPos sown(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.FARMLAND);
        helper.setBlock(pos, Blocks.WHEAT);
        return pos;
    }

    static void slagPowder(GameTestHelper helper) {
        BlockPos pos = sown(helper, new BlockPos(1, 2, 1));
        ItemStack powder = new ItemStack(TecItems.SLAG_POWDER.get(), 4);
        check(helper, dev.nooktech.steel.SlagPowderItem.applyBonemeal(powder, helper.getLevel(), helper.absolutePos(pos), null),
                "it fertilizes the wheat");
        check(helper, helper.getBlockState(pos).getValue(CropBlock.AGE) > 0, "the wheat grew");
        check(helper, powder.getCount() == 3, "a powder spent");
        helper.succeed();
    }

    static void slagDispensed(GameTestHelper helper) {
        BlockPos crop = sown(helper, new BlockPos(2, 2, 1));
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity dispenser = helper.getBlockEntity(at, DispenserBlockEntity.class);
        dispenser.setItem(0, new ItemStack(TecItems.SLAG_POWDER.get(), 4));
        helper.setBlock(at.below(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            check(helper, helper.getBlockState(crop).getValue(CropBlock.AGE) > 0, "the wheat grew");
            check(helper, dispenser.getItem(0).getCount() == 3, "a powder spent, not thrown: " + dispenser.getItem(0));
        });
    }

    /** Two pellets and a lump: two pig iron at sinter's pace; with no lump it says it wants one. */
    static void pellets(GameTestHelper helper) {
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, SteelTests.FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(SteelTests.FRONT, BlastFurnaceBlockEntity.class);
        furnace.setItem(BlastFurnaceBlockEntity.ORE, new ItemStack(TecItems.IRON_PELLETS.get(), 2));
        furnace.setItem(BlastFurnaceBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 2));
        check(helper, BlastFurnaceBlockEntity.fast(new ItemStack(TecItems.IRON_PELLETS.get()))
                && BlastFurnaceBlockEntity.fluxed(new ItemStack(TecItems.IRON_PELLETS.get())), "pellets are fast and take flux");
        helper.runAfterDelay(40, () -> {
            check(helper, furnace.machineStatus() == TecStatus.NO_FLUX, "no lump: " + furnace.machineStatus());
            check(helper, furnace.job() == dev.nookworks.machine.MachineTuning.time(BlastFurnaceBlockEntity.TICKS_SINTER), "sinter's pace");
            furnace.setItem(BlastFurnaceBlockEntity.FLUX, new ItemStack(TecItems.LIMESTONE_LUMP.get()));
        });
        helper.runAfterDelay(41, () -> helper.succeedWhen(() -> {
            check(helper, furnace.getItem(BlastFurnaceBlockEntity.PIG_IRON).getCount() == 2, "two pig iron of pellets");
            check(helper, furnace.fluxLeft() == BlastFurnaceBlockEntity.CHARGES_PER_LUMP - 2, "the lump fluxing them: " + furnace.fluxLeft());
        }));
    }

    /** Four iron dust, two limestone powder and one coke breeze: three sinter for the first batch, two for the second. */
    static void breeze(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.SINTER_MACHINE.get());
        SinterMachineBlockEntity machine = helper.getBlockEntity(pos, SinterMachineBlockEntity.class);
        check(helper, machine.canPlaceItem(SinterMachineBlockEntity.BREEZE, new ItemStack(TecItems.COKE_BREEZE.get())), "its breeze slot takes it");
        check(helper, !machine.canPlaceItem(SinterMachineBlockEntity.BREEZE, new ItemStack(TecItems.COKE.get())), "and not lump coke");
        machine.setItem(SinterMachineBlockEntity.IRON, new ItemStack(TecItems.IRON_DUST.get(), 4));
        machine.setItem(SinterMachineBlockEntity.LIMESTONE, new ItemStack(TecItems.LIMESTONE_POWDER.get(), 2));
        machine.setItem(SinterMachineBlockEntity.BREEZE, new ItemStack(TecItems.COKE_BREEZE.get(), 1));
        helper.onEachTick(() -> machine.energy().set(SinterMachineBlockEntity.CAPACITY));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.SINTER.get()) == 5, "three and two sinter: " + countIn(chest, TecItems.SINTER.get()));
            check(helper, machine.getItem(SinterMachineBlockEntity.BREEZE).isEmpty(), "the breeze burnt");
        });
    }

    /**
     * Coke Breeze shift-clicked from the inventory goes into the Sinter Machine's breeze slot, on the server's menu and the
     * client's stand-in alike (0.3.0's check: placed by hand it went in, shift-clicked it did not); iron dust and limestone
     * powder into theirs, and a whole stack moves.
     */
    static void breezeShiftClick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, TecBlocks.SINTER_MACHINE.get());
        SinterMachineBlockEntity machine = helper.getBlockEntity(pos, SinterMachineBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TecMachineMenu server = new TecMachineMenu(1, player.getInventory(), TecLayout.SINTER_MACHINE, machine.slots(), TecMachineMenu.data(machine), machine);
        check(helper, shiftClick(server, player, new ItemStack(TecItems.COKE_BREEZE.get(), 16)).isEmpty(), "the whole stack of breeze moved");
        check(helper, machine.getItem(SinterMachineBlockEntity.BREEZE).is(TecItems.COKE_BREEZE.get())
                && machine.getItem(SinterMachineBlockEntity.BREEZE).getCount() == 16, "into its breeze slot: " + machine.getItem(SinterMachineBlockEntity.BREEZE));
        shiftClick(server, player, new ItemStack(TecItems.IRON_DUST.get(), 4));
        shiftClick(server, player, new ItemStack(TecItems.LIMESTONE_POWDER.get(), 2));
        check(helper, machine.getItem(SinterMachineBlockEntity.IRON).getCount() == 4 && machine.getItem(SinterMachineBlockEntity.LIMESTONE).getCount() == 2,
                "dust and powder into theirs");
        TecMachineMenu client = new TecMachineMenu(2, player.getInventory(), TecLayout.SINTER_MACHINE,
                TecMachineMenu.clientSlots(TecLayout.SINTER_MACHINE, helper.getLevel().recipeAccess()),
                new net.minecraft.world.inventory.SimpleContainerData(64), null, helper.absolutePos(pos));
        check(helper, shiftClick(client, player, new ItemStack(TecItems.COKE_BREEZE.get(), 5)).isEmpty()
                && client.slots.get(SinterMachineBlockEntity.BREEZE).getItem().getCount() == 5, "the client foresees the same move");
        helper.succeed();
    }

    /** Shift-clicks {@code stack} from the player's first inventory slot as the game does, and returns what stayed there. */
    private static ItemStack shiftClick(TecMachineMenu menu, Player player, ItemStack stack) {
        Slot from = menu.slots.stream().filter(slot -> slot.container == player.getInventory()).findFirst().orElseThrow();
        from.set(stack);
        ItemStack moved = menu.quickMoveStack(player, from.index);
        while (!moved.isEmpty() && ItemStack.isSameItem(from.getItem(), moved)) {
            moved = menu.quickMoveStack(player, from.index);
        }
        return from.remove(from.getItem().getCount());
    }

    /** A steel ingot in a furnace's and a blast furnace's recipes: a red-hot one, stamped, at 200 ticks; a hot one does not heat. */
    static void heated(GameTestHelper helper) {
        var level = helper.getLevel();
        SingleRecipeInput steel = new SingleRecipeInput(new ItemStack(TecItems.STEEL_INGOT.get()));
        for (RecipeType<?> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
            @SuppressWarnings("unchecked")
            var found = level.recipeAccess().getRecipeFor((RecipeType<net.minecraft.world.item.crafting.AbstractCookingRecipe>) type, steel, level);
            check(helper, found.isPresent(), "a steel ingot heats in " + type);
            ItemStack out = found.get().value().assemble(steel);
            check(helper, out.is(TecItems.RED_HOT_STEEL_INGOT.get()) && out.has(ModDataComponents.HEATED_AT.get()), "red-hot, stamped: " + out);
            check(helper, found.get().value().cookingTime() == 200, "200 ticks: " + found.get().value().cookingTime());
        }
        helper.succeed();
    }

    /** Iron Dust smelts into one Iron Ingot in a furnace (200 ticks) and a blast furnace (100), as raw iron does. */
    static void ironDust(GameTestHelper helper) {
        var level = helper.getLevel();
        SingleRecipeInput dust = new SingleRecipeInput(new ItemStack(TecItems.IRON_DUST.get()));
        for (RecipeType<?> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
            @SuppressWarnings("unchecked")
            var found = level.recipeAccess().getRecipeFor((RecipeType<net.minecraft.world.item.crafting.AbstractCookingRecipe>) type, dust, level);
            check(helper, found.isPresent(), "iron dust smelts in " + type);
            ItemStack out = found.get().value().assemble(dust);
            check(helper, out.is(Items.IRON_INGOT) && out.getCount() == 1, "into one iron ingot: " + out);
            int ticks = type == RecipeType.SMELTING ? 200 : 100;
            check(helper, found.get().value().cookingTime() == ticks, ticks + " ticks: " + found.get().value().cookingTime());
        }
        helper.succeed();
    }

    static void brine(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        ItemStack two = new ItemStack(ModItems.SALT.get(), 2);
        check(helper, !SteelQuenching.salt(helper.getLevel(), helper.absolutePos(pos), player, two), "two salt do not salt three levels");
        check(helper, two.getCount() == 2 && helper.getBlockState(pos).is(Blocks.WATER_CAULDRON), "nothing spent");
        ItemStack salt = new ItemStack(ModItems.SALT.get(), 5);
        check(helper, SteelQuenching.salt(helper.getLevel(), helper.absolutePos(pos), player, salt), "three salt do");
        check(helper, helper.getBlockState(pos).is(TecBlocks.BRINE_CAULDRON.get())
                && helper.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL) == 3, "brine, three levels");
        check(helper, salt.getCount() == 2, "three salt spent: " + salt.getCount());
        helper.succeed();
    }

    /**
     * A hopper over a full cauldron of water, a cobblestone and five Salt in it: three salt go in, one at a time, and the
     * water is brine of three levels; the cobblestone and two salt stay in the hopper. A hopper with one salt over a
     * cauldron of two levels: the salt goes in and is kept, the water still water; a hand then needs only one more.
     */
    static void hopperSalts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        helper.setBlock(pos.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopper = helper.getBlockEntity(pos.above(), HopperBlockEntity.class);
        hopper.setItem(0, new ItemStack(Items.COBBLESTONE));
        hopper.setItem(1, new ItemStack(ModItems.SALT.get(), 5));

        BlockPos part = new BlockPos(4, 2, 1);
        helper.setBlock(part, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        helper.setBlock(part.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity one = helper.getBlockEntity(part.above(), HopperBlockEntity.class);
        one.setItem(0, new ItemStack(ModItems.SALT.get()));
        BlockPos partAt = helper.absolutePos(part);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    check(helper, helper.getBlockState(pos).is(TecBlocks.BRINE_CAULDRON.get())
                            && helper.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL) == 3, "brine, three levels: " + helper.getBlockState(pos));
                    check(helper, one.isEmpty(), "the one salt went in");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    check(helper, hopper.getItem(0).is(Items.COBBLESTONE) && hopper.getItem(1).getCount() == 2, "the cobblestone and two salt stay: "
                            + hopper.getItem(0) + ", " + hopper.getItem(1));
                    check(helper, helper.getBlockState(part).is(Blocks.WATER_CAULDRON) && BrineSalting.dissolved(helper.getLevel(), partAt) == 1
                            && BrineSalting.wanted(helper.getLevel(), partAt) == 1, "one salt in two levels: kept, still water");
                    ItemStack hand = new ItemStack(ModItems.SALT.get());
                    check(helper, SteelQuenching.salt(helper.getLevel(), partAt, helper.makeMockPlayer(GameType.SURVIVAL), hand) && hand.isEmpty()
                            && helper.getBlockState(part).is(TecBlocks.BRINE_CAULDRON.get())
                            && helper.getBlockState(part).getValue(LayeredCauldronBlock.LEVEL) == 2, "a hand gives the one still short");
                    check(helper, BrineSalting.dissolved(helper.getLevel(), partAt) == 0, "nothing kept for it once brine");
                })
                .thenSucceed();
    }

    /**
     * A connection kept to an empty cauldron (as a Long Hopper's outlet keeps one) finds nothing there; filled with water,
     * it finds the cauldron takes Salt and nothing else; emptied, it loses it again (Nookworks' oil bath's way).
     */
    static void cachedSalting(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
        var cache = net.neoforged.neoforge.capabilities.BlockCapabilityCache.create(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                level, pos, Direction.UP);
        check(helper, cache.getCapability() == null, "an empty cauldron takes no items");
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        var salting = cache.getCapability();
        check(helper, salting != null && salting.isValid(0, net.neoforged.neoforge.transfer.item.ItemResource.of(ModItems.SALT.get()))
                && !salting.isValid(0, net.neoforged.neoforge.transfer.item.ItemResource.of(Items.COBBLESTONE)), "filled with water, it takes salt only");
        level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
        check(helper, cache.getCapability() == null, "and emptied, loses it again");
        helper.succeed();
    }

    /**
     * A dispenser facing a cauldron of two levels of water, four Salt in it: a shot puts a salt in (not thrown), the water
     * still water; a second shot makes it brine of two levels.
     */
    static void dispenserSalts(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos pos = new BlockPos(2, 2, 1);
        helper.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity dispenser = helper.getBlockEntity(at, DispenserBlockEntity.class);
        dispenser.setItem(0, new ItemStack(ModItems.SALT.get(), 4));
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(at.below(), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> check(helper, dispenser.getItem(0).getCount() == 3, "a shot: " + dispenser.getItem(0)))
                .thenExecute(() -> {
                    check(helper, helper.getBlockState(pos).is(Blocks.WATER_CAULDRON)
                            && BrineSalting.dissolved(helper.getLevel(), helper.absolutePos(pos)) == 1, "a salt in, still water");
                    check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "nothing thrown");
                    helper.setBlock(at.below(), Blocks.AIR);
                })
                .thenIdle(5)
                .thenExecute(() -> helper.setBlock(at.below(), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> check(helper, helper.getBlockState(pos).is(TecBlocks.BRINE_CAULDRON.get())
                        && helper.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL) == 2, "brine of two levels: " + helper.getBlockState(pos)))
                .thenExecute(() -> check(helper, dispenser.getItem(0).getCount() == 2, "two salt spent: " + dispenser.getItem(0)))
                .thenSucceed();
    }

    private static ItemStack hot(GameTestHelper helper) {
        return SteelQuenching.stamp(new ItemStack(TecItems.RED_HOT_STEEL_INGOT.get()), helper.getLevel().getGameTime());
    }

    private static BlockPos brineOverChest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.BRINE_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        return pos;
    }

    /** Two red-hot ingots by hopper: two Hardened Steel in the chest under the cauldron, two levels spent. */
    static void hopperQuench(GameTestHelper helper) {
        BlockPos pos = brineOverChest(helper, new BlockPos(1, 2, 1));
        helper.setBlock(pos.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopper = helper.getBlockEntity(pos.above(), HopperBlockEntity.class);
        hopper.setItem(0, hot(helper));
        hopper.setItem(1, hot(helper));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.HARDENED_STEEL.get()) == 2, "two hardened steel: " + countIn(chest, TecItems.HARDENED_STEEL.get()));
            check(helper, helper.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL) == 1, "two levels of brine spent");
        });
    }

    /** One dropped in hot comes out hardened; one dropped in cooled comes out a plain ingot and spends no brine. */
    static void fallenIn(GameTestHelper helper) {
        BlockPos pos = brineOverChest(helper, new BlockPos(1, 2, 1));
        BlockPos at = helper.absolutePos(pos);
        ItemStack cold = new ItemStack(TecItems.RED_HOT_STEEL_INGOT.get());
        cold.set(ModDataComponents.HEATED_AT.get(), helper.getLevel().getGameTime() - SteelQuenching.HOT_TICKS - 1);
        check(helper, SteelQuenching.dip(helper.getLevel(), at, cold), "a cooled one goes in");
        ItemEntity item = new ItemEntity(helper.getLevel(), at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5, hot(helper), 0, 0, 0);
        helper.getLevel().addFreshEntity(item);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.HARDENED_STEEL.get()) == 1, "the hot one hardened");
            check(helper, countIn(chest, TecItems.STEEL_INGOT.get()) == 1, "the cooled one a plain ingot");
            check(helper, helper.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL) == 2, "one level spent, for the hot one");
            check(helper, !item.isAlive(), "the dropped ingot gone into the brine");
        });
    }

    /**
     * A quench spends one level of brine, never more (0.3.0's check found a full cauldron empty after a few): dipped one at
     * a time a full cauldron goes 3, 2, 1 and empty, and takes no fourth; with nothing under it the hardened steel thrown
     * onto its rim falls back in and spends nothing; a stack of four hot ingots dropped in at once quenches three - a level
     * each, so the cauldron is empty - and the fourth lies in the empty cauldron unquenched.
     */
    static void oneLevelAQuench(GameTestHelper helper) {
        BlockPos pos = brineOverChest(helper, new BlockPos(1, 2, 1));
        BlockPos at = helper.absolutePos(pos);
        for (int level = 2; level >= 0; level--) {
            check(helper, SteelQuenching.dip(helper.getLevel(), at, hot(helper)), "a hot ingot goes in at level " + (level + 1));
            BlockState state = helper.getBlockState(pos);
            check(helper, level == 0 ? state.is(Blocks.CAULDRON) : state.is(TecBlocks.BRINE_CAULDRON.get()) && state.getValue(LayeredCauldronBlock.LEVEL) == level,
                    "one level spent: " + state);
        }
        check(helper, !SteelQuenching.dip(helper.getLevel(), at, hot(helper)), "an empty cauldron takes no fourth");
        // on the rim: no container under it
        BlockPos rim = new BlockPos(3, 2, 1);
        helper.setBlock(rim.below(), Blocks.STONE);
        helper.setBlock(rim, TecBlocks.BRINE_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        check(helper, SteelQuenching.dip(helper.getLevel(), helper.absolutePos(rim), hot(helper)), "quenched with nothing under it");
        // a stack of four dropped in at once
        BlockPos heap = brineOverChest(helper, new BlockPos(5, 2, 1));
        BlockPos heapAt = helper.absolutePos(heap);
        ItemStack four = hot(helper);
        four.setCount(4);
        ItemEntity item = new ItemEntity(helper.getLevel(), heapAt.getX() + 0.5, heapAt.getY() + 0.9, heapAt.getZ() + 0.5, four, 0, 0, 0);
        helper.getLevel().addFreshEntity(item);
        helper.runAfterDelay(40, () -> {
            check(helper, helper.getBlockState(rim).is(TecBlocks.BRINE_CAULDRON.get()) && helper.getBlockState(rim).getValue(LayeredCauldronBlock.LEVEL) == 2,
                    "the rim's cauldron spent one level, its hardened steel fallen back in spends none: " + helper.getBlockState(rim));
            ChestBlockEntity chest = helper.getBlockEntity(heap.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, TecItems.HARDENED_STEEL.get()) == 3, "three of the four quenched: " + countIn(chest, TecItems.HARDENED_STEEL.get()));
            check(helper, helper.getBlockState(heap).is(Blocks.CAULDRON), "a level each: the cauldron empty");
            check(helper, item.isAlive() && item.getItem().getCount() == 1, "the fourth lies in it unquenched: " + item.getItem());
            helper.succeed();
        });
    }

    /** In a survival player's inventory a hot ingot hurts them and is dropped; on the ground it is not picked up. */
    static void burns(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, hot(helper));
        ItemStack stack = player.getInventory().getItem(0);
        float health = player.getHealth();
        stack.getItem().inventoryTick(stack, helper.getLevel(), player, null);
        check(helper, stack.isEmpty() && player.getInventory().countItem(TecItems.RED_HOT_STEEL_INGOT.get()) == 0, "dropped");
        check(helper, player.getHealth() < health, "burnt: " + player.getHealth());
        check(helper, SteelQuenching.isHot(hot(helper), helper.getLevel().getGameTime()), "a fresh one is hot");
        check(helper, SteelQuenching.cooled(hot(helper)).is(TecItems.STEEL_INGOT.get()), "cooled, a steel ingot");
        helper.succeed();
    }

    static void jei(GameTestHelper helper) {
        check(helper, ProcessCategory.sinter().size() == 2 && ProcessCategory.sinter().get(1).outputs().getFirst().getCount() == 3,
                "the Sinter Machine's page shows the breeze batch of three");
        check(helper, ProcessCategory.blastFurnace().stream().anyMatch(r -> r.inputs().getFirst().getFirst().is(TecItems.IRON_PELLETS.get())
                && r.inputs().size() == 3 && r.ticks() == BlastFurnaceBlockEntity.TICKS_SINTER), "the Blast Furnace's page, pellets with flux at sinter's pace");
        check(helper, Renewables.pressings().get(TecItems.GRAPHITE.get()).takes() == 16
                && Renewables.pressings().get(TecItems.GRAPHITE.get()).gate() == Renewables.Gate.VELARIUM,
                "graphite: sixteen, under a velarium gear");
        check(helper, Renewables.pressings().get(TecItems.HARDENED_STEEL.get()).takes() == 9
                && Renewables.pressings().get(TecItems.HARDENED_STEEL.get()).gate() == Renewables.Gate.NETHERITE
                && Renewables.pressings().get(TecItems.HARDENED_STEEL.get()).result().is(TecItems.FORGED_ROTOR.get()),
                "Hardened Steel: nine to a Forged Rotor, under a netherite gear or better");
        check(helper, ProcessCategory.pressing().stream().anyMatch(r -> r.outputs().getFirst().is(TecItems.FORGED_ROTOR.get())
                && r.note().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals("jei.nooktech.note.netherite_gear")), "JEI's Compressor page notes the rotor's gear");
        helper.succeed();
    }

    /**
     * With the steelworks switched off brine is not made (it is that part's, for its Hardened Steel): a cauldron of water
     * offers pipes and hoppers no salting, Salt in a hand does nothing to it, and a dispenser throws Salt out as it did
     * before the add-on - nothing kept for the cauldron, still water.
     */
    static void brineOff(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = new BlockPos(2, 2, 1);
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        BlockPos water = helper.absolutePos(pos);
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            check(helper, level.getCapability(Capabilities.Item.BLOCK, water, Direction.UP) == null, "no salting by pipe or hopper");
            ItemStack hand = new ItemStack(ModItems.SALT.get(), 3);
            check(helper, SteelQuenching.salt(helper.getBlockState(pos), level, water, helper.makeMockPlayer(GameType.SURVIVAL), hand, false)
                    != InteractionResult.SUCCESS && hand.getCount() == 3, "a hand's Salt does nothing: " + hand);
            check(helper, SteelQuenching.salt(helper.getBlockState(pos), level, water, helper.makeMockPlayer(GameType.SURVIVAL), hand, true)
                    != InteractionResult.SUCCESS, "nor on the client");
            DispenserBlockEntity dispenser = helper.getBlockEntity(at, DispenserBlockEntity.class);
            ItemStack shot = new ItemStack(ModItems.SALT.get(), 4);
            BlockSource source = new BlockSource(level, helper.absolutePos(at), helper.getBlockState(at), dispenser);
            ItemStack left = DispenseBehavior.dispense(shot.get(DataComponents.DISPENSE_BEHAVIOR).value(), source, shot);
            check(helper, left.getCount() == 3, "the dispenser spends a salt: " + left);
            check(helper, helper.getEntities(EntityTypes.ITEM).stream().anyMatch(item -> item.getItem().is(ModItems.SALT.get())),
                    "thrown out, as before the add-on");
            check(helper, helper.getBlockState(pos).is(Blocks.WATER_CAULDRON) && !BrineSalting.kept(level, water), "still water, nothing kept for it");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, level.getCapability(Capabilities.Item.BLOCK, water, Direction.UP) != null, "the part on again, it takes salt by pipe");
        helper.succeed();
    }

    /** One salt by pipe into {@code pos} (absolute): whether it went in. */
    private static boolean pipeSalt(GameTestHelper helper, BlockPos pos) {
        try (Transaction transaction = Transaction.openRoot()) {
            if (BrineSalting.handler(helper.getLevel(), pos).insert(ItemResource.of(ModItems.SALT.get()), 1, transaction) == 1) {
                transaction.commit();
                return true;
            }
        }
        return false;
    }

    /**
     * Salt kept for a cauldron short of brine is let go once the cauldron is no longer water of that level: a level taken
     * out, or the cauldron broken and another set there and filled to the same level - that one starts with none. So
     * nothing is kept for a cauldron that is gone (the saved list grew for ever).
     */
    static void staleSalt(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos pos = helper.absolutePos(rel);
        BlockState three = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
        level.setBlockAndUpdate(pos, three);
        check(helper, pipeSalt(helper, pos) && BrineSalting.kept(level, pos) && BrineSalting.dissolved(level, pos) == 1, "a salt kept for it");
        level.setBlockAndUpdate(pos, three.setValue(LayeredCauldronBlock.LEVEL, 2));
        check(helper, !BrineSalting.kept(level, pos), "a level taken out: let go");
        level.setBlockAndUpdate(pos, three);
        check(helper, pipeSalt(helper, pos) && pipeSalt(helper, pos) && BrineSalting.dissolved(level, pos) == 2, "two salt kept for a full one");
        level.destroyBlock(pos, false);
        check(helper, !BrineSalting.kept(level, pos), "broken: let go");
        level.setBlockAndUpdate(pos, three);
        check(helper, BrineSalting.dissolved(level, pos) == 0 && BrineSalting.wanted(level, pos) == 3, "a new cauldron there starts with none");
        // one gone stale without a neighbour update (set with no flags) is let go when it is read
        check(helper, pipeSalt(helper, pos) && BrineSalting.kept(level, pos), "a salt kept again");
        level.setBlock(pos, three.setValue(LayeredCauldronBlock.LEVEL, 1), 0);
        check(helper, BrineSalting.dissolved(level, pos) == 0 && !BrineSalting.kept(level, pos), "a quiet change: let go once read");
        helper.succeed();
    }

    /**
     * A client cannot see the salt a machine put in, so it agrees to Salt in a hand however much the cauldron still wants,
     * leaving the rest to the server: a cauldron of three with two salt in it by pipe, one Salt in hand - the client
     * agrees, the server salts it to brine with that one.
     */
    static void clientSalt(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos pos = helper.absolutePos(rel);
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        check(helper, pipeSalt(helper, pos) && pipeSalt(helper, pos), "two salt in by pipe");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack one = new ItemStack(ModItems.SALT.get());
        check(helper, SteelQuenching.salt(helper.getBlockState(rel), level, pos, player, one, true) == InteractionResult.SUCCESS && one.getCount() == 1,
                "the client agrees, and spends nothing itself");
        check(helper, SteelQuenching.salt(helper.getBlockState(rel), level, pos, player, one, false) == InteractionResult.SUCCESS && one.isEmpty()
                && helper.getBlockState(rel).is(TecBlocks.BRINE_CAULDRON.get()), "the server salts it with the one still short");
        helper.succeed();
    }

    /** A chest filled to the brim with cobblestone. */
    private static void fill(ChestBlockEntity chest) {
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
    }

    /**
     * A dispenser facing brine over a full chest keeps its red-hot ingot (waits, throws nothing, spends no brine); one
     * facing brine over an empty chest dips it: Hardened Steel in the chest, a level spent, the dispenser empty.
     */
    static void dispenserQuench(GameTestHelper helper) {
        BlockPos waitAt = new BlockPos(1, 2, 1);
        BlockPos waitBrine = brineOverChest(helper, new BlockPos(2, 2, 1));
        fill(helper.getBlockEntity(waitBrine.below(), ChestBlockEntity.class));
        BlockPos dipAt = new BlockPos(1, 2, 4);
        BlockPos dipBrine = brineOverChest(helper, new BlockPos(2, 2, 4));
        for (BlockPos at : List.of(waitAt, dipAt)) {
            helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
            helper.getBlockEntity(at, DispenserBlockEntity.class).setItem(0, hot(helper));
        }
        DispenserBlockEntity waiting = helper.getBlockEntity(waitAt, DispenserBlockEntity.class);
        DispenserBlockEntity dipping = helper.getBlockEntity(dipAt, DispenserBlockEntity.class);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(waitAt.below(), Blocks.REDSTONE_BLOCK);
                    helper.setBlock(dipAt.below(), Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> check(helper, dipping.isEmpty(), "the dipping one fired: " + dipping.getItem(0)))
                .thenIdle(5)
                .thenExecute(() -> {
                    ChestBlockEntity chest = helper.getBlockEntity(dipBrine.below(), ChestBlockEntity.class);
                    check(helper, countIn(chest, TecItems.HARDENED_STEEL.get()) == 1, "dipped: hardened steel in the chest");
                    check(helper, helper.getBlockState(dipBrine).getValue(LayeredCauldronBlock.LEVEL) == 2, "a level spent");
                    check(helper, waiting.getItem(0).is(TecItems.RED_HOT_STEEL_INGOT.get()), "the other waits with its ingot: " + waiting.getItem(0));
                    check(helper, helper.getBlockState(waitBrine).getValue(LayeredCauldronBlock.LEVEL) == 3, "its brine untouched");
                    check(helper, helper.getEntities(EntityTypes.ITEM).isEmpty(), "nothing thrown");
                })
                .thenSucceed();
    }

    /** Brine over a full chest takes no red-hot ingot (it would have nowhere to put the steel): none spent, none taken. */
    static void fullBelow(GameTestHelper helper) {
        BlockPos pos = brineOverChest(helper, new BlockPos(1, 2, 1));
        fill(helper.getBlockEntity(pos.below(), ChestBlockEntity.class));
        ItemStack ingot = hot(helper);
        check(helper, !SteelQuenching.dip(helper.getLevel(), helper.absolutePos(pos), ingot) && ingot.getCount() == 1, "refused, the ingot kept");
        check(helper, helper.getBlockState(pos).getValue(LayeredCauldronBlock.LEVEL) == 3, "no brine spent");
        helper.getBlockEntity(pos.below(), ChestBlockEntity.class).setItem(0, ItemStack.EMPTY);
        check(helper, SteelQuenching.dip(helper.getLevel(), helper.absolutePos(pos), ingot) && ingot.isEmpty(), "with room again, taken");
        helper.succeed();
    }

    /**
     * Nookworks' tag of what its Compressor takes lists every pressing of the add-on's (machine.Renewables), Hardened Steel
     * for the Forged Rotor among them, as its own test of the tags against the machines asks.
     */
    static void compressible(GameTestHelper helper) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("nookworks", "compressible"));
        List<Item> missing = new ArrayList<>();
        for (Item item : Renewables.pressings().keySet()) {
            if (!new ItemStack(item).is(tag)) {
                missing.add(item);
            }
        }
        check(helper, missing.isEmpty(), "pressed but not in #nookworks:compressible: " + missing);
        check(helper, new ItemStack(TecItems.HARDENED_STEEL.get()).is(tag), "Hardened Steel among them");
        helper.succeed();
    }

    /** Slag Powder's use - bone meal - is told on a JEI page of its own (the Crusher's page shows only how it is made). */
    static void slagPage(GameTestHelper helper) {
        List<String> pages = new ArrayList<>();
        TecInfoPages.each((item, key) -> {
            if (item == TecItems.SLAG_POWDER.get()) {
                pages.add(key);
            }
        });
        check(helper, pages.contains("slag_powder") && TecInfoPages.keys().contains("slag_powder"), "its page: " + pages);
        helper.succeed();
    }

    private MaterialTests() {}
}
