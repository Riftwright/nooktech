package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecTanks;
import dev.nooktech.mixin.JobProgressAccess;
import dev.nooktech.pump.PumpInfo;
import dev.nooktech.pump.WaterPumpMenu;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.fluid.WaterPumpBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * Nookworks' Water Pump with the add-on (the user, 2026-12-06: 「揚水ポンプもGUI作って、ヴェラリウムのギアが入るようにしてほしいな」):
 * a speed gear in it pumps faster at more power, fitted in the screen the add-on gives it (pump.WaterPumpMenu) - opened
 * by a click whatever is held, a Copper Pipe still set against it and a crouch still Nookworks' status line; the screen's
 * redstone mode, fitting and figures, its water drawn into a bucket by hand; a gear changed mid-bucket keeping the
 * bucket's share; the gear given back when the pump is broken.
 */
final class PumpTests {
    private PumpTests() {}

    static void register() {
        test("a_velarium_gear_has_a_water_pump_pump_sixteen_buckets_a_second", 60, PumpTests::geared);
        test("a_click_opens_the_water_pump_s_screen_but_a_pipe_is_set_against_it", PumpTests::opens);
        test("the_water_pump_s_screen_works_its_redstone_gear_and_water", 40, PumpTests::screen);
        test("a_gear_fitted_mid_bucket_keeps_the_bucket_s_share", 60, PumpTests::midBucket);
        test("a_broken_water_pump_gives_its_gear_back", PumpTests::gearBack);
    }

