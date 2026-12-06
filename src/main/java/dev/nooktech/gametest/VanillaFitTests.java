package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.hopper.OutletStatus;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.quench.SteelQuenching;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.CokeOvenBlockEntity;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The add-on beside vanilla's item blocks and item-holding entities (Nookworks' audit of them, 2026-11-24; the user,
 * 2026-11-25: 「全部おすすめで直していいです」): a Long Hopper's intake leaves a crafter's grid alone; what a machine hands down,
 * and what a Long Hopper's outlet hands on, goes into a chest minecart there as a hopper puts it. The Quarry's own is in
 * QuarryTests.
 */
final class VanillaFitTests {
    private VanillaFitTests() {}

    static void register() {
        test("vanilla_fit_long_hopper_intake_leaves_a_crafters_grid_alone", 80, VanillaFitTests::crafterAbove);
        test("vanilla_fit_long_hopper_outlet_fills_a_chest_minecart", 200, VanillaFitTests::outletCart);
        test("vanilla_fit_machine_hands_down_into_a_chest_minecart", VanillaFitTests::handDownCart);
        test("vanilla_fit_brine_cauldron_quenches_into_a_chest_minecart", VanillaFitTests::quenchCart);
        test("vanilla_fit_coke_oven_fills_a_chest_minecart_under_its_door", 400, VanillaFitTests::ovenCart);
        test("vanilla_fit_machine_waits_at_a_rail_with_no_cart", VanillaFitTests::handDownRail);
        test("vanilla_fit_long_hopper_outlet_waits_at_a_rail_and_fills_the_cart_that_comes", 240, VanillaFitTests::outletRail);
        test("vanilla_fit_long_hopper_outlet_fills_a_cart_a_block_lower_and_names_it", 200, VanillaFitTests::outletCartBelow);
    }

