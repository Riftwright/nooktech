package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.Map;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.machine.Renewables;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecItems;
import dev.nookworks.experience.Move;
import dev.nookworks.machine.CrushingRecipe;
import dev.nookworks.mercury.StirringTankBlockEntity;
import dev.nookworks.recycling.CompressorBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** The stone of the depths made in play, and the sulfur it takes (machine.Renewables). */
final class RenewableTests {
    static void register() {
        test("the_compressor_presses_nine_cobblestone_into_five_cobbled_deepslate", 200,
                helper -> pressed(helper, Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, 5));
        test("the_compressor_presses_nine_nether_grit_into_nine_netherrack", 200,
                helper -> pressed(helper, ModItems.NETHER_GRIT.get(), Items.NETHERRACK, 9));
        test("the_compressor_presses_nine_end_gravel_into_nine_end_stone", 200,
                helper -> pressed(helper, ModItems.END_GRAVEL.get(), Items.END_STONE, 9));
        test("the_compressor_presses_nine_limestone_powder_into_a_lump", 200,
                helper -> pressed(helper, TecItems.LIMESTONE_POWDER.get(), TecItems.LIMESTONE_LUMP.get(), 1));
        test("the_stirring_tank_stirs_gravel_and_magma_cream_into_nether_grit", 900, RenewableTests::netherGrit);
        test("the_stirring_tank_stirs_nether_grit_on_while_another_mods_pipe_has_no_room", 900, RenewableTests::netherGritPiles);
        test("the_stirring_tank_stirs_nether_grit_sulfur_and_water_into_end_gravel", 900, RenewableTests::endGravel);
        test("the_stirring_tank_washes_four_gunpowder_down_to_a_sulfur_dust", 900, RenewableTests::sulfur);
        test("the_stirring_tank_broken_keeps_what_its_catalysts_still_serve", RenewableTests::keepsCatalysts);
        test("calcite_and_dripstone_crush_to_limestone_powder", RenewableTests::limestone);
        test("the_compressors_extra_pressings_follow_the_steelworks_part_each_call", RenewableTests::followsSteelworks);
    }

    /**
     * The Compressor's limestone pressing goes with the steelworks part as it is at each ask: a client on a server with
     * the steelworks off presses none, and back in its own world it does again (the list was kept from the first ask, for
     * the rest of the game). The server's word is set and put back within this tick.
     */
    static void followsSteelworks(GameTestHelper helper) {
        Item powder = TecItems.LIMESTONE_POWDER.get();
        check(helper, Renewables.pressed().containsKey(powder), "with the steelworks on, limestone powder is pressed");
        TecStartupConfig.followServer(Map.of(TecParts.STEELWORKS, false));
        try {
            check(helper, !Renewables.pressed().containsKey(powder) && Renewables.pressed(new ItemStack(powder)).isEmpty(),
                    "on a server with the steelworks off, it is not");
            check(helper, Renewables.pressed().containsKey(Items.COBBLESTONE), "the stone of the depths is pressed all the same");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, Renewables.pressed().containsKey(powder), "and with the steelworks on again, it is again");
        helper.succeed();
    }

