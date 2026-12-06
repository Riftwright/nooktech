package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.fishing.FishingMachineBlock;
import dev.nooktech.fishing.FishingMachineBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.experience.ExperienceTankBlockEntity;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * The Fishing Machine: it faces whoever sets it down and fishes the water behind it - a rod standing at its back, shown
 * only with one in - into the chest below, at a player's pace, keeping the catches' experience; it waits without rod or
 * water, and fishes no water on land its owner may not change.
 */
final class FishingTests {
    static void register() {
        test("fishing_machine_fishes_into_the_chest_below", 300, FishingTests::fishes);
        test("fishing_machine_wants_water_behind_it", FishingTests::noWater);
        test("fishing_machine_set_down_from_the_shore_fishes_the_water", FishingTests::fromTheShore);
        test("fishing_machine_shows_its_rod_only_with_one_in", 20, FishingTests::rodShown);
        test("fishing_machine_bites_at_a_players_pace", FishingTests::pace);
        test("fishing_machine_keeps_its_experience_for_a_pipe_and_pours_it_out_when_broken", 40, FishingTests::experience);
        test("fishing_machine_fishes_no_water_its_owner_may_not_change", FishingTests::claims);
        test("fishing_machine_catches_treasure_in_open_water_only", FishingTests::openWater);
        test("fishing_machine_treasure_catch_earns_its_owner_the_quest_books_judge", FishingTests::treasureJudge);
        test("fishing_machine_mends_a_mending_rod_from_its_catch", FishingTests::mends);
        test("fishing_machine_opens_its_screen_to_a_rod_clicked_on_it", FishingTests::rodClicked);
        test("fishing_machine_is_heard_reeling_in_and_its_rod_breaking", FishingTests::reelHeard);
    }

    /**
     * A fish on is heard reeled in at the rod's tip, as a player's line is; a rod on its last point of wear breaks with
     * the sound of an item breaking, there too, and its place is left empty - each heard once, for the one catch.
     */
    static void reelHeard(GameTestHelper helper) {
        FishingMachineBlockEntity machine = machine(helper, true);
        ItemStack rod = machine.getItem(FishingMachineBlockEntity.ROD);
        rod.setDamageValue(rod.getMaxDamage() - 1);
        List<PumpkinCarverTests.Heard> heard = PumpkinCarverTests.heard(helper);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        for (int t = 0; t <= machine.ticksPerCatch() && !machine.getItem(FishingMachineBlockEntity.ROD).isEmpty(); t++) {
            machine.energy().set((int) machine.energy().getCapacityAsLong());
            FishingMachineBlockEntity.serverTick(level, at, helper.getBlockState(AT), machine);
        }
        List<Long> reeled = PumpkinCarverTests.ticksOf(helper, heard, SoundEvents.FISHING_BOBBER_RETRIEVE, AT, 3.0);
        List<Long> broke = PumpkinCarverTests.ticksOf(helper, heard, SoundEvents.ITEM_BREAK.value(), AT, 3.0);
        check(helper, machine.getItem(FishingMachineBlockEntity.ROD).isEmpty(), "the rod on its last point broke on the catch");
        check(helper, reeled.size() == 1, "the line heard reeled in, once: " + reeled.size());
        check(helper, broke.size() == 1, "the rod heard breaking, once: " + broke.size());
        helper.succeed();
    }

    static final BlockPos AT = new BlockPos(1, 2, 3);