    /**
     * A pump at {@code pos} over a 2x2 pool walled in stone (two sources beside the one under it: it never runs dry), its
     * store full.
     */
    private static WaterPumpBlockEntity pump(GameTestHelper helper, BlockPos pos) {
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                BlockPos at = pos.offset(dx, -1, dz);
                boolean pool = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                helper.setBlock(at, pool ? Blocks.WATER : Blocks.STONE);
            }
        }
        helper.setBlock(pos, ModBlocks.WATER_PUMP.get());
        WaterPumpBlockEntity pump = helper.getBlockEntity(pos, WaterPumpBlockEntity.class);
        pump.energy().set((int) pump.energy().getCapacityAsLong());
        return pump;
    }

    private static void fit(WaterPumpBlockEntity pump, ItemStack part) {
        pump.getData(TecAttachments.UPGRADES.get()).setPart(part);
    }

    /**
     * A Velarium gear (x16) and none, side by side: the geared pump fills its 4,000 mB in five ticks (a bucket each 1.25
     * ticks, Nookworks' 20 over 16) at 320 FE a working tick (Nookworks' 10 times the gear's 32), where the plain one has
     * not finished its first bucket; then it stands full, drawing nothing.
     */
    static void geared(GameTestHelper helper) {
        WaterPumpBlockEntity geared = pump(helper, new BlockPos(1, 2, 1));
        WaterPumpBlockEntity plain = pump(helper, new BlockPos(4, 2, 1));
        fit(geared, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        int full = geared.energyStored();
        helper.runAfterDelay(10, () -> {
            check(helper, geared.stored() == WaterPumpBlockEntity.TANK, "a velarium-geared pump fills its tank in five ticks: " + geared.stored());
            check(helper, plain.stored() == 0, "a plain one has not pumped its first bucket in ten: " + plain.stored());
            check(helper, full - geared.energyStored() == 5 * 320, "it drew 320 FE in each of its five working ticks: " + (full - geared.energyStored()));
            check(helper, new PumpInfo(geared).machineStatus() == TecStatus.TANK_FULL, "full, it says so in Nookworks' words");
            helper.succeed();
        });
    }

    /**
     * A click on the pump opens its screen whatever is held - an empty hand, a stone - and leaves the stone in hand; a
     * Copper Pipe in hand is set against it, as before the add-on; a crouch with an empty hand opens nothing.
     */
    static void opens(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        pump(helper, pos);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, opensScreen(helper, player, pos), "an empty hand opens the pump's screen");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4));
        check(helper, opensScreen(helper, player, pos) && player.getMainHandItem().getCount() == 4 && helper.getBlockState(pos.above()).isAir(),
                "so does a stone, set nowhere: " + player.getMainHandItem());
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, !opensScreen(helper, player, pos), "a crouch opens nothing: Nookworks' status line, as before");
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.COPPER_PIPE.get(), 2));
        check(helper, !opensScreen(helper, player, pos) && helper.getBlockState(pos.above()).is(ModBlocks.COPPER_PIPE.get()),
                "a Copper Pipe is set on it, no screen: " + helper.getBlockState(pos.above()));
        helper.succeed();
    }

    /**
     * Its screen: its slots (the fitting, the inventory, the Liquid tab's two); its redstone button stepping the pump's
     * own mode; its power, water and status as the pump has them; the fitting taking a speed gear and nothing else, as
     * the client's stand-in says too (every item), the gear's pace then the pump's; its water drawn into a bucket by hand
     * and nothing poured in (only the pump fills it).
     */
    static void screen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.WATER_PUMP.get()); // on the floor's stone: no water under it
        WaterPumpBlockEntity pump = helper.getBlockEntity(pos, WaterPumpBlockEntity.class);
        pump.energy().set(5_000);
        Tanks.set((FluidStacksResourceHandler) pump.fluidHandler(), Fluids.WATER, 2_000);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PumpInfo info = new PumpInfo(pump);
        WaterPumpMenu menu = new WaterPumpMenu(0, player.getInventory(), info);
        helper.runAfterDelay(2, () -> {
            check(helper, menu.slots.size() == 1 + 36 + 2, "the fitting, the inventory and the Liquid tab's two slots: " + menu.slots.size());
            check(helper, menu.layout() == TecLayout.WATER_PUMP && menu.layout().hasView() && menu.layout().hasLiquids(), "its layout");
            RedstoneMode before = pump.redstoneMode();
            check(helper, menu.clickMenuButton(player, TecMachineMenu.BUTTON_REDSTONE) && pump.redstoneMode() == before.next(),
                    "its redstone button steps the pump's own mode: " + pump.redstoneMode());
            check(helper, menu.energy() == pump.energyStored() && menu.energyCapacity() == pump.guiEnergyCapacity(),
                    "its power: " + menu.energy() + " of " + menu.energyCapacity());
            check(helper, menu.tankKind(0) == TankKind.WATER && menu.tankAmount(0) == 2_000 && menu.tankCapacity(0) == WaterPumpBlockEntity.TANK,
                    "its water: " + menu.tankAmount(0) + " of " + menu.tankCapacity(0));
            check(helper, menu.status() == TecStatus.NO_SOURCE, "with no source under it, Nookworks' words for it: " + menu.status());
            check(helper, menu.energyRate() == 10 && menu.progressMax() == 20, "plain, 10 FE a tick and 20 ticks a bucket: "
                    + menu.energyRate() + ", " + menu.progressMax());

            Slot fitting = menu.slots.get(0);
            check(helper, !fitting.mayPlace(new ItemStack(Items.STONE)) && fitting.mayPlace(new ItemStack(ModItems.GOLD_SORTER_GEAR.get())),
                    "its fitting takes a speed gear and nothing else");
            Container client = TecMachineMenu.clientSlots(TecLayout.WATER_PUMP, helper.getLevel().recipeAccess());
            List<String> differ = new ArrayList<>();
            for (var item : BuiltInRegistries.ITEM) {
                ItemStack probe = new ItemStack(item);
                if (!probe.isEmpty() && info.slots().canPlaceItem(0, probe) != client.canPlaceItem(0, probe)) {
                    differ.add(BuiltInRegistries.ITEM.getKey(item).toString());
                }
            }
            check(helper, differ.isEmpty(), "the client's fitting takes what the pump's does: " + differ);
            fitting.setByPlayer(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
            check(helper, Upgrades.factor(pump).speed() == 2.0 && menu.energyRate() == 24 && menu.progressMax() == 10,
                    "a gold gear fitted there: x2, 24 FE a tick, 10 ticks a bucket: " + menu.energyRate() + ", " + menu.progressMax());

            TecTanks tanks = new TecTanks(menu);
            check(helper, tanks.drawsFrom(0) && !tanks.poursInto(0) && !tanks.pours(), "its water is drawn out by hand, nothing poured in");
            ItemStack drawn = tanks.draw(0, new ItemStack(Items.BUCKET), false);
            check(helper, drawn.is(Items.WATER_BUCKET) && pump.stored() == 1_000, "an empty bucket filled from it: " + drawn + ", " + pump.stored() + " left");
            helper.succeed();
        });
    }

    /**
     * A plain pump part way through a bucket, a gold gear fitted in its screen: the bucket keeps its share of its work
     * (its ticks worked halved, as the bucket's length is), rather than finishing at once (upgrade.GearPace#changing).
     */
    static void midBucket(GameTestHelper helper) {
        WaterPumpBlockEntity pump = pump(helper, new BlockPos(2, 2, 2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        WaterPumpMenu menu = new WaterPumpMenu(0, player.getInventory(), new PumpInfo(pump));
        helper.runAfterDelay(12, () -> {
            int before = ((JobProgressAccess) pump).nooktech$progress();
            menu.slots.get(0).setByPlayer(new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
            int after = ((JobProgressAccess) pump).nooktech$progress();
            check(helper, before > 0 && after == (int) Math.floor(Math.min(before * 10 / 20.0, 9)),
                    "a bucket " + before + " ticks of 20 along is " + (before / 2) + " of 10 with a gold gear: " + after);
            check(helper, pump.stored() == 0, "and no bucket comes of the change itself: " + pump.stored());
            helper.succeed();
        });
    }

    /** The gear fitted in a pump comes back when it is broken, as from Nookworks' other geared machines. */
    static void gearBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        WaterPumpBlockEntity pump = pump(helper, pos);
        fit(pump, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        helper.destroyBlock(pos);
        helper.assertItemEntityPresent(ModItems.VELARIUM_SORTER_GEAR.get(), pos, 2.0);
        helper.succeed();
    }

    /**
     * Whether a click on the block at {@code pos} opens its screen: a menu opened, or the attempt to tell the client -
     * which a test's player, with no client behind it, cannot be sent (NeoForge refuses the payload). As UpgradeTests'.
     */
    private static boolean opensScreen(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        boolean opened;
        try {
            BlockPos at = helper.absolutePos(pos);
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            opened = player.containerMenu != player.inventoryMenu;
        } catch (RuntimeException refused) {
            opened = String.valueOf(refused.getMessage()).contains("open_screen");
        }
        player.closeContainer();
        return opened;
    }
}