    /** Nine {@code input} in a Compressor come out {@code count} {@code result}, into the chest under it; its slot takes them. */
    static void pressed(GameTestHelper helper, Item input, Item result, int count) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModRecycling.COMPRESSOR.get());
        CompressorBlockEntity press = helper.getBlockEntity(pos, CompressorBlockEntity.class);
        check(helper, press.canPlaceItem(0, new ItemStack(input)), "its slot takes " + input);
        press.energy().set(10_000);
        press.setItem(0, new ItemStack(input, 9));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, result) == count, count + " " + result + ": " + countIn(chest, result));
            check(helper, press.getItem(0).isEmpty(), "the input used");
        });
    }

    /** A powered Stirring Tank over a chest, with {@code water} mB piped in. */
    private static StirringTankBlockEntity tank(GameTestHelper helper, BlockPos pos, int water) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.STIRRING_TANK.get());
        StirringTankBlockEntity tank = helper.getBlockEntity(pos, StirringTankBlockEntity.class);
        if (water > 0) {
            check(helper, Move.insert(tank.fluidHandler(), FluidResource.of(Fluids.WATER), water) == water, "water piped in");
        }
        helper.onEachTick(() -> tank.energy().set(10_000));
        return tank;
    }

    /**
     * Nine gravel and two magma creams come out nine Nether Grit into the chest under the tank: the first cream serves
     * eight, the second the ninth, seven more left of it.
     */
    static void netherGrit(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos, 0);
        check(helper, tank.canPlaceItem(StirringTankBlockEntity.CATALYST, new ItemStack(Items.MAGMA_CREAM)), "its catalyst slot takes magma cream");
        check(helper, tank.canPlaceItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.GRAVEL)), "its input takes gravel");
        tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 9));
        tank.setItem(StirringTankBlockEntity.CATALYST, new ItemStack(Items.MAGMA_CREAM, 2));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, ModItems.NETHER_GRIT.get()) == 9, "nine grit: " + countIn(chest, ModItems.NETHER_GRIT.get()));
            check(helper, tank.getItem(StirringTankBlockEntity.CATALYST).isEmpty(), "both creams taken");
            check(helper, tank.getData(TecAttachments.MAGMA_LEFT.get()) == Renewables.GRIT_PER_CREAM - 1, "the second serving seven more");
        });
    }

    /**
     * With no chest under the tank and another mod's pipe on it that has no room (machine.ForeignOutlets, as OutletTests),
     * the tank stirs on, its Nether Grit piled in it for the pipe and none dropped: the add-on's stirring asks Nookworks'
     * flushFor as its own does. On its flush alone it stood at the first grit that waited.
     */
    static void netherGritPiles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 4, 3);
        helper.setBlock(pos, ModBlocks.STIRRING_TANK.get());
        StirringTankBlockEntity tank = helper.getBlockEntity(pos, StirringTankBlockEntity.class);
        OutletTests.Pipe pipe = new OutletTests.Pipe(helper, pos, Direction.UP).jammed();
        helper.onEachTick(() -> tank.energy().set(10_000));
        OutletTests.every(helper, 20, () -> pipe.draw(64));
        helper.startSequence().thenExecuteAfter(25, () -> {
            tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 9));
            tank.setItem(StirringTankBlockEntity.CATALYST, new ItemStack(Items.MAGMA_CREAM, 2));
        }).thenWaitUntil(() -> {
            check(helper, countIn(tank, ModItems.NETHER_GRIT.get()) == 9 && tank.getItem(StirringTankBlockEntity.INPUT).isEmpty(),
                    "nine grit piled in the tank: " + countIn(tank, ModItems.NETHER_GRIT.get()));
            check(helper, OutletTests.lying(helper, pos, ModItems.NETHER_GRIT.get()) == 0, "none dropped: "
                    + OutletTests.lying(helper, pos, ModItems.NETHER_GRIT.get()));
        }).thenSucceed();
    }

    /**
     * What the magma cream and the sulfur dust a Stirring Tank already took still serve goes with it broken (its item
     * keeps them, as Nookworks keeps its caustic soda's) and is its own again when it is set down.
     */
    static void keepsCatalysts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos, 0);
        tank.setData(TecAttachments.MAGMA_LEFT.get(), 7);
        tank.setData(TecAttachments.SULFUR_LEFT.get(), 3);
        BlockPos at = helper.absolutePos(pos);
        java.util.List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(helper.getLevel().getBlockState(at), helper.getLevel(), at, tank, null, ItemStack.EMPTY);
        ItemStack item = drops.stream().filter(stack -> stack.is(ModBlocks.STIRRING_TANK.get().asItem())).findFirst().orElse(ItemStack.EMPTY);
        check(helper, item.getOrDefault(dev.nooktech.registry.TecComponents.MAGMA_LEFT.get(), 0) == 7
                && item.getOrDefault(dev.nooktech.registry.TecComponents.SULFUR_LEFT.get(), 0) == 3, "broken, its item keeps both: " + drops);
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, ModBlocks.STIRRING_TANK.get());
        StirringTankBlockEntity again = helper.getBlockEntity(pos, StirringTankBlockEntity.class);
        again.applyComponentsFromItemStack(item);
        check(helper, again.getData(TecAttachments.MAGMA_LEFT.get()) == 7 && again.getData(TecAttachments.SULFUR_LEFT.get()) == 3,
                "set down, they are its own again");
        helper.succeed();
    }

    /** Two Nether Grit, a sulfur dust and water come out two End Gravel, 125 mB of water each, the dust serving six more. */
    static void endGravel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos, 1000);
        check(helper, tank.canPlaceItem(StirringTankBlockEntity.CATALYST, new ItemStack(ModItems.SULFUR_DUST.get())), "its catalyst slot takes sulfur");
        tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(ModItems.NETHER_GRIT.get(), 2));
        tank.setItem(StirringTankBlockEntity.CATALYST, new ItemStack(ModItems.SULFUR_DUST.get()));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, ModItems.END_GRAVEL.get()) == 2, "two End Gravel: " + countIn(chest, ModItems.END_GRAVEL.get()));
            check(helper, tank.waterStored() == 1000 - 2 * Renewables.WATER_PER_END_GRAVEL, "125 mB each: " + tank.waterStored());
            check(helper, tank.getData(TecAttachments.SULFUR_LEFT.get()) == Renewables.GRAVEL_PER_SULFUR - 2, "the dust serving six more");
        });
    }

    /** Nine gunpowder and water wash out two sulfur dusts (four each), one gunpowder left, 250 mB of water a dust. */
    static void sulfur(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos, 1000);
        check(helper, tank.canPlaceItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.GUNPOWDER)), "its input takes gunpowder");
        tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.GUNPOWDER, 9));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, ModItems.SULFUR_DUST.get()) == 2, "two dusts: " + countIn(chest, ModItems.SULFUR_DUST.get()));
            check(helper, tank.getItem(StirringTankBlockEntity.INPUT).getCount() == 1, "one gunpowder left");
            check(helper, tank.waterStored() == 1000 - 2 * Renewables.WATER_PER_SULFUR, "250 mB a dust: " + tank.waterStored());
        });
    }

    /**
     * Calcite and dripstone grind to limestone powder in the Crusher, no longer to bone meal; iron to iron dust. On 26.4
     * its calcite pillar, polished calcite and their bricks as calcite does, four (Nookworks' 26.4 map gave bone meal);
     * looked up by id, the one test on both editions.
     */
    static void limestone(GameTestHelper helper) {
        for (Item rock : new Item[] {Items.CALCITE, Items.DRIPSTONE_BLOCK, Items.POINTED_DRIPSTONE}) {
            CrushingRecipe crushed = CrushingRecipe.of(new ItemStack(rock));
            check(helper, crushed != null && crushed.output().is(TecItems.LIMESTONE_POWDER.get()), rock + " crushes to limestone powder");
        }
        for (String id : new String[] {"calcite_pillar", "polished_calcite", "polished_calcite_bricks"}) {
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.withDefaultNamespace(id)).ifPresent(rock -> {
                CrushingRecipe crushed = CrushingRecipe.of(new ItemStack(rock));
                check(helper, crushed != null && crushed.output().is(TecItems.LIMESTONE_POWDER.get()) && crushed.output().getCount() == 4,
                        id + " crushes to four limestone powder");
            });
        }
        CrushingRecipe dust = CrushingRecipe.of(new ItemStack(Items.IRON_INGOT));
        check(helper, dust != null && dust.output().is(TecItems.IRON_DUST.get()), "an iron ingot crushes to iron dust");
        CrushingRecipe raw = CrushingRecipe.of(new ItemStack(Items.RAW_IRON));
        check(helper, raw != null && raw.output().is(TecItems.IRON_DUST.get()) && raw.output().getCount() == 2, "raw iron to two");
        helper.succeed();
    }

    private RenewableTests() {}
}
