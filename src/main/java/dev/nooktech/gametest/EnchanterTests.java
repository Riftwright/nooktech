package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.function.Consumer;

import dev.nooktech.TecNetwork;
import dev.nooktech.advancement.TecStats;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.databank.MobData;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.enchanting.EnchanterMenu;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.enchanting.EnchantmentLevelSetEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The Enchanter as an enchanting table with no bookshelves round it: the table's top level, its third choice's cost at
 * that level shown on its screen; a book no richer than the table makes it; nothing spent when
 * the table offers the item nothing; its liquid experience kept in its item, a keeper's; a bucket or bottle poured in by
 * hand.
 */
final class EnchanterTests {
    private static final BlockPos AT = new BlockPos(3, 1, 3);

    static void register() {
        test("an_enchanter_needs_no_bookshelves_and_works_the_tables_top_level", 60, EnchanterTests::topLevel);
        test("an_enchanted_book_gets_no_more_than_at_the_table", EnchanterTests::books);
        test("an_enchanter_says_when_the_table_offers_nothing_and_spends_nothing", EnchanterTests::nothingOffered);
        test("an_enchanter_keeps_its_liquid_experience_and_drops_to_a_bare_hand", EnchanterTests::keeps);
        test("an_enchanter_takes_a_bucket_or_bottle_of_liquid_experience_by_hand", EnchanterTests::byHand);
        test("an_enchanter_broken_and_set_down_again_shows_the_same_level", EnchanterTests::keepsSeed);
        test("an_enchanters_leaf_turns_over_its_books_gutter", EnchanterTests::leaf);
        test("an_enchanter_puts_on_what_the_data_bank_beside_it_has_learnt", 60, EnchanterTests::fromBank);
        test("an_enchanter_counts_what_it_enchants_to_its_owner", EnchanterTests::counted);
        test("a_data_bank_by_a_receiver_and_an_enchanter_takes_twice_its_power", EnchanterTests::bankTwice);
        test("a_data_bank_learns_books_from_its_slot_on_the_enchanters_tab_not_by_a_click", EnchanterTests::bookSlot);
    }

    /** Sets its liquid experience to {@code mB}. */
    private static void fill(EnchanterBlockEntity machine, int mB) {
        Tanks.set((FluidStacksResourceHandler) machine.fluids(), ExperienceFluids.SOURCE.get(), mB);
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> key, int level) {
        return EnchantmentHelper.createBook(new EnchantmentInstance(enchantment(helper, key), level));
    }

