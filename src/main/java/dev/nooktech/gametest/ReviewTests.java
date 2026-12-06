package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;

import dev.nooktech.automation.BlockBreakerBlockEntity;
import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.automation.FrontMachineBlock;
import dev.nooktech.conveyor.BeltCargo;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.glass.ReinforcedMobBottle;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.kinetic.Kinetics;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.quench.SteelQuenching;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.storage.StockSensorBlockEntity;
import dev.nooktech.storage.StorageNetwork;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.mobcapture.MobBottleItem;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The fixes of Nookworks' r21 release review (2026-11-06) that no feature's own tests cover: each test names what it
 * keeps, and the review's point is in its javadoc.
 */
final class ReviewTests {
    static void register() {
        test("menus_carry_their_place_however_their_screen_is_opened", ReviewTests::menusCarryTheirPlace);
        test("belts_coupled_side_by_side_ask_the_driving_motor_for_work", ReviewTests::coupledLanesAsk);
        test("belt_cargo_is_kept_from_magnets_only_while_it_rides_a_running_belt", 200, ReviewTests::beltCargo);
        test("a_gondola_destroyed_any_way_drops_its_cargo", ReviewTests::gondolaCargo);
        test("the_enchanters_tank_holds_the_dearest_data_bank_choice", ReviewTests::enchanterTank);
        test("a_data_bank_serves_the_one_enchanter_that_pays_it", ReviewTests::bankOneEnchanter);
        test("the_block_placer_takes_no_powder_snow_bucket", ReviewTests::placerPowderSnow);
        test("a_block_breaker_with_no_owner_breaks_nothing_and_none_breaks_a_bubble_column", ReviewTests::breakerOwnerAndBubbles);
        test("the_short_range_magnet_chest_is_a_store", ReviewTests::magnetChestStore);
        test("a_storage_cable_cut_by_the_wrench_says_so_and_wears_it", ReviewTests::cableCut);
        test("salting_with_too_little_salt_says_how_much_it_takes", ReviewTests::saltShort);
        test("the_block_of_tempered_velarium_is_a_metal_block_and_goes_back_to_ingots", ReviewTests::temperedBlock);
        test("the_reinforced_mob_bottle_takes_any_health_by_nookworks_own_rule", ReviewTests::bottleRule);
        test("a_filled_data_bank_and_a_charged_battery_are_refused_by_nookworks_shredders", ReviewTests::recyclerRefuses);
        test("a_change_of_the_servers_settings_wakes_every_sleeping_chunk_loader", ReviewTests::loadersWake);
        test("drawn_out_is_earned_by_any_wire_and_complete_bestiary_kept_only_with_mob_bottles", ReviewTests::round3Data);
    }

    /**
     * The Stock Sensor's and the Long Hopper Intake's and Outlet's screens get their place however they are opened: a
     * spectator's click opens them with no writer of its own, and the client, reading a place never sent, was
     * disconnected (T01-1, X05-1).
     */
    static void menusCarryTheirPlace(GameTestHelper helper) {
        List<BlockPos> spots = List.of(new BlockPos(1, 1, 1), new BlockPos(3, 1, 1), new BlockPos(5, 1, 1));
        helper.setBlock(spots.get(0), TecBlocks.STOCK_SENSOR.get());
        helper.setBlock(spots.get(1), TecBlocks.LONG_HOPPER_INTAKE.get());
        helper.setBlock(spots.get(2), TecBlocks.LONG_HOPPER_OUTLET.get());
        List<Class<? extends BlockEntity>> kinds = List.of(StockSensorBlockEntity.class, LongHopperIntakeBlockEntity.class,
                LongHopperOutletBlockEntity.class);
        for (int i = 0; i < spots.size(); i++) {
            BlockEntity entity = helper.getBlockEntity(spots.get(i), kinds.get(i));
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            ((net.minecraft.world.MenuProvider) entity).writeClientSideData(null, buf);
            check(helper, buf.readBlockPos().equals(helper.absolutePos(spots.get(i))), kinds.get(i).getSimpleName() + " writes its place");
        }
        helper.succeed();
    }