    /**
     * A chest minecart on a rail a block below the cell before the outlet, the air between: what it lets go would land
     * there, so it fills the cart (Nookworks' MachineIO#railBelow; r24 review, CX-01), and its status names the cart, not
     * the air before it (GM-09).
     */
    static void outletCartBelow(GameTestHelper helper) {
        BlockPos front = HopperTests.line(helper, 1, 4);
        helper.setBlock(front, Blocks.AIR);
        helper.setBlock(front.below(2), Blocks.STONE);
        helper.setBlock(front.below(), Blocks.RAIL);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(front.below()));
        afterTest(helper, cart::discard);
        helper.setBlock(new BlockPos(1, 3, 1), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(1, 3, 1), ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(new BlockPos(4, 2, 1), LongHopperOutletBlockEntity.class);
        helper.succeedWhen(() -> {
            check(helper, countIn(cart, Items.COBBLESTONE) == 4, "the four into the cart below: " + countIn(cart, Items.COBBLESTONE));
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(front)).inflate(1)).isEmpty(),
                    "none dropped");
            String named = LongHopperOutletBlockEntity.fillsName(helper.getLevel(), outlet.getBlockPos(), outlet.facing()).getString();
            check(helper, named.equals(cart.getName().getString()), "its status names the cart: " + named);
        });
    }

    /**
     * Nothing a machine hands down goes onto a rail, as Nookworks' machines since its f1227370 (MachineIO#railAt): with a
     * rail under it and no cart, all of it waits, not set on top instead; with stone under it and a rail on top, it waits
     * too, the rail passed over; and over the air with a rail below, where it would land, it waits.
     */
    static void handDownRail(GameTestHelper helper) {
        BlockPos over = new BlockPos(1, 3, 1);
        helper.setBlock(over.below(2), Blocks.STONE);
        helper.setBlock(over.below(), Blocks.RAIL);
        ItemStack left = OutputBuffer.handDown(helper.getLevel(), helper.absolutePos(over), new ItemStack(Items.GRAVEL, 5));
        check(helper, left.getCount() == 5, "all five wait over the rail: " + left);
        BlockPos under = new BlockPos(3, 2, 1);
        helper.setBlock(under.below(), Blocks.STONE);
        helper.setBlock(under, Blocks.STONE);
        helper.setBlock(under.above(), Blocks.RAIL);
        BlockPos machine = new BlockPos(3, 1, 1);
        helper.setBlock(machine.below(), Blocks.STONE);
        ItemStack kept = OutputBuffer.handDown(helper.getLevel(), helper.absolutePos(under), new ItemStack(Items.GRAVEL, 3));
        check(helper, kept.getCount() == 3, "with a rail on top and stone under, it waits: " + kept);
        // two blocks over a rail, the air between: it would fall onto it, so it waits too (Nookworks' 1b18f07a, railBelow)
        BlockPos high = new BlockPos(5, 4, 1);
        helper.setBlock(high.below(3), Blocks.STONE);
        helper.setBlock(high.below(2), Blocks.RAIL);
        ItemStack waits = OutputBuffer.handDown(helper.getLevel(), helper.absolutePos(high), new ItemStack(Items.GRAVEL, 2));
        check(helper, waits.getCount() == 2, "over air over a rail, it waits: " + waits);
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).isEmpty(), "none set down anywhere");
        helper.succeed();
    }

    /**
     * A rail before a Long Hopper's outlet, no cart on it: it sets nothing down there, and says it waits for a cart (not
     * that nothing takes items); a chest minecart come onto it is filled, and its status says so.
     */
    static void outletRail(GameTestHelper helper) {
        BlockPos railAt = HopperTests.line(helper, 1, 4);
        LongHopperOutletBlockEntity outlet = helper.getBlockEntity(new BlockPos(4, 2, 1), LongHopperOutletBlockEntity.class);
        helper.setBlock(railAt.below(), Blocks.STONE);
        helper.setBlock(railAt, Blocks.RAIL);
        helper.setBlock(new BlockPos(1, 3, 1), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(1, 3, 1), ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        MinecartChest[] cart = new MinecartChest[1];
        helper.startSequence().thenExecuteAfter(80, () -> {
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).isEmpty(), "nothing set down on the rail");
            check(helper, outlet.status(helper.getLevel()) == OutletStatus.WAITS_FOR_CART, "it waits for a cart: " + outlet.status(helper.getLevel()));
            cart[0] = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(railAt));
            afterTest(helper, cart[0]::discard);
        }).thenWaitUntil(() -> check(helper, countIn(cart[0], Items.COBBLESTONE) == 4, "the four into the cart: " + countIn(cart[0], Items.COBBLESTONE)))
                .thenExecute(() -> check(helper, outlet.status(helper.getLevel()) == OutletStatus.FILLS, "it fills the cart: " + outlet.status(helper.getLevel())))
                .thenSucceed();
    }

    /** A chest minecart under the brine cauldron, no block: the Hardened Steel goes into it, not onto the rim (Nookworks' r23, D5). */
    static void quenchCart(GameTestHelper helper) {
        BlockPos cauldronAt = new BlockPos(1, 3, 1);
        helper.setBlock(cauldronAt.below(2), Blocks.STONE);
        helper.setBlock(cauldronAt.below(), Blocks.RAIL);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(cauldronAt.below()));
        afterTest(helper, cart::discard);
        helper.setBlock(cauldronAt, TecBlocks.BRINE_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        ItemStack hot = SteelQuenching.stamp(new ItemStack(TecItems.RED_HOT_STEEL_INGOT.get()), helper.getLevel().getGameTime());
        check(helper, SteelQuenching.dip(helper.getLevel(), helper.absolutePos(cauldronAt), hot), "the hot ingot goes in");
        check(helper, countIn(cart, TecItems.HARDENED_STEEL.get()) == 1, "the Hardened Steel into the cart: " + countIn(cart, TecItems.HARDENED_STEEL.get()));
        helper.succeed();
    }

    /** A chest minecart on a rail under a Coke Oven's door, no block there: the coke of a coal goes into the cart, none dropped (D5). */
    static void ovenCart(GameTestHelper helper) {
        BlockPos door = new BlockPos(3, 2, 1);
        helper.setBlock(door.below(2), Blocks.STONE);
        helper.setBlock(door.below(), Blocks.RAIL);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(door.below()));
        afterTest(helper, cart::discard);
        SteelTests.build(helper, BrickStructure.COKE_OVEN, door, TecBlocks.COKE_OVEN.get());
        CokeOvenBlockEntity oven = helper.getBlockEntity(door, CokeOvenBlockEntity.class);
        oven.setItem(CokeOvenBlockEntity.INPUT, new ItemStack(Items.COAL, 1));
        helper.succeedWhen(() -> {
            check(helper, countIn(cart, TecItems.COKE.get()) == 1 && oven.getItem(CokeOvenBlockEntity.COKE).isEmpty(),
                    "its coke into the cart: " + countIn(cart, TecItems.COKE.get()));
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(door)).inflate(2)).isEmpty(),
                    "none dropped");
        });
    }

    /** A crafter over the intake keeps its grid: what is set in it is its recipe, not stock to carry off. */
    static void crafterAbove(GameTestHelper helper) {
        BlockPos target = HopperTests.line(helper, 1, 4);
        BlockPos crafterAt = new BlockPos(1, 3, 1);
        helper.setBlock(crafterAt, Blocks.CRAFTER);
        CrafterBlockEntity crafter = helper.getBlockEntity(crafterAt, CrafterBlockEntity.class);
        crafter.setItem(0, new ItemStack(Items.IRON_INGOT, 3));
        helper.runAfterDelay(60, () -> {
            check(helper, crafter.getItem(0).getCount() == 3, "the crafter's grid is left as set: " + crafter.getItem(0));
            check(helper, countIn(helper.getBlockEntity(target, ChestBlockEntity.class), Items.IRON_INGOT) == 0,
                    "nothing of it carried to the chest");
            helper.succeed();
        });
    }

    /** With a chest minecart on a rail before it and no block there that takes items, the outlet fills the cart. */
    static void outletCart(GameTestHelper helper) {
        BlockPos chestAt = HopperTests.line(helper, 1, 4);
        helper.setBlock(chestAt.below(), Blocks.STONE);
        helper.setBlock(chestAt, Blocks.RAIL);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(chestAt));
        afterTest(helper, cart::discard);
        helper.setBlock(new BlockPos(1, 3, 1), Blocks.CHEST);
        helper.getBlockEntity(new BlockPos(1, 3, 1), ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        helper.succeedWhen(() -> {
            check(helper, countIn(cart, Items.COBBLESTONE) == 4, "the four cobblestone should go into the cart: " + countIn(cart, Items.COBBLESTONE));
            check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(chestAt)).inflate(1)).isEmpty(),
                    "none set down beside it");
        });
    }

    /** What a machine hands down goes into a chest minecart under it, none dropped on the rail. */
    static void handDownCart(GameTestHelper helper) {
        BlockPos machineAt = new BlockPos(1, 3, 1);
        helper.setBlock(machineAt.below(2), Blocks.STONE);
        helper.setBlock(machineAt.below(), Blocks.RAIL);
        MinecartChest cart = helper.spawn(EntityTypes.CHEST_MINECART, Vec3.atBottomCenterOf(machineAt.below()));
        afterTest(helper, cart::discard);
        ItemStack left = OutputBuffer.handDown(helper.getLevel(), helper.absolutePos(machineAt), new ItemStack(Items.GRAVEL, 5));
        check(helper, left.isEmpty() && countIn(cart, Items.GRAVEL) == 5, "all five into the cart: " + countIn(cart, Items.GRAVEL) + ", " + left);
        check(helper, helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(machineAt)).inflate(2)).isEmpty(),
                "none dropped on the ground");
        helper.succeed();
    }
}