    /** A pool three by three, still water, its middle at (3, 2, 3): two blocks east of the machine. */
    private static void pool(GameTestHelper helper) {
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.WATER);
            }
        }
    }

    /** The machine at (1, 2, 3) facing west - its back to the east - a chest under it; with {@code water}, the pool behind it. */
    static FishingMachineBlockEntity machine(GameTestHelper helper, boolean water) {
        helper.setBlock(AT, TecBlocks.FISHING_MACHINE.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.WEST));
        helper.setBlock(AT.below(), Blocks.CHEST);
        if (water) {
            pool(helper);
        }
        FishingMachineBlockEntity machine = helper.getBlockEntity(AT, FishingMachineBlockEntity.class);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        machine.setItem(FishingMachineBlockEntity.ROD, lureRod(helper, 3));
        return machine;
    }

    /** A fishing rod with Lure at {@code level}, as a player's. */
    private static ItemStack lureRod(GameTestHelper helper, int level) {
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        if (level > 0) {
            rod.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LURE), level);
        }
        return rod;
    }

    static void fishes(GameTestHelper helper) {
        FishingMachineBlockEntity machine = machine(helper, true);
        check(helper, machine.bobber() != null && machine.bobber().equals(helper.absolutePos(new BlockPos(3, 2, 3))),
                "the pool two blocks behind it should be found: " + machine.bobber());
        check(helper, machine.ticksPerCatch() == 200, "a player's mean wait with Lure III, 200 ticks: " + machine.ticksPerCatch());
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(AT.below(), ChestBlockEntity.class);
            check(helper, !chest.isEmpty(), "a catch should be in the chest below: the machine says " + machine.machineStatus());
            check(helper, machine.getItem(FishingMachineBlockEntity.ROD).getDamageValue() >= 1, "the rod should wear a point a catch");
            check(helper, machine.experienceStored() >= 20, "and the catch's 1 to 6 points kept as liquid: " + machine.experienceStored());
            check(helper, helper.getBlockState(AT).getValue(FishingMachineBlock.LINE) == FishingMachineBlock.LINE_LEVEL
                    && helper.getBlockState(AT).getValue(FishingMachineBlock.ROD), "its rod in it, its line down to the water at its own level");
        });
    }

    /** With a pool before its front and none behind, it does not fish, its line hanging short: it fishes behind it. */
    static void noWater(GameTestHelper helper) {
        BlockPos at = new BlockPos(5, 2, 3);
        helper.setBlock(at, TecBlocks.FISHING_MACHINE.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.WEST));
        pool(helper);
        FishingMachineBlockEntity machine = helper.getBlockEntity(at, FishingMachineBlockEntity.class);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        machine.setItem(FishingMachineBlockEntity.ROD, new ItemStack(Items.FISHING_ROD));
        helper.runAfterDelay(5, () -> {
            check(helper, machine.machineStatus() == TecStatus.NO_WATER, "with no water behind it, it should say so: " + machine.machineStatus());
            check(helper, helper.getBlockState(at).getValue(FishingMachineBlock.LINE) == FishingMachineBlock.LINE_SHORT
                    && helper.getBlockState(at).getValue(FishingMachineBlock.ROD), "its rod in it, and its line hanging short");
            helper.succeed();
        });
    }

    /**
     * Set down by a player on the shore looking at the water, it faces them - its screen and lamp to them, as every machine
     * - and its back, where its rod is, to the water: it fishes there.
     */
    static void fromTheShore(GameTestHelper helper) {
        pool(helper);
        helper.setBlock(AT.below(), Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(-90.0F); // looking east, over the machine's place to the pool
        ItemStack stack = new ItemStack(TecItems.FISHING_MACHINE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos ground = helper.absolutePos(AT.below());
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
        check(helper, helper.getBlockState(AT).is(TecBlocks.FISHING_MACHINE.get()), "it should be set down: " + helper.getBlockState(AT));
        check(helper, helper.getBlockState(AT).getValue(TecMachineBlock.FACING) == Direction.WEST,
                "its front to the player, as every machine: " + helper.getBlockState(AT).getValue(TecMachineBlock.FACING));
        check(helper, helper.getBlockEntity(AT, FishingMachineBlockEntity.class).bobber() != null, "its back to the water, where it fishes");
        helper.succeed();
    }

    /** Its rod and line are drawn only while a rod is in it: none in, or taken out, the socket stands empty. */
    static void rodShown(GameTestHelper helper) {
        FishingMachineBlockEntity machine = machine(helper, true);
        machine.setItem(FishingMachineBlockEntity.ROD, ItemStack.EMPTY);
        helper.runAfterDelay(2, () -> {
            check(helper, !helper.getBlockState(AT).getValue(FishingMachineBlock.ROD), "no rod in it, none shown");
            check(helper, machine.machineStatus() == TecStatus.NO_ROD, "and it says so: " + machine.machineStatus());
            machine.setItem(FishingMachineBlockEntity.ROD, new ItemStack(Items.FISHING_ROD));
            helper.runAfterDelay(2, () -> {
                check(helper, helper.getBlockState(AT).getValue(FishingMachineBlock.ROD), "a rod put in stands in its socket");
                check(helper, FishingMachineBlockEntity.takes(FishingMachineBlockEntity.ROD, new ItemStack(Items.FISHING_ROD))
                        && !FishingMachineBlockEntity.takes(FishingMachineBlockEntity.ROD, new ItemStack(Items.CARROT_ON_A_STICK))
                        && !FishingMachineBlockEntity.takes(FishingMachineBlockEntity.ROD, new ItemStack(Items.STICK)),
                        "its rod slot takes a fishing rod (any that casts as one), and not a stick");
                helper.succeed();
            });
        });
    }

    /**
     * Its pace is a player's: vanilla's mean wait for a bite and the fish swimming in - 400 ticks, 300 with Lure I, 250
     * with II, 200 with III - and nothing in its screen speeds it (no gear: a fish bites no sooner for one).
     */
    static void pace(GameTestHelper helper) {
        check(helper, FishingMachineBlockEntity.meanWait(0) == 400 && FishingMachineBlockEntity.meanWait(100) == 300
                && FishingMachineBlockEntity.meanWait(200) == 250 && FishingMachineBlockEntity.meanWait(300) == 200,
                "vanilla's mean bite: " + FishingMachineBlockEntity.meanWait(0) + ", " + FishingMachineBlockEntity.meanWait(100) + ", "
                        + FishingMachineBlockEntity.meanWait(200) + ", " + FishingMachineBlockEntity.meanWait(300));
        check(helper, FishingMachineBlockEntity.meanWait(1000) > 0, "and never no wait at all, however much Lure");
        check(helper, TecLayout.FISHING_MACHINE.spots().stream().filter(TecLayout.Spot::fitting).count() == 1, "one fitting only: the rod's");
        FishingMachineBlockEntity machine = machine(helper, true);
        machine.setItem(FishingMachineBlockEntity.ROD, lureRod(helper, 0));
        check(helper, machine.ticksPerCatch() == 400, "a plain rod: 400 ticks, " + machine.ticksPerCatch());
        helper.succeed();
    }

    /**
     * The experience a catch gives is kept as liquid, pushed into a tank or pipe beside it; broken, the machine pours out
     * what it holds as orbs, as Nookworks' machines do, and keeps none in its item.
     */
    static void experience(GameTestHelper helper) {
        FishingMachineBlockEntity machine = machine(helper, false);
        machine.setItem(FishingMachineBlockEntity.ROD, ItemStack.EMPTY);
        machine.keepExperience(10);
        check(helper, machine.experienceStored() == 200, "ten points kept as 200 mB: " + machine.experienceStored());
        helper.setBlock(AT.north(), ModBlocks.EXPERIENCE_TANK.get());
        helper.runAfterDelay(3, () -> {
            ExperienceTankBlockEntity tank = helper.getBlockEntity(AT.north(), ExperienceTankBlockEntity.class);
            check(helper, tank.amount() == 200 && machine.experienceStored() == 0,
                    "pushed into the tank beside it: " + tank.amount() + " in the tank, " + machine.experienceStored() + " left");
            AABB round = new AABB(helper.absolutePos(AT)).inflate(2);
            helper.setBlock(AT.north(), Blocks.AIR);
            // (the tank pours out what it took as orbs, as Nookworks' does: out of the way of the count)
            helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, round).forEach(ExperienceOrb::discard);
            machine.keepExperience(7);
            helper.destroyBlock(AT);
            helper.runAfterDelay(1, () -> {
                int points = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, round).stream().mapToInt(ExperienceOrb::getValue).sum();
                check(helper, points == 7, "broken, it should pour out its 7 points as orbs: " + points);
                helper.succeed();
            });
        });
    }

    /**
     * Water on land its owner may not change - another's claim - it does not fish: asked as its owner breaking the water
     * where the line goes in, it says the water is protected; set down by the claim's owner, it fishes. (A stand-in claim
     * mod for the asking: it refuses that cell to all but the claimant.)
     */
    static void claims(GameTestHelper helper) {
        FishingMachineBlockEntity machine = machine(helper, true);
        ServerLevel level = helper.getLevel();
        BlockPos water = helper.absolutePos(new BlockPos(3, 2, 3));
        UUID claimant = UUID.randomUUID();
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(water) && (event.getPlayer() == null || !claimant.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            machine.setOwner(UUID.randomUUID());
            FishingMachineBlockEntity.serverTick(level, helper.absolutePos(AT), helper.getBlockState(AT), machine);
            check(helper, machine.machineStatus() == TecStatus.WATER_PROTECTED, "a stranger's machine fishes no claimed water: " + machine.machineStatus());
            check(helper, machine.guiProgress() == 0, "and makes no way at it");
            machine.setOwner(claimant);
            FishingMachineBlockEntity.serverTick(level, helper.absolutePos(AT), helper.getBlockState(AT), machine);
            check(helper, machine.machineStatus() == TecStatus.RUNNING, "the claim's owner's fishes there: " + machine.machineStatus());
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.succeed();
    }

    /** What only vanilla's treasure table gives (its fishing rod is in the junk too). */
    private static final Set<Item> TREASURE = Set.of(Items.NAME_TAG, Items.SADDLE, Items.BOW, Items.ENCHANTED_BOOK, Items.NAUTILUS_SHELL);

    /**
     * Set on the shore of a lake open as a bobber judges it - five by five from where its line goes in outward, two deep,
     * clear above - it fishes open water: the machine's own row, the bank and the ground under it are no part of the
     * judging (judged round the line itself they always were, and it never caught treasure). A lily pad leaves the water
     * open, a stone in it does not - seen from the next tick, as it is judged once a tick however often its screen and
     * Jade ask; Jade says so in two short lines, as it does not wrap one. Its catch draws on the treasure table in open
     * water, and never out of it.
     */
    static void openWater(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 2, 3);
        helper.setBlock(at, TecBlocks.FISHING_MACHINE.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.WEST));
        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 5; z++) {
                for (int y = 1; y <= 2; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
                }
            }
        }
        FishingMachineBlockEntity machine = helper.getBlockEntity(at, FishingMachineBlockEntity.class);
        BlockPos bobber = machine.bobber();
        check(helper, bobber != null && bobber.equals(helper.absolutePos(new BlockPos(2, 2, 3))), "its line goes in two blocks behind it: " + bobber);
        check(helper, machine.inOpenWater(), "a lake five by five past where its line goes in, two deep, is open water");
        check(helper, machine.guiExtra() == 1, "its screen is told the water is open");
        check(helper, said(machine).isEmpty(), "with no rod in it, Jade says nothing of the water: " + said(machine));
        machine.setItem(FishingMachineBlockEntity.ROD, new ItemStack(Items.FISHING_ROD));
        check(helper, said(machine).equals(List.of("gui.nooktech.fishing.open_water", "gui.nooktech.fishing.rod")),
                "with a rod in, Jade says the water is open, and the rod's wear: " + said(machine));
        helper.setBlock(new BlockPos(4, 3, 3), Blocks.LILY_PAD);
        helper.startSequence()
                .thenIdle(1)
                .thenExecute(() -> {
                    check(helper, machine.inOpenWater(), "a lily pad on it leaves it open, as for a bobber");
                    helper.setBlock(new BlockPos(5, 2, 5), Blocks.STONE);
                    check(helper, machine.inOpenWater() && machine.guiExtra() == 1, "judged once a tick: a stone dropped in is not seen in the same tick");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    check(helper, !machine.inOpenWater(), "a tick on, with a stone in it, it is open water no more");
                    check(helper, machine.guiExtra() == 0, "its screen is told it is not");
                    check(helper, said(machine).equals(List.of("gui.nooktech.fishing.not_open_water.jade", "gui.nooktech.fishing.rod")),
                            "and Jade says it is not in one short line (what it needs is its screen's): " + said(machine));
                })
                .thenExecute(() -> {
                    ServerLevel level = helper.getLevel();
                    ItemStack rod = new ItemStack(Items.FISHING_ROD);
                    int treasure = 0;
                    for (int seed = 0; seed < 200; seed++) {
                        for (ItemStack caught : FishingMachineBlockEntity.catchAt(level, bobber, rod, true, RandomSource.create(seed))) {
                            treasure += TREASURE.contains(caught.getItem()) ? 1 : 0;
                        }
                        for (ItemStack caught : FishingMachineBlockEntity.catchAt(level, bobber, rod, false, RandomSource.create(seed))) {
                            check(helper, !TREASURE.contains(caught.getItem()), "out of open water, no treasure: " + caught);
                        }
                    }
                    check(helper, treasure > 0, "in open water, treasure among two hundred catches");
                })
                .thenSucceed();
    }

    /**
     * A catch of the treasure table earns the machine's owner the quest book's judge. On the shore of open water (as
     * {@link #openWater}), with Luck of the Sea far past the table's (a level of 100: no junk or fish left in the roll),
     * its first catch is treasure, whatever the level's random rolls.
     */
    static void treasureJudge(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 2, 3);
        helper.setBlock(at.below(), Blocks.CHEST);
        helper.setBlock(at, TecBlocks.FISHING_MACHINE.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.WEST));
        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 5; z++) {
                for (int y = 1; y <= 2; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
                }
            }
        }
        FishingMachineBlockEntity machine = helper.getBlockEntity(at, FishingMachineBlockEntity.class);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        machine.setOwner(owner.getUUID());
        ServerLevel level = helper.getLevel();
        ItemStack rod = lureRod(helper, 3);
        rod.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LUCK_OF_THE_SEA), 100);
        check(helper, net.minecraft.world.item.enchantment.EnchantmentHelper.getFishingLuckBonus(level, rod,
                net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level)) >= 85, "luck enough that only treasure is rolled");
        machine.setItem(FishingMachineBlockEntity.ROD, rod);
        check(helper, machine.inOpenWater(), "open water behind it");
        check(helper, !TecGameTests.earned(helper, owner, TecTriggers.FISHING_TREASURE), "nothing caught yet");
        BlockPos pos = helper.absolutePos(at);
        int ticks = machine.ticksPerCatch();
        for (int t = 0; t < ticks; t++) {
            machine.energy().set((int) machine.energy().getCapacityAsLong());
            FishingMachineBlockEntity.serverTick(level, pos, helper.getBlockState(at), machine);
        }
        check(helper, machine.getItem(FishingMachineBlockEntity.ROD).getDamageValue() == 1, "one catch made: " + machine.machineStatus());
        check(helper, TecGameTests.earned(helper, owner, TecTriggers.FISHING_TREASURE), "a treasure catch earns its owner the judge");
        helper.succeed();
    }

    /** The keys of the lines Jade shows for it past its status, in order. */
    private static List<String> said(FishingMachineBlockEntity machine) {
        List<String> keys = new ArrayList<>();
        machine.readout(line -> {
            if (line.getContents() instanceof TranslatableContents translatable && translatable.getKey().startsWith("gui.nooktech.fishing.")) {
                keys.add(translatable.getKey());
            }
        });
        return keys;
    }

    /**
     * A catch's experience mends a worn Mending rod first, as orbs mend what a player holds - two points of wear a point -
     * and only what is left is kept; a rod with no Mending keeps none of it back, unmended; an unworn one, the same.
     */
    static void mends(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack mending = new ItemStack(Items.FISHING_ROD);
        mending.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING), 1);
        mending.setDamageValue(10);
        int left = FishingMachineBlockEntity.mend(level, mending, 3);
        check(helper, mending.getDamageValue() == 4 && left == 0, "three points mend six of its wear, none left: " + mending.getDamageValue() + ", " + left);
        mending.setDamageValue(1);
        left = FishingMachineBlockEntity.mend(level, mending, 3);
        check(helper, mending.getDamageValue() == 0 && left == 3, "its last point of wear mended, the points kept as vanilla rounds them: " + left);
        check(helper, FishingMachineBlockEntity.mend(level, mending, 4) == 4, "unworn, it keeps them all");
        ItemStack plain = new ItemStack(Items.FISHING_ROD);
        plain.setDamageValue(10);
        check(helper, FishingMachineBlockEntity.mend(level, plain, 4) == 4 && plain.getDamageValue() == 10, "no Mending, no mending");
        helper.succeed();
    }

    /**
     * A rod clicked on it opens its screen and stays in hand, the rod's place left as it was, empty or holding another:
     * nothing goes into a machine by a click (the click rules, 2026-11-05).
     */
    static void rodClicked(GameTestHelper helper) {
        FishingMachineBlockEntity machine = machine(helper, true);
        machine.setItem(FishingMachineBlockEntity.ROD, ItemStack.EMPTY);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(AT);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        ItemStack worn = lureRod(helper, 3);
        worn.setDamageValue(20);
        InteractionResult first = helper.getBlockState(AT).useItemOn(worn, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, first == InteractionResult.TRY_WITH_EMPTY_HAND && worn.getCount() == 1 && machine.getItem(FishingMachineBlockEntity.ROD).isEmpty(),
                "a rod clicked on it opens its screen, not going in: " + first);
        machine.setItem(FishingMachineBlockEntity.ROD, worn.copy());
        ItemStack fresh = new ItemStack(Items.FISHING_ROD);
        InteractionResult again = helper.getBlockState(AT).useItemOn(fresh, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, again == InteractionResult.TRY_WITH_EMPTY_HAND && fresh.getCount() == 1
                && machine.getItem(FishingMachineBlockEntity.ROD).getDamageValue() == 20, "nor taking the place of the rod in it: " + again);
        helper.succeed();
    }

    private FishingTests() {}
}
