package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.Map;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.upgrade.PlanterTilling;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nookworks.block.PlanterBlock;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.PlanterBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Nookworks' Planter set to till (the user, 2026-11-23; dev.nooktech.upgrade.PlanterTilling): off as it comes; set, it
 * works the ground of its field as a hoe would before it plants - dirt and grass to farmland, coarse dirt to dirt (the
 * add-on's way to more dirt), rooted dirt to dirt and its roots - a spot a beat at a planting's power, only under an
 * empty space; set from its screen, saved with it, and gone with the machine upgrades switched off.
 */
final class PlanterTillTests {
    private PlanterTillTests() {}

    static void register() {
        test("planter_tills_its_field_then_plants", PlanterTillTests::tills);
        test("planter_tills_coarse_dirt_to_dirt", PlanterTillTests::coarseDirt);
        test("planter_tilling_set_from_its_screen_and_saved", PlanterTillTests::setAndSaved);
        test("planter_tilling_off_with_upgrades_off", PlanterTillTests::switchedOff);
    }

    /**
     * A Planter at (3, 1, 0) facing south: its field x 4..2 (the order it goes by), z 1..5 at its own height, the ground
     * under it at y 0.
     */
    private static PlanterBlockEntity planter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 0);
        helper.setBlock(pos, ModBlocks.PLANTER.get().defaultBlockState().setValue(PlanterBlock.FACING, Direction.SOUTH));
        for (int x = 2; x <= 4; x++) {
            for (int z = 1; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
            }
        }
        PlanterBlockEntity planter = helper.getBlockEntity(pos, PlanterBlockEntity.class);
        planter.energy().set(PlanterBlockEntity.CAPACITY);
        return planter;
    }

    private static Block at(GameTestHelper helper, int x, int y, int z) {
        return helper.getBlockState(new BlockPos(x, y, z)).getBlock();
    }

    /**
     * Set to till, it works its field a spot a beat before it plants, at a planting's power; the player near it earns the
     * quest book's tilling with the first spot tilled, not before.
     */
    static void tills(GameTestHelper helper) {
        PlanterBlockEntity planter = planter(helper);
        ServerPlayer near = ProgressTests.near(helper, new BlockPos(3, 1, 0));
        helper.setBlock(new BlockPos(4, 0, 1), Blocks.DIRT);
        helper.setBlock(new BlockPos(3, 0, 1), Blocks.GRASS_BLOCK);
        helper.setBlock(new BlockPos(2, 0, 1), Blocks.DIRT); // under a block: no hoe reaches it
        helper.setBlock(new BlockPos(2, 1, 1), Blocks.GLASS);
        planter.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 8));
        check(helper, !PlanterTilling.set(planter), "a Planter does not till as it comes");
        for (int beat = 0; beat < 4; beat++) {
            planter.work(helper.getLevel());
        }
        check(helper, at(helper, 4, 0, 1) == Blocks.DIRT && at(helper, 3, 0, 1) == Blocks.GRASS_BLOCK, "not set to, it leaves the ground as it is");
        check(helper, planter.energy().getAmountAsLong() == PlanterBlockEntity.CAPACITY && planter.guiStatus() == MachineStatus.NO_SPACE,
                "and with no farmland plants nothing: " + planter.guiStatus());
        check(helper, !TecGameTests.earned(helper, near, TecTriggers.PLANTER_TILLED), "nothing tilled, nothing earned near it");

        PlanterTilling.set(planter, true);
        planter.work(helper.getLevel());
        check(helper, at(helper, 4, 0, 1) == Blocks.FARMLAND && at(helper, 3, 0, 1) == Blocks.GRASS_BLOCK,
                "set to, a beat tills one spot, the first of its field: " + at(helper, 4, 0, 1) + ", " + at(helper, 3, 0, 1));
        check(helper, TecGameTests.earned(helper, near, TecTriggers.PLANTER_TILLED), "the spot tilled earns the player near it the quest book's tilling");
        check(helper, planter.guiStatus() == MachineStatus.RUNNING
                && planter.energy().getAmountAsLong() == PlanterBlockEntity.CAPACITY - PlanterBlockEntity.FE_PER_PLANT,
                "at a planting's power, and it runs: " + planter.guiStatus() + ", " + planter.energy().getAmountAsLong());
        check(helper, at(helper, 4, 1, 1) == Blocks.AIR, "tilling is the whole of that beat: nothing planted yet");
        planter.work(helper.getLevel());
        check(helper, at(helper, 3, 0, 1) == Blocks.FARMLAND, "the next beat the grass");
        planter.work(helper.getLevel());
        planter.work(helper.getLevel());
        check(helper, at(helper, 4, 1, 1) == Blocks.WHEAT && at(helper, 3, 1, 1) == Blocks.WHEAT, "with nothing left to till it plants what it tilled");
        check(helper, at(helper, 2, 0, 1) == Blocks.DIRT, "the dirt under a block is left: a hoe works only under an empty space");
        check(helper, planter.energy().getAmountAsLong() == PlanterBlockEntity.CAPACITY - 4L * PlanterBlockEntity.FE_PER_PLANT,
                "two tilled, two planted: " + planter.energy().getAmountAsLong());
        planter.work(helper.getLevel());
        check(helper, planter.guiStatus() == MachineStatus.NO_SPACE, "and then it has no more to do: " + planter.guiStatus());

        // short of power it tills nothing
        helper.setBlock(new BlockPos(4, 0, 2), Blocks.DIRT);
        planter.energy().set(PlanterBlockEntity.FE_PER_PLANT - 1);
        planter.work(helper.getLevel());
        check(helper, at(helper, 4, 0, 2) == Blocks.DIRT && planter.guiStatus() == MachineStatus.NO_POWER, "short of power, nothing tilled");
        helper.succeed();
    }

    /** The add-on's way to more dirt: coarse dirt set in the field comes back dirt; rooted dirt too, its roots beside it. */
    static void coarseDirt(GameTestHelper helper) {
        PlanterBlockEntity planter = planter(helper);
        PlanterTilling.set(planter, true);
        helper.setBlock(new BlockPos(4, 0, 1), Blocks.COARSE_DIRT);
        helper.setBlock(new BlockPos(3, 0, 1), Blocks.ROOTED_DIRT);
        check(helper, PlanterTilling.tillable(helper.getLevel(), helper.absolutePos(new BlockPos(4, 0, 1)))
                && !PlanterTilling.tillable(helper.getLevel(), helper.absolutePos(new BlockPos(2, 0, 1))),
                "coarse dirt is a hoe's work, stone is not");
        planter.work(helper.getLevel());
        check(helper, at(helper, 4, 0, 1) == Blocks.DIRT, "coarse dirt tilled is dirt: " + at(helper, 4, 0, 1));
        // left where it is, the dirt is tilled on to farmland the next beat - which breaks to dirt all the same
        planter.work(helper.getLevel());
        check(helper, at(helper, 4, 0, 1) == Blocks.FARMLAND && at(helper, 3, 0, 1) == Blocks.ROOTED_DIRT,
                "left there, the dirt is tilled on to farmland: " + at(helper, 4, 0, 1));
        planter.work(helper.getLevel());
        check(helper, at(helper, 3, 0, 1) == Blocks.DIRT, "rooted dirt tilled is dirt: " + at(helper, 3, 0, 1));
        int roots = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(3, 0, 1))).inflate(1.5),
                item -> item.getItem().is(Items.HANGING_ROOTS)).stream().mapToInt(item -> item.getItem().getCount()).sum();
        check(helper, roots == 1, "and its roots come off it, as under a hoe in the hand: " + roots);
        planter.work(helper.getLevel());
        check(helper, at(helper, 3, 0, 1) == Blocks.FARMLAND, "and that dirt on to farmland in its turn");
        check(helper, planter.energy().getAmountAsLong() == PlanterBlockEntity.CAPACITY - 4L * PlanterBlockEntity.FE_PER_PLANT,
                "a planting's power each: " + planter.energy().getAmountAsLong());
        helper.succeed();
    }

    static void setAndSaved(GameTestHelper helper) {
        PlanterBlockEntity planter = planter(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.PLANTER, planter, MachineMenu.data(planter), planter);
        UpgradeMenu ours = (UpgradeMenu) menu;
        check(helper, ours.nooktech$tills() && !ours.nooktech$tilling(), "the Planter's screen has the tilling setting, off");
        check(helper, menu.clickMenuButton(player, UpgradeMenu.TILL_BUTTON) && PlanterTilling.set(planter) && ours.nooktech$tilling(),
                "its button sets it tilling, and the screen is told");
        CompoundTag saved = SaveTests.saved(helper, planter);
        check(helper, saved.getCompoundOrEmpty("neoforge:attachments").getCompoundOrEmpty("nooktech:machine_upgrades").getBooleanOr("till", false),
                "saved with it, under the add-on's name: " + saved.getCompoundOrEmpty("neoforge:attachments"));
        PlanterBlockEntity loaded = SaveTests.reload(helper, new BlockPos(3, 1, 0), PlanterBlockEntity.class);
        check(helper, PlanterTilling.set(loaded), "and read again");
        MachineMenu again = new MachineMenu(0, player.getInventory(), MachineLayout.PLANTER, loaded, MachineMenu.data(loaded), loaded);
        check(helper, again.clickMenuButton(player, UpgradeMenu.TILL_BUTTON) && !PlanterTilling.set(loaded), "the button again sets it off");
        CompoundTag plain = SaveTests.saved(helper, loaded);
        check(helper, !plain.getCompoundOrEmpty("neoforge:attachments").contains("nooktech:machine_upgrades"),
                "off again, the Planter keeps nothing of the add-on's: " + plain.keySet());
        // another machine's screen has no such setting, and its button does nothing of ours
        MachineMenu client = new MachineMenu(0, player.getInventory(), MachineLayout.CRUSHER, new net.minecraft.world.SimpleContainer(
                MachineLayout.CRUSHER.slotCount()), new net.minecraft.world.inventory.SimpleContainerData(MachineMenu.DATA_COUNT), null);
        check(helper, !((UpgradeMenu) client).nooktech$tills(), "the Crusher's screen has none");
        helper.succeed();
    }

    /** With the machine upgrades switched off the Planter is as Nookworks has it: no setting in its screen, and one set before tills nothing. */
    static void switchedOff(GameTestHelper helper) {
        PlanterBlockEntity planter = planter(helper);
        PlanterTilling.set(planter, true);
        helper.setBlock(new BlockPos(2, 0, 1), Blocks.DIRT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        TecStartupConfig.followServer(Map.of(TecParts.MACHINE_UPGRADES, false));
        MachineMenu menu;
        try {
            menu = new MachineMenu(0, player.getInventory(), MachineLayout.PLANTER, planter, MachineMenu.data(planter), planter);
            planter.work(helper.getLevel());
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, !((UpgradeMenu) menu).nooktech$tills(), "with upgrades off its screen has no tilling setting");
        check(helper, at(helper, 2, 0, 1) == Blocks.DIRT, "and it tills nothing, though set to before");
        planter.work(helper.getLevel());
        check(helper, at(helper, 2, 0, 1) == Blocks.FARMLAND, "switched on again, it tills as it was set");
        helper.succeed();
    }
}