    /**
     * A Mob Data Bank beside an Enchanter: beside it alone it runs on the Enchanter's store; with power it learns an
     * enchanted book's enchantments, a treasure one too (Mending), each at its highest level, a lower book teaching nothing;
     * without power it learns nothing. Chosen, the Enchanter puts that one on an item already enchanted (Mending on an
     * Efficiency pickaxe), for the Extractor's price and three lapis; an item it clashes with (Mending on an Infinity bow) is
     * not taken; a choice over the level learnt waits. Broken, the bank keeps what it learnt in its item. What it put on
     * counts to the Enchanter's owner; the quest book's judge of the bank's enchanting is the bank's owner's, as the
     * smithing table's, the loom's and the tape deck's are.
     */
    static void fromBank(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(AT.below(), net.minecraft.world.level.block.Blocks.CHEST);
        EnchanterBlockEntity machine = enchanter(helper, AT);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        machine.setOwner(owner.getUUID());
        helper.setBlock(AT.east(), TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity bank = helper.getBlockEntity(AT.east(), MobDataBankBlockEntity.class);
        ServerPlayer lender = TecGameTests.serverPlayer(helper);
        bank.setOwner(lender.getUUID());
        check(helper, bank.uses() == 1 && machine.bank() == bank, "the bank and the Enchanter find each other");
        check(helper, bank.learn(book(helper, Enchantments.MENDING, 1)).isEmpty(), "without power it learns nothing");
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        bank.period(level, level.getGameTime());
        check(helper, bank.powered(), "beside an Enchanter alone it runs on the Enchanter's store");
        check(helper, bank.learn(book(helper, Enchantments.MENDING, 1)).size() == 1, "it learns a treasure enchantment");
        check(helper, bank.learn(book(helper, Enchantments.EFFICIENCY, 4)).size() == 1, "and another");
        check(helper, bank.learn(book(helper, Enchantments.EFFICIENCY, 2)).isEmpty() && bank.learnt(id(Enchantments.EFFICIENCY)) == 4,
                "a lower book teaches nothing");

        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(enchantment(helper, Enchantments.INFINITY), 1);
        check(helper, !EnchanterBlockEntity.takesChoice(bow, enchantment(helper, Enchantments.MENDING), 1), "Mending clashes with Infinity");
        check(helper, !EnchanterBlockEntity.takesChoice(new ItemStack(Items.STICK), enchantment(helper, Enchantments.MENDING), 1),
                "nor goes on a stick");

        machine.chooseForTest(id(Enchantments.MENDING), 1);
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(enchantment(helper, Enchantments.EFFICIENCY), 3);
        check(helper, machine.canPlaceItem(EnchanterBlockEntity.INPUT, pick), "with a choice set it takes an enchanted item");
        machine.setItem(EnchanterBlockEntity.INPUT, pick);
        machine.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 3));
        int cost = EnchanterBlockEntity.choiceCost(enchantment(helper, Enchantments.MENDING), 1);
        fill(machine, cost);
        check(helper, machine.guiExtra() == cost, "its screen is told the bank's price: " + machine.guiExtra());
        BlockState state = helper.getBlockState(AT);
        for (int t = 0; t < machine.ticksPerJob() + 1; t++) {
            machine.energy().set((int) machine.energy().getCapacityAsLong()); // the bank's 100 FE/t on top of the job's
            if (t % MobDataBankBlockEntity.PERIOD == 0) {
                bank.period(level, level.getGameTime());
            }
            EnchanterBlockEntity.serverTick(level, helper.absolutePos(AT), state, machine);
        }
        ItemStack done = helper.getBlockEntity(AT.below(), net.minecraft.world.level.block.entity.ChestBlockEntity.class).getItem(0);
        if (done.isEmpty()) {
            done = machine.getItem(EnchanterBlockEntity.RESULT); // waiting for its next beat to be handed down
        }
        check(helper, done.getEnchantments().getLevel(enchantment(helper, Enchantments.MENDING)) == 1
                && done.getEnchantments().getLevel(enchantment(helper, Enchantments.EFFICIENCY)) == 3, "Mending put on beside its Efficiency: " + done + ", " + machine.machineStatus() + ", " + machine.guiProgress());
        check(helper, machine.experience() == 0 && machine.getItem(EnchanterBlockEntity.LAPIS).isEmpty(), "paid in full");
        check(helper, TecStats.value(owner, TecStats.ITEMS_ENCHANTED) == 1, "one enchanted counted: " + TecStats.value(owner, TecStats.ITEMS_ENCHANTED));
        check(helper, TecGameTests.earned(helper, lender, TecTriggers.BANK_ENCHANTED), "the bank's enchanting earns the bank's owner the quest book's judge");
        check(helper, !TecGameTests.earned(helper, owner, TecTriggers.BANK_ENCHANTED), "not the Enchanter's owner, who only borrowed");

        machine.chooseForTest(id(Enchantments.EFFICIENCY), 5);
        machine.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        EnchanterBlockEntity.serverTick(level, helper.absolutePos(AT), state, machine);
        check(helper, machine.machineStatus() == TecStatus.NO_BANK, "a level over the one learnt waits: " + machine.machineStatus());

