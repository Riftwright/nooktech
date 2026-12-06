package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The machines tried out after the prototype: the Auto Brewer, the Enchanter, the Animal Feeder, belts, poles. */
final class FarmTests {
    static void register() {
        test("auto_brewer_brews_an_awkward_potion", 100, FarmTests::brews);
        test("enchanter_enchants_a_book_on_liquid_experience", 260, FarmTests::enchants);
        test("feeder_feeds_a_pair_to_breed", 200, FarmTests::feeds);
        test("a_turned_belt_carries_an_item_along_it", 100, FarmTests::carries);
        test("utility_poles_carry_power_along_their_wire", 100, FarmTests::wires);
    }

    static void brews(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, TecBlocks.AUTO_BREWER.get());
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
        brewer.energy().set((int) brewer.energy().getCapacityAsLong());
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        brewer.setItem(0, water.copy());
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        BrewerTests.closeFrom(brewer, 1); // the potion is done after the wart: the places above closed
        brewer.setPowerStep(4); // x16: the stand's twenty seconds in a second and a quarter
        helper.succeedWhen(() -> {
            ItemStack done = helper.getBlockEntity(pos.below(), ChestBlockEntity.class).getItem(0);
            PotionContents contents = done.get(DataComponents.POTION_CONTENTS);
            check(helper, contents != null && contents.is(Potions.AWKWARD), "the water bottle should be brewed into an awkward potion, handed down");
            check(helper, brewer.getItem(AutoBrewerBlockEntity.INGREDIENT).isEmpty(), "and the nether wart used");
        });
    }

    /** No bookshelves round it: a book enchanted at level 30 into the chest below, the top job's experience spent. */
    static void enchants(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, TecBlocks.ENCHANTER.get());
        helper.setBlock(pos.below(), Blocks.CHEST);
        EnchanterBlockEntity machine = helper.getBlockEntity(pos, EnchanterBlockEntity.class);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        machine.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        machine.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 3));
        var fluids = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.UP);
        check(helper, fluids != null, "the enchanter takes liquid experience");
        try (Transaction transaction = Transaction.openRoot()) {
            int put = fluids.insert(FluidResource.of(ExperienceFluids.SOURCE.get()), EnchanterBlockEntity.TOP_COST, transaction);
            transaction.commit();
            check(helper, put == EnchanterBlockEntity.TOP_COST, "it should take the cost of a job: " + put);
        }
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, chest.getItem(0).is(Items.ENCHANTED_BOOK), "an enchanted book should be in the chest: " + machine.machineStatus());
            check(helper, machine.experience() == 0, "and the experience spent");
        });
    }

    static void feeds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, TecBlocks.FEEDER.get());
        FeederBlockEntity feeder = helper.getBlockEntity(pos, FeederBlockEntity.class);
        feeder.setItem(0, new ItemStack(Items.WHEAT, 4));
        Animal a = (Animal) helper.spawn(EntityTypes.COW, new BlockPos(3, 2, 3));
        Animal b = (Animal) helper.spawn(EntityTypes.COW, new BlockPos(1, 2, 3));
        helper.succeedWhen(() -> {
            check(helper, a.isInLove() && b.isInLove() || feeder.getItem(0).getCount() == 2, "both cows should be fed to breed");
        });
    }

    static void carries(GameTestHelper helper) {
        for (int z = 1; z <= 4; z++) {
            helper.setBlock(new BlockPos(2, 2, z), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.SOUTH));
        }
        ItemEntity item = helper.spawnItem(Items.COBBLESTONE, new Vec3(2.5, 2.4, 1.5));
        double start = item.getZ();
        helper.onEachTick(() -> helper.getBlockEntity(new BlockPos(2, 2, 1), ConveyorBeltBlockEntity.class).turn(helper.getLevel()));
        helper.succeedWhen(() -> check(helper, item.getZ() > start + 1.5, "the belt should carry the item south along it"));
    }

    static void wires(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 3, 1);
        BlockPos b = new BlockPos(5, 3, 5);
        helper.setBlock(a, TecBlocks.UTILITY_POLE.get());
        helper.setBlock(b, TecBlocks.UTILITY_POLE.get());
        helper.setBlock(b.below(), ModBlocks.CRUSHER.get());
        UtilityPoleBlockEntity from = helper.getBlockEntity(a, UtilityPoleBlockEntity.class);
        UtilityPoleBlockEntity to = helper.getBlockEntity(b, UtilityPoleBlockEntity.class);
        check(helper, from.connect(to) == UtilityPoleBlockEntity.Tie.TIED, "two poles in reach should take a wire");
        var side = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(a), Direction.EAST);
        check(helper, side != null, "a pole takes power in at its side");
        try (Transaction transaction = Transaction.openRoot()) {
            side.insert(UtilityPoleBlockEntity.RATE, transaction);
            transaction.commit();
        }
        helper.succeedWhen(() -> check(helper, helper.getBlockEntity(b.below(), CrusherBlockEntity.class).energyStored() > 0,
                "the power should reach the crusher under the far pole"));
    }

    private FarmTests() {}
}