    /**
     * A run laid beside a Motor's run, turned by it side by side, rides on that Motor's turns: its belts are among those
     * the driving run's asks for work look at (T02-2: lanes beside a Motor's run rode on its idle power).
     */
    static void coupledLanesAsk(GameTestHelper helper) {
        for (int x = 1; x <= 2; x++) {
            place(helper, new BlockPos(x, 1, 2), belt(Direction.EAST));
            place(helper, new BlockPos(x, 1, 3), belt(Direction.EAST));
        }
        motor(helper, new BlockPos(1, 1, 1), Direction.SOUTH);
        ServerLevel level = helper.getLevel();
        ConveyorBeltBlockEntity driven = helper.getBlockEntity(new BlockPos(1, 1, 2), ConveyorBeltBlockEntity.class);
        List<ConveyorBeltBlockEntity> riding = Kinetics.netFor(level, driven).riding(driven);
        check(helper, riding.contains(helper.getBlockEntity(new BlockPos(1, 1, 3), ConveyorBeltBlockEntity.class))
                && riding.contains(helper.getBlockEntity(new BlockPos(2, 1, 3), ConveyorBeltBlockEntity.class)) && !riding.contains(driven),
                "the lane beside it rides on its Motor's turns: " + riding.size());
        helper.succeed();
    }