        MobData kept = bank.collectComponents().get(TecComponents.MOB_DATA.get());
        check(helper, kept != null && kept.enchantments().get(id(Enchantments.MENDING)) == 1, "its item keeps what it learnt");
        helper.succeed();
    }

    private static Identifier id(ResourceKey<Enchantment> key) {
        return key.identifier();
    }

    /** A book enchanted as the table enchants it, a job run to its end: one counted to the Enchanter's owner. */
    static void counted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(AT.below(), net.minecraft.world.level.block.Blocks.CHEST);
        EnchanterBlockEntity machine = enchanter(helper, AT);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        machine.setOwner(owner.getUUID());
        machine.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        machine.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, EnchanterBlockEntity.LAPIS_COST));
        fill(machine, EnchanterBlockEntity.TOP_COST);
        BlockState state = helper.getBlockState(AT);
        for (int t = 0; t < machine.ticksPerJob() + 1; t++) {
            machine.energy().set((int) machine.energy().getCapacityAsLong());
            EnchanterBlockEntity.serverTick(level, helper.absolutePos(AT), state, machine);
        }
        ItemStack done = helper.getBlockEntity(AT.below(), net.minecraft.world.level.block.entity.ChestBlockEntity.class).getItem(0);
        if (done.isEmpty()) {
            done = machine.getItem(EnchanterBlockEntity.RESULT); // waiting for its next beat to be handed down
        }
        check(helper, done.is(Items.ENCHANTED_BOOK), "the book enchanted: " + done + ", " + machine.machineStatus() + ", " + machine.guiProgress());
        check(helper, TecStats.value(owner, TecStats.ITEMS_ENCHANTED) == 1, "one enchanted counted: " + TecStats.value(owner, TecStats.ITEMS_ENCHANTED));
        check(helper, !TecGameTests.earned(helper, owner, TecTriggers.BANK_ENCHANTED), "the table's own enchanting is not the bank's");
        helper.succeed();
    }

    /** A bank serving a receiver's spawners and an Enchanter both takes twice its standing power from the receiver. */
    static void bankTwice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(1, 1, 3);
        helper.setBlock(at, ModBlocks.SPAWNER_LINK_RECEIVER.get());
        helper.setBlock(at.east(), TecBlocks.MOB_DATA_BANK.get());
        var receiver = helper.getBlockEntity(at, dev.nookworks.spawner.SpawnerLinkReceiverBlockEntity.class);
        MobDataBankBlockEntity bank = helper.getBlockEntity(at.east(), MobDataBankBlockEntity.class);
        receiver.energy().set(1_000_000);
        bank.period(level, level.getGameTime());
        long one = 1_000_000 - receiver.energy().getAmountAsLong();
        helper.setBlock(at.east(2), TecBlocks.ENCHANTER.get());
        check(helper, bank.uses() == 2, "it serves both");
        long before = receiver.energy().getAmountAsLong();
        bank.period(level, level.getGameTime());
        long two = before - receiver.energy().getAmountAsLong();
        check(helper, one > 0 && two == one * 2, "twice the power: " + one + " then " + two);
        helper.succeed();
    }

    /**
     * The Data Bank learns books from its slot on the Enchanter's Data Bank tab (the click rules, 2026-11-05: in a screen,
     * as the eggs are, not by a click on the bank): a book clicked on the bank teaches nothing and stays in hand. With no
     * bank the slot takes nothing; with one it takes enchanted books only, shown and clicked on the tab only, shift-clicked
     * in there and out; a book in it is read while the bank has power and used up, one that teaches nothing new left to be
     * taken back; broken, the bank drops a book left in it.
     */
    static void bookSlot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EnchanterBlockEntity machine = enchanter(helper, AT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        EnchanterMenu bare = EnchanterMenu.server(0, player.getInventory(), machine);
        bare.showBankPage(true);
        check(helper, !bookSlot(bare).mayPlace(book(helper, Enchantments.MENDING, 1)), "with no bank the slot takes nothing");

        BlockPos bankAt = AT.east();
        helper.setBlock(bankAt, TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity bank = helper.getBlockEntity(bankAt, MobDataBankBlockEntity.class);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        bank.period(level, level.getGameTime());
        BlockPos at = helper.absolutePos(bankAt);
        ItemStack clicked = book(helper, Enchantments.MENDING, 1);
        InteractionResult result = helper.getBlockState(bankAt).useItemOn(clicked, level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        check(helper, result == InteractionResult.TRY_WITH_EMPTY_HAND && clicked.getCount() == 1 && bank.learnt(id(Enchantments.MENDING)) == 0,
                "a book clicked on the bank teaches nothing and stays in hand: " + result);

        EnchanterMenu menu = EnchanterMenu.server(0, player.getInventory(), machine);
        Slot slot = bookSlot(menu);
        check(helper, !slot.isActive(), "the slot is hidden on the machine's page");
        menu.showBankPage(true);
        check(helper, slot.isActive() && slot.mayPlace(clicked) && !slot.mayPlace(new ItemStack(Items.BOOK)),
                "shown on the tab, it takes an enchanted book, not a plain one");
        player.getInventory().setItem(9, clicked);
        menu.quickMoveStack(player, slot.index + 1); // the inventory's first slot, after the book slot
        check(helper, bank.books().getItem(0).is(Items.ENCHANTED_BOOK) && player.getInventory().getItem(9).isEmpty(),
                "shift-clicked, the book goes into the bank's slot");
        MobDataBankBlockEntity.serverTick(level, at, helper.getBlockState(bankAt), bank);
        check(helper, bank.books().isEmpty() && bank.learnt(id(Enchantments.MENDING)) == 1, "read with power and used up");
        bank.books().setItem(0, book(helper, Enchantments.MENDING, 1));
        MobDataBankBlockEntity.serverTick(level, at, helper.getBlockState(bankAt), bank);
        check(helper, menu.book().is(Items.ENCHANTED_BOOK), "a book teaching nothing new stays, as the screen shows");
        menu.quickMoveStack(player, menu.slots.indexOf(slot));
        check(helper, bank.books().isEmpty() && player.getInventory().countItem(Items.ENCHANTED_BOOK) == 1, "and shift-clicks back out");
        player.getInventory().setItem(10, new ItemStack(Items.BOOK, 5));
        menu.quickMoveStack(player, slot.index + 2);
        check(helper, machine.getItem(EnchanterBlockEntity.INPUT).isEmpty() && player.getInventory().countItem(Items.BOOK) == 5,
                "on the tab, plain books shift-clicked stay the player's, not sent into the Enchanter's hidden slots");

        bank.books().setItem(0, book(helper, Enchantments.EFFICIENCY, 1));
        helper.destroyBlock(bankAt);
        check(helper, !helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), e -> e.getItem().is(Items.ENCHANTED_BOOK)).isEmpty(),
                "broken, the bank drops the book left in its slot");
        helper.succeed();
    }

    /** The Enchanter's book slot in {@code menu}: the last before the player's inventory. */
    /** The book slot: the menu's own last slot, just before the player's inventory (the Liquid tab's two come after it). */
    private static Slot bookSlot(EnchanterMenu menu) {
        for (Slot slot : menu.slots) {
            if (slot.container instanceof net.minecraft.world.entity.player.Inventory) {
                return menu.slots.get(slot.index - 1);
            }
        }
        throw new IllegalStateException("no inventory in the menu");
    }

    private static EnchanterBlockEntity enchanter(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.ENCHANTER.get());
        return helper.getBlockEntity(pos, EnchanterBlockEntity.class);
    }

    /**
     * With no bookshelves round it, it works at the table's top level, 30, for the 306 points (6,120 mB) a player pays
     * there, and its screen is told; another item clicked in starts a job over.
     */
    static void topLevel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EnchanterBlockEntity machine = enchanter(helper, AT);
        check(helper, EnchanterBlockEntity.points(30) == 306 && EnchanterBlockEntity.points(3) == 7 + 9 + 11
                && EnchanterBlockEntity.points(1) == EnchanterBlockEntity.points(3), "levels 27 to 30 are 306 points, 0 to 3 are 27");
        check(helper, EnchanterBlockEntity.TOP_COST == 6_120, "a top job takes 6,120 mB");
        ItemStack book = new ItemStack(Items.BOOK);
        for (int seed = 0; seed < 40; seed++) {
            EnchanterBlockEntity.Plan plan = EnchanterBlockEntity.plan(level, helper.absolutePos(AT), seed * 7919, book);
            check(helper, plan.level() == 30 && !plan.enchantments().isEmpty(), "with no shelves a book's job is level 30, not " + plan.level());
        }
        machine.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK, 4));
        helper.runAfterDelay(25, () -> {
            check(helper, machine.guiLevel() == 30 && machine.guiExtra() == 6_120,
                    "its next job is level 30 at 6,120 mB: " + machine.guiLevel() + ", " + machine.guiExtra());
            TecMachineMenu menu = new TecMachineMenu(0, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), TecLayout.ENCHANTER, machine,
                    TecMachineMenu.data(machine), machine);
            check(helper, menu.level() == 30 && menu.extra() == 6_120, "and its screen is told so");
            // a job under way starts over when another item is clicked in over the one in it
            machine.energy().set((int) machine.energy().getCapacityAsLong());
            machine.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 3));
            fill(machine, EnchanterBlockEntity.TOP_COST);
            BlockState state = helper.getBlockState(AT);
            for (int t = 0; t < 5; t++) {
                EnchanterBlockEntity.serverTick(level, helper.absolutePos(AT), state, machine);
            }
            check(helper, machine.guiProgress() == 5 && machine.machineStatus() == TecStatus.RUNNING, "five ticks into a job: " + machine.guiProgress());
            machine.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.DIAMOND_PICKAXE));
            check(helper, machine.guiProgress() == 0, "another item clicked in starts it over");
            helper.succeed();
        });
    }

    /**
     * A book that draws more than one enchantment gets one fewer, as at the table (vanilla's EnchantmentMenu); a sword
     * keeps all it draws.
     */
    static void books(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var pool = access.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.IN_ENCHANTING_TABLE);
        ItemStack book = new ItemStack(Items.BOOK);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        int fewer = 0;
        for (int seed = 0; seed < 300; seed++) {
            List<EnchantmentInstance> drawn = EnchantmentHelper.selectEnchantment(RandomSource.create(seed + EnchanterBlockEntity.CHOICE), book, 30,
                    pool.stream());
            List<EnchantmentInstance> given = EnchanterBlockEntity.enchantments(access, seed, book, 30);
            int expected = drawn.size() > 1 ? drawn.size() - 1 : drawn.size();
            check(helper, given.size() == expected, "a book drawing " + drawn.size() + " should get " + expected + ", not " + given.size());
            fewer += drawn.size() > 1 ? 1 : 0;
            List<EnchantmentInstance> swordDrawn = EnchantmentHelper.selectEnchantment(RandomSource.create(seed + EnchanterBlockEntity.CHOICE), sword,
                    30, pool.stream());
            check(helper, EnchanterBlockEntity.enchantments(access, seed, sword, 30).size() == swordDrawn.size(), "a sword keeps all it draws");
        }
        check(helper, fewer > 0, "some books at level 30 draw more than one");
        helper.succeed();
    }

    /**
     * When the table's choice offers the item in it nothing (here another mod's EnchantmentLevelSetEvent takes the choice
     * away, as it may at a table), it says so with the level and spends no lapis, experience or time.
     */
    static void nothingOffered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EnchanterBlockEntity machine = enchanter(helper, AT);
        BlockPos at = helper.absolutePos(AT);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        machine.setItem(EnchanterBlockEntity.INPUT, new ItemStack(Items.BOOK));
        machine.setItem(EnchanterBlockEntity.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 3));
        fill(machine, EnchanterBlockEntity.TOP_COST);
        int[] asked = {0};
        Consumer<EnchantmentLevelSetEvent> none = event -> {
            if (event.getPos().equals(at)) {
                asked[0]++;
                event.setEnchantLevel(0);
            }
        };
        NeoForge.EVENT_BUS.addListener(EnchantmentLevelSetEvent.class, none);
        try {
            for (int t = 0; t < 3; t++) {
                EnchanterBlockEntity.serverTick(level, at, helper.getBlockState(AT), machine);
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(none);
        }
        check(helper, asked[0] >= 1, "the level is asked of the event for the item, as the table asks it");
        check(helper, machine.machineStatus() == TecStatus.NO_ENCHANTMENT, "it says the table offers nothing: " + machine.machineStatus());
        check(helper, machine.guiProgress() == 0 && machine.getItem(EnchanterBlockEntity.LAPIS).getCount() == 3
                && machine.experience() == EnchanterBlockEntity.TOP_COST && machine.getItem(EnchanterBlockEntity.INPUT).is(Items.BOOK),
                "and spends nothing on it");
        helper.succeed();
    }

    /**
     * Broken by a bare hand, it drops (a keeper needs no tool) with its liquid experience in its item, one to a stack;
     * set down again, it has it back. No explosion breaks it.
     */
    static void keeps(GameTestHelper helper) {
        EnchanterBlockEntity machine = enchanter(helper, AT);
        fill(machine, 10_000);
        BlockState state = helper.getBlockState(AT);
        check(helper, state.getBlock().getExplosionResistance() >= ModBlocks.KEEPER_BLAST_RESISTANCE, "no explosion breaks it");
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, player.hasCorrectToolForDrops(state), "a bare hand gets it");
        player.gameMode.destroyBlock(helper.absolutePos(AT));
        ItemStack dropped = helper.getEntities(EntityTypes.ITEM, AT, 2.0).stream().map(item -> item.getItem())
                .filter(stack -> stack.is(TecItems.ENCHANTER.get())).findFirst().orElse(ItemStack.EMPTY);
        int kept = dropped.getOrDefault(ModDataComponents.HELD_FLUIDS.get(), List.<SimpleFluidContent>of()).stream()
                .filter(fluid -> fluid.getFluid().defaultFluidState().is(ExperienceFluids.EXPERIENCE)).mapToInt(fluid -> fluid.getAmount()).sum();
        check(helper, kept == 10_000, "broken, its item keeps its 10,000 mB of liquid experience: " + kept);
        check(helper, dropped.getMaxStackSize() == 1, "and goes one to a stack, as a filled tank");
        EnchanterBlockEntity again = enchanter(helper, AT);
        again.applyComponentsFromItemStack(dropped);
        check(helper, again.experience() == 10_000, "set down again, it has it back: " + again.experience());
        helper.succeed();
    }

    /**
     * Its seed goes with its item: broken empty by a bare hand and set down again by a player, it has the seed it had, so
     * the enchantments its next job draws stay the same. Drawn anew at each placing, breaking it and setting it down again
     * drew a new job for nothing, where the table draws a player's anew only after they enchant.
     */
    static void keepsSeed(GameTestHelper helper) {
        EnchanterBlockEntity machine = enchanter(helper, AT);
        int seed = machine.enchantmentSeed();
        helper.runAfterDelay(2, () -> {
            int shown = machine.guiLevel();
            check(helper, shown == EnchanterBlockEntity.TOP_LEVEL, "it shows the top level: " + shown);
            ServerPlayer breaker = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
            breaker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            breaker.gameMode.destroyBlock(helper.absolutePos(AT));
            ItemStack dropped = helper.getEntities(EntityTypes.ITEM, AT, 2.0).stream().map(item -> item.getItem())
                    .filter(stack -> stack.is(TecItems.ENCHANTER.get())).findFirst().orElse(ItemStack.EMPTY);
            Integer kept = dropped.get(TecComponents.ENCHANTMENT_SEED.get());
            check(helper, kept != null && kept == seed, "broken empty, its item keeps its seed: " + kept + " for " + seed);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack stack = dropped.copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos ground = helper.absolutePos(AT.below());
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
            EnchanterBlockEntity again = helper.getBlockEntity(AT, EnchanterBlockEntity.class);
            check(helper, again != machine && again.enchantmentSeed() == seed, "set down again, it has its seed back: " + again.enchantmentSeed());
            helper.runAfterDelay(2, () -> {
                check(helper, again.guiLevel() == shown, "and shows the level it showed, " + shown + ", not " + again.guiLevel());
                helper.succeed();
            });
        });
    }

    /**
     * A Liquid Experience Bucket clicked on it pours in and gives back the bucket; a bottle its 250 mB and a glass bottle;
     * water is turned away and kept in hand; a bucket with no room for it all stays full; an empty bucket takes nothing.
     */
    static void byHand(GameTestHelper helper) {
        EnchanterBlockEntity machine = enchanter(helper, AT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(AT);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);

        ItemStack bucket = new ItemStack(ModItems.EXPERIENCE_BUCKET.get());
        check(helper, use(helper, player, bucket, hit).consumesAction() && machine.experience() == 1_000
                && player.getMainHandItem().is(Items.BUCKET), "a bucket pours its 1,000 mB in, the bucket back: " + machine.experience());

        ItemStack bottles = new ItemStack(ModItems.LIQUID_EXPERIENCE_BOTTLE.get(), 2);
        check(helper, use(helper, player, bottles, hit).consumesAction() && machine.experience() == 1_250
                && player.getMainHandItem().is(ModItems.LIQUID_EXPERIENCE_BOTTLE.get()) && player.getMainHandItem().getCount() == 1
                && player.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)), "a bottle its 250 mB, a glass bottle back");

        ItemStack water = new ItemStack(Items.WATER_BUCKET);
        use(helper, player, water, hit);
        check(helper, machine.experience() == 1_250 && player.getMainHandItem().is(Items.WATER_BUCKET), "water is turned away");

        fill(machine, EnchanterBlockEntity.TANK - 500);
        use(helper, player, new ItemStack(ModItems.EXPERIENCE_BUCKET.get()), hit);
        check(helper, machine.experience() == EnchanterBlockEntity.TANK - 500 && player.getMainHandItem().is(ModItems.EXPERIENCE_BUCKET.get()),
                "a bucket with no room for it all stays full");

        InteractionResult empty = use(helper, player, new ItemStack(Items.BUCKET), hit);
        check(helper, empty == InteractionResult.TRY_WITH_EMPTY_HAND && machine.experience() == EnchanterBlockEntity.TANK - 500
                && player.getMainHandItem().is(Items.BUCKET), "an empty bucket takes nothing out: " + empty);
        helper.succeed();
    }

    private static InteractionResult use(GameTestHelper helper, Player player, ItemStack stack, BlockHitResult hit) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return helper.getBlockState(AT).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
    }

    /**
     * The leaf its renderer turns over while it works (client/EnchanterRenderer, about the book's gutter, x 8 - the
     * pages' middle) lies over the right page, 0.05 over the pages' top, and is tilted with the book; on top it wears the
     * right page's own face and under it the left page's, upside down, as turned over the gutter it lands on the left
     * page - so the leaf is not seen to come or go, being drawn only while it turns.
     */
    static void leaf(GameTestHelper helper) {
        String models = "/assets/" + dev.nooktech.NookTech.MODID + "/models/block/";
        com.google.gson.JsonObject pages = null;
        for (com.google.gson.JsonElement e : DataTests.read(models + "enchanter.json").getAsJsonArray("elements")) {
            if (e.getAsJsonObject().has("name") && e.getAsJsonObject().get("name").getAsString().equals("pages")) {
                pages = e.getAsJsonObject();
            }
        }
        com.google.gson.JsonObject model = DataTests.read(models + "enchanter_leaf.json");
        check(helper, pages != null && model != null && model.getAsJsonArray("elements").size() == 1, "the book's pages and its one leaf are there");
        com.google.gson.JsonObject leaf = model.getAsJsonArray("elements").get(0).getAsJsonObject();
        float[] pFrom = floats(pages.getAsJsonArray("from"));
        float[] pTo = floats(pages.getAsJsonArray("to"));
        float[] from = floats(leaf.getAsJsonArray("from"));
        float[] to = floats(leaf.getAsJsonArray("to"));
        float gutter = (pFrom[0] + pTo[0]) / 2;
        check(helper, from[0] == gutter && to[0] == pTo[0] && from[2] == pFrom[2] && to[2] == pTo[2],
                "the leaf covers the right page, from the gutter (x " + gutter + ") to its edge");
        check(helper, from[1] == pTo[1] && Math.abs(to[1] - pTo[1] - 0.05F) < 1e-4F, "it lies 0.05 over the pages' top (y " + pTo[1] + ")");
        check(helper, leaf.get("rotation").equals(pages.get("rotation")), "it is tilted with the book");
        float[] page = floats(pages.getAsJsonObject("faces").getAsJsonObject("up").getAsJsonArray("uv"));
        float middle = (page[0] + page[2]) / 2;
        float[] up = floats(leaf.getAsJsonObject("faces").getAsJsonObject("up").getAsJsonArray("uv"));
        float[] down = floats(leaf.getAsJsonObject("faces").getAsJsonObject("down").getAsJsonArray("uv"));
        check(helper, java.util.Arrays.equals(up, new float[] {middle, page[1], page[2], page[3]}), "on top, the right page's own face");
        check(helper, java.util.Arrays.equals(down, new float[] {middle, page[3], page[0], page[1]}),
                "under it the left page's, upside down, as it lands on the left page");
        helper.succeed();
    }

    private static float[] floats(com.google.gson.JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = array.get(i).getAsFloat();
        }
        return out;
    }

    private EnchanterTests() {}
}