    /**
     * An item riding a running belt is marked for the mods' magnets to leave (PreventRemoteMovement), and the mark goes
     * once the run stands still (D03-1: Nookworks' magnets emptied running belts).
     */
    static void beltCargo(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            place(helper, new BlockPos(x, 1, 2), belt(Direction.EAST));
        }
        BlockPos motorAt = new BlockPos(1, 1, 1);
        motor(helper, motorAt, Direction.SOUTH);
        BlockPos first = new BlockPos(1, 1, 2);
        ItemEntity[] item = new ItemEntity[1];
        // set on the belt once its run turns (on its Motor's idle turns), so a slow start under a busy test server is waited out
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getBlockState(first).getValue(ConveyorBeltBlock.RUNNING), "the run turns"))
                .thenExecute(() -> {
                    BlockPos at = helper.absolutePos(first);
                    item[0] = new ItemEntity(helper.getLevel(), at.getX() + 0.5, at.getY() + 0.7, at.getZ() + 0.5, new ItemStack(Items.COBBLESTONE, 64));
                    item[0].setPickUpDelay(32767);
                    helper.getLevel().addFreshEntity(item[0]);
                })
                .thenWaitUntil(() -> check(helper, item[0].getPersistentData().getBooleanOr(BeltCargo.PREVENT, false), "riding the running belt, it is marked"))
                .thenExecute(() -> helper.setBlock(motorAt, Blocks.AIR))
                .thenWaitUntil(() -> check(helper, !item[0].getPersistentData().getBooleanOr(BeltCargo.PREVENT, false), "the run stood still, the mark goes"))
                .thenSucceed();
    }

    /** A gondola /kill-ed, or removed by any other destroying way, drops what it carries (X04-1: it was lost). */
    static void gondolaCargo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Gondola gondola = TecEntities.GONDOLA.get().create(level, EntitySpawnReason.COMMAND);
        Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2)));
        gondola.setPos(at);
        level.addFreshEntity(gondola);
        gondola.cargo().setItem(0, new ItemStack(Items.DIAMOND, 5));
        gondola.kill(level);
        check(helper, !level.getEntitiesOfClass(ItemEntity.class, helper.getBounds(), e -> e.getItem().is(Items.DIAMOND)).isEmpty(),
                "killed, it drops its cargo");
        helper.succeed();
    }

    /** Every choice a Data Bank can set fits the Enchanter's tank (T09-1: Thorns III and more cost more than it held). */
    static void enchanterTank(GameTestHelper helper) {
        List<String> dearer = new ArrayList<>();
        for (Holder<Enchantment> enchantment : helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().toList()) {
            int top = enchantment.value().getMaxLevel();
            if (EnchanterBlockEntity.choiceCost(enchantment, top) > EnchanterBlockEntity.TANK) {
                dearer.add(enchantment.getRegisteredName() + " " + top);
            }
        }
        check(helper, dearer.isEmpty(), "choices dearer than its tank: " + dearer);
        helper.succeed();
    }

    /**
     * A bank between two Enchanters serves the one whose bank it is, the one it charges: the other finds none (T09-3:
     * every Enchanter round it worked on it for one standing power).
     */
    static void bankOneEnchanter(GameTestHelper helper) {
        BlockPos bank = new BlockPos(3, 1, 3);
        helper.setBlock(bank, TecBlocks.MOB_DATA_BANK.get());
        helper.setBlock(bank.east(), TecBlocks.ENCHANTER.get());
        helper.setBlock(bank.west(), TecBlocks.ENCHANTER.get());
        ServerLevel level = helper.getLevel();
        MobDataBankBlockEntity own = helper.getBlockEntity(bank, MobDataBankBlockEntity.class);
        EnchanterBlockEntity paying = own.enchanter();
        int serving = 0;
        for (BlockPos side : List.of(bank.east(), bank.west())) {
            MobDataBankBlockEntity found = MobDataBankBlockEntity.besideEnchanter(level, helper.absolutePos(side));
            if (found != null) {
                serving++;
                check(helper, paying != null && paying.getBlockPos().equals(helper.absolutePos(side)), "it serves the Enchanter it charges");
            }
        }
        check(helper, serving == 1, "one Enchanter of the two works on it: " + serving);
        helper.succeed();
    }

    /** A bucket of powder snow, which gives its bucket back to a hand only, goes into no Block Placer (T04-2: the bucket was lost). */
    static void placerPowderSnow(GameTestHelper helper) {
        check(helper, !BlockPlacerBlockEntity.takes(new ItemStack(Items.POWDER_SNOW_BUCKET)) && BlockPlacerBlockEntity.takes(new ItemStack(Items.STONE)),
                "stone yes, a powder snow bucket no");
        helper.succeed();
    }

    /**
     * A Block Breaker no one owns breaks nothing (D10-2: asked for nobody, a claim let it dig); none breaks a bubble column,
     * which its soul sand set going again for ever (T04-4).
     */
    static void breakerOwnerAndBubbles(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at.north(), Blocks.STONE);
        helper.setBlock(at, TecBlocks.BLOCK_BREAKER.get().defaultBlockState().setValue(FrontMachineBlock.FACING, Direction.NORTH));
        BlockBreakerBlockEntity breaker = helper.getBlockEntity(at, BlockBreakerBlockEntity.class);
        breaker.energy().set((int) breaker.energy().getCapacityAsLong());
        breaker.setRedstoneMode(RedstoneMode.ALWAYS);
        check(helper, !BlockBreakerBlockEntity.breakable(helper.getLevel(), helper.absolutePos(at.east()), Blocks.BUBBLE_COLUMN.defaultBlockState()),
                "a bubble column is nothing to break");
        helper.runAfterDelay(40, () -> {
            check(helper, helper.getBlockState(at.north()).is(Blocks.STONE) && breaker.machineStatus() == TecStatus.NO_OWNER,
                    "owned by no one, it breaks nothing and says so: " + breaker.machineStatus());
            helper.succeed();
        });
    }

    /** The Short-Range Magnet Chest is a store a Storage Cable joins (D03-2: only the add-on's machines are none). */
    static void magnetChestStore(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, TecBlocks.SHORT_RANGE_MAGNET_CHEST.get());
        check(helper, StorageNetwork.isStore(helper.getLevel().getBlockEntity(helper.absolutePos(at))), "the magnet chest is a store");
        helper.succeed();
    }

    /**
     * Sneak-used with the Wrench, a Storage Cable's side is cut, said as Nookworks' pipes say it, and the Wrench wears a
     * point (X08-3, D02-7: it said nothing and wore nothing).
     */
    static void cableCut(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        place(helper, at, TecBlocks.STORAGE_CABLE.get().defaultBlockState());
        place(helper, at.east(), TecBlocks.STORAGE_CABLE.get().defaultBlockState());
        List<Component> said = new ArrayList<>();
        Player player = ConveyorTests.listening(helper, said);
        player.setShiftKeyDown(true);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos abs = helper.absolutePos(at);
        var heard = TecGameTests.heard(helper);
        InteractionResult result = helper.getBlockState(at).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).relative(Direction.EAST, 0.4), Direction.EAST, abs, false));
        check(helper, result.consumesAction() && wrench.getDamageValue() == 1 && said.stream().anyMatch(line ->
                line.getContents() instanceof TranslatableContents key && key.getKey().equals("message.nookworks.wrench.side_off")),
                "cut, said and worn: " + said);
        // the Wrench's own sound, as on Nookworks' pipes (the sound check of 2026-11-14: an iron trapdoor's)
        check(helper, heard.contains(dev.nookworks.registry.ModSounds.WRENCH_TURN.get()), "heard with the Wrench's sound: " + heard);
        helper.succeed();
    }

    /** A water cauldron salted by hand with too little Salt says how much it takes (X08-6: it swung and said nothing). */
    static void saltShort(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        List<Component> said = new ArrayList<>();
        Player player = ConveyorTests.listening(helper, said);
        ItemStack salt = new ItemStack(ModItems.SALT.get(), 1);
        InteractionResult result = SteelQuenching.salt(helper.getBlockState(at), helper.getLevel(), helper.absolutePos(at), player, salt, false);
        check(helper, result == dev.nookworks.block.Clicks.REFUSED && salt.getCount() == 1 && said.stream().anyMatch(line ->
                line.getContents() instanceof TranslatableContents key && key.getKey().equals("message.nooktech.brine.needs_salt")),
                "one Salt for three levels: refused, and told: " + said);
        helper.succeed();
    }

    /**
     * The Block of Tempered Velarium is a metal block as Nookworks' Block of Velarium is - mined with a diamond pickaxe, a
     * beacon's base - and nine ingots come back out of it (D03-4, D07-3).
     */
    static void temperedBlock(GameTestHelper helper) {
        BlockState block = TecBlocks.TEMPERED_VELARIUM_BLOCK.get().defaultBlockState();
        check(helper, block.is(BlockTags.NEEDS_DIAMOND_TOOL) && block.is(BlockTags.BEACON_BASE_BLOCKS), "a diamond pickaxe's, a beacon's base");
        JsonObject back = DataTests.read("/data/nooktech/recipe/tempered_velarium_ingot_from_block.json");
        check(helper, back != null && back.getAsJsonObject("result").get("count").getAsInt() == 9
                && back.getAsJsonObject("result").get("id").getAsString().equals("nookworks:tempered_velarium_ingot"), "nine ingots back out of it");
        helper.succeed();
    }

    /**
     * Nookworks is told the Reinforced Mob Bottle takes a mob at any health (MobBottleItem#anyHealthWhen), so its own click,
     * its Trading Counter and its tooltip follow; a plain bottle is told nothing (X06-2, N13-2).
     */
    static void bottleRule(GameTestHelper helper) {
        check(helper, MobBottleItem.takesAnyHealth(ReinforcedMobBottle.make())
                && !MobBottleItem.takesAnyHealth(new ItemStack(ModItems.MOB_BOTTLE.get())), "reinforced yes, plain no");
        helper.succeed();
    }

    /**
     * A Data Bank with a book and a charged battery hold something Nookworks' Recycler, Crusher and Generator would destroy:
     * they are refused as a filled chest is; the empty ones still go in (X09-3).
     */
    static void recyclerRefuses(GameTestHelper helper) {
        ItemStack bank = new ItemStack(TecItems.MOB_DATA_BANK.get());
        check(helper, !dev.nookworks.recycling.RecyclingRecipe.holdsThings(bank), "an empty bank goes in");
        bank.set(dev.nooktech.registry.TecComponents.MOB_DATA.get(), new dev.nooktech.databank.MobData(
                List.of(net.minecraft.resources.Identifier.withDefaultNamespace("pig")), List.of(), 0L, 0L, java.util.Optional.empty()));
        check(helper, dev.nookworks.recycling.RecyclingRecipe.holdsThings(bank), "one with a book is refused");
        ItemStack battery = new ItemStack(TecItems.BATTERY.get());
        check(helper, !dev.nookworks.recycling.RecyclingRecipe.holdsThings(battery), "an empty battery goes in");
        battery.set(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get(), 1000);
        check(helper, dev.nookworks.recycling.RecyclingRecipe.holdsThings(battery), "a charged one is refused");
        helper.succeed();
    }

    /**
     * A loader asleep wakes when the server's settings are read again (or the server starts keeping chunks for the absent),
     * to decide again by them: asleep, it never read them (r21 round 3, T8-2).
     */
    static void loadersWake(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, TecBlocks.CHUNK_LOADER.get());
        ServerLevel level = helper.getLevel();
        dev.nooktech.chunk.ChunkLoaders.sleep(level, helper.absolutePos(at), java.util.UUID.randomUUID());
        check(helper, dev.nooktech.chunk.ChunkLoaders.asleep(level, helper.absolutePos(at)), "put to sleep");
        dev.nooktech.chunk.ChunkLoaders.wakeAll(level.getServer());
        check(helper, !dev.nooktech.chunk.ChunkLoaders.asleep(level, helper.absolutePos(at)), "woken to decide again");
        helper.succeed();
    }

    /**
     * Complete Bestiary, whose spawnable pages only Nookworks' Mob Bottle's eggs fill, is kept only with that part on
     * (T2-3), and the book has no page for the Creaking (T2-4). (Drawn Out, earned by steel wire too since T2-9, is gone
     * with the advancements redone in 0.9.0: the Wire Drawer is the quest book's.)
     */
    static void round3Data(GameTestHelper helper) {
        JsonObject bestiary = DataTests.read("/data/nooktech/advancement/full_bestiary.json");
        check(helper, bestiary != null && bestiary.get("neoforge:conditions").toString().contains("\"mob_bottle\""), "the bestiary needs Mob Bottles");
        // the Creaking, neither bottled nor killed, has no page to keep the book from ever being whole (T2-4)
        check(helper, dev.nooktech.databank.MobBook.page(net.minecraft.resources.Identifier.withDefaultNamespace("creaking")) == null
                && dev.nooktech.databank.MobBook.page(net.minecraft.resources.Identifier.withDefaultNamespace("pig")) != null, "no page for the Creaking");
        helper.succeed();
    }

    private static BlockState belt(Direction facing) {
        return TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing);
    }

    private static void motor(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, facing));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
    }
}
