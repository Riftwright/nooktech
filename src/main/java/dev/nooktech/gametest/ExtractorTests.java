package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.enchanting.EnchantmentExtractorBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.fluid.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The Enchantment Extractor: one enchantment off an item onto a book, the item otherwise exactly as it was; a book of
 * several split one per book; curses never off; the anvil's full price paid in liquid experience, and power; a chosen
 * kind passing on what comes in without it; the job waiting for a book; the choice kept in a save.
 */
final class ExtractorTests {
    static void register() {
        test("an_extractor_takes_unbreaking_off_leggings_onto_a_book", 300, ExtractorTests::leggings);
        test("an_extractor_splits_a_book_of_several_one_per_book", 300, ExtractorTests::split);
        test("an_extractor_never_takes_a_curse_off", 40, ExtractorTests::curses);
        test("an_extractor_charges_the_anvils_full_price_and_power", 300, ExtractorTests::cost);
        test("an_extractors_chosen_kind_passes_on_what_lacks_it", 40, ExtractorTests::passes);
        test("an_extractor_waits_for_a_book_and_a_choice", 40, ExtractorTests::waits);
        test("an_extractor_keeps_its_choice_and_experience_when_saved", 20, ExtractorTests::saved);
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    /** An extractor at {@code pos} over a chest, powered, full of liquid experience, with {@code books} books. */
    private static EnchantmentExtractorBlockEntity extractor(GameTestHelper helper, BlockPos pos, int books) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.ENCHANTMENT_EXTRACTOR.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        EnchantmentExtractorBlockEntity machine = helper.getBlockEntity(pos, EnchantmentExtractorBlockEntity.class);
        machine.energy().set((int) machine.energy().getCapacityAsLong());
        Tanks.set((FluidStacksResourceHandler) machine.fluids(), ExperienceFluids.SOURCE.get(), EnchantmentExtractorBlockEntity.TANK);
        if (books > 0) {
            machine.setItem(EnchantmentExtractorBlockEntity.BOOKS, new ItemStack(Items.BOOK, books));
        }
        return machine;
    }

    private static List<ItemStack> chest(GameTestHelper helper, BlockPos pos) {
        Container chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (!chest.getItem(i).isEmpty()) {
                all.add(chest.getItem(i));
            }
        }
        return all;
    }

    private static ItemEnchantments on(ItemStack stack) {
        return EnchantmentHelper.getEnchantmentsForCrafting(stack);
    }

    /**
     * Diamond leggings with Unbreaking III and Protection IV, worn 100 and with a repair cost of 5: Unbreaking III comes
     * off onto a book (no repair cost of its own), the leggings keep Protection IV, their 100 damage and their cost. The
     * one taken off counts to the extractor's owner.
     */
    static void leggings(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        EnchantmentExtractorBlockEntity machine = extractor(helper, pos, 3);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        machine.setOwner(owner.getUUID());
        Holder<Enchantment> unbreaking = enchantment(helper, Enchantments.UNBREAKING);
        Holder<Enchantment> protection = enchantment(helper, Enchantments.PROTECTION);
        ItemStack leggings = new ItemStack(Items.DIAMOND_LEGGINGS);
        leggings.enchant(unbreaking, 3);
        leggings.enchant(protection, 4);
        leggings.setDamageValue(100);
        leggings.set(DataComponents.REPAIR_COST, 5);
        machine.setItem(EnchantmentExtractorBlockEntity.INPUT, leggings);
        machine.choose(Enchantments.UNBREAKING);
        helper.succeedWhen(() -> {
            List<ItemStack> out = chest(helper, pos);
            check(helper, out.size() == 2, "a book and the leggings below: " + out);
            ItemStack book = out.stream().filter(s -> s.is(Items.ENCHANTED_BOOK)).findFirst().orElse(ItemStack.EMPTY);
            ItemStack legs = out.stream().filter(s -> s.is(Items.DIAMOND_LEGGINGS)).findFirst().orElse(ItemStack.EMPTY);
            check(helper, on(book).size() == 1 && on(book).getLevel(unbreaking) == 3, "the book carries Unbreaking III alone: " + on(book));
            check(helper, book.getOrDefault(DataComponents.REPAIR_COST, 0) == 0, "the new book starts with no repair cost");
            check(helper, on(legs).getLevel(unbreaking) == 0 && on(legs).getLevel(protection) == 4 && on(legs).size() == 1,
                    "the leggings keep Protection IV only: " + on(legs));
            check(helper, legs.getDamageValue() == 100, "their damage as it was: " + legs.getDamageValue());
            check(helper, legs.getOrDefault(DataComponents.REPAIR_COST, 0) == 5, "their repair cost as it was");
            check(helper, machine.getItem(EnchantmentExtractorBlockEntity.BOOKS).getCount() == 2, "one book used");
            check(helper, TecStats.value(owner, TecStats.ENCHANTMENTS_EXTRACTED) == 1,
                    "one extraction counted: " + TecStats.value(owner, TecStats.ENCHANTMENTS_EXTRACTED));
        });
    }

    /** A book of Sharpness V and Looting III, Sharpness chosen: a book of Sharpness V and a book of Looting III. */
    static void split(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        EnchantmentExtractorBlockEntity machine = extractor(helper, pos, 1);
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        Holder<Enchantment> looting = enchantment(helper, Enchantments.LOOTING);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(sharpness, 5);
        book.enchant(looting, 3);
        check(helper, EnchantmentExtractorBlockEntity.takesInput(book), "a book of two goes in");
        ItemStack single = new ItemStack(Items.ENCHANTED_BOOK);
        single.enchant(looting, 1);
        check(helper, !EnchantmentExtractorBlockEntity.takesInput(single), "a book of one has nothing to split and is not taken");
        check(helper, !EnchantmentExtractorBlockEntity.takesInput(new ItemStack(Items.DIAMOND_SWORD)), "nor is a plain item");
        machine.setItem(EnchantmentExtractorBlockEntity.INPUT, book);
        machine.choose(Enchantments.SHARPNESS);
        helper.succeedWhen(() -> {
            List<ItemStack> out = chest(helper, pos);
            check(helper, out.size() == 2 && out.stream().allMatch(s -> s.is(Items.ENCHANTED_BOOK) && on(s).size() == 1),
                    "two books of one enchantment each: " + out);
            check(helper, out.stream().anyMatch(s -> on(s).getLevel(sharpness) == 5), "one of Sharpness V");
            check(helper, out.stream().anyMatch(s -> on(s).getLevel(looting) == 3), "one of Looting III");
        });
    }

    /**
     * A chestplate of Curse of Binding and Mending: its list shows the curse not to be had, a click on its row does
     * nothing; chosen anyway (as a data pack might leave it), the chestplate passes on with its curse.
     */
    static void curses(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        EnchantmentExtractorBlockEntity machine = extractor(helper, pos, 1);
        Holder<Enchantment> binding = enchantment(helper, Enchantments.BINDING_CURSE);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.enchant(binding, 1);
        chest.enchant(enchantment(helper, Enchantments.MENDING), 1);
        machine.setItem(EnchantmentExtractorBlockEntity.INPUT, chest);
        List<EnchantmentExtractorBlockEntity.Entry> rows = EnchantmentExtractorBlockEntity.entries(chest, helper.getLevel().registryAccess());
        int curse = -1;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).enchantment().equals(binding)) {
                curse = i;
            }
        }
        check(helper, curse >= 0 && !rows.get(curse).extractable(), "the curse is listed and not to be had");
        check(helper, !machine.clickRow(curse) && machine.chosen() == null, "a click on the curse's row chooses nothing");
        machine.choose(Enchantments.BINDING_CURSE);
        helper.succeedWhen(() -> {
            List<ItemStack> out = chest(helper, pos);
            check(helper, out.size() == 1 && on(out.get(0)).getLevel(binding) == 1 && on(out.get(0)).size() == 2,
                    "the chestplate passes on, curse and all: " + out);
            check(helper, machine.getItem(EnchantmentExtractorBlockEntity.BOOKS).getCount() == 1, "no book used");
        });
    }

    /**
     * Unbreaking III costs 6 levels (its anvil cost 2 times its level), priced at a level-30 player's 102 points a level
     * as the Enchanter prices its levels: 612 points, 12,240 mB; and it draws power while it works.
     */
    static void cost(GameTestHelper helper) {
        Holder<Enchantment> unbreaking = enchantment(helper, Enchantments.UNBREAKING);
        check(helper, EnchantmentExtractorBlockEntity.levels(unbreaking, 3) == 6, "Unbreaking III is six levels at the anvil");
        check(helper, EnchantmentExtractorBlockEntity.POINTS_PER_LEVEL == 102
                && EnchantmentExtractorBlockEntity.experience(6) == 12_240, "six levels are 612 points, 12,240 mB");
        check(helper, EnchantmentExtractorBlockEntity.experience(EnchantmentExtractorBlockEntity.MOST_LEVELS) <= EnchantmentExtractorBlockEntity.TANK,
                "its tank holds the dearest job");
        BlockPos pos = new BlockPos(2, 2, 2);
        EnchantmentExtractorBlockEntity machine = extractor(helper, pos, 1);
        int energy = machine.energyStored();
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.enchant(unbreaking, 3);
        machine.setItem(EnchantmentExtractorBlockEntity.INPUT, pick);
        machine.choose(Enchantments.UNBREAKING);
        helper.succeedWhen(() -> {
            check(helper, chest(helper, pos).size() == 2, "the job done");
            check(helper, machine.experience() == EnchantmentExtractorBlockEntity.TANK - 12_240, "12,240 mB paid: " + machine.experience());
            check(helper, machine.energyStored() < energy - EnchantmentExtractorBlockEntity.FE_PER_TICK * 100,
                    "power drawn while it worked: " + machine.energyStored());
        });
    }

    /** Unbreaking chosen, a sword with Sharpness alone comes in: handed on below unchanged, nothing paid. */
    static void passes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        EnchantmentExtractorBlockEntity machine = extractor(helper, pos, 2);
        machine.choose(Enchantments.UNBREAKING);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(enchantment(helper, Enchantments.SHARPNESS), 2);
        sword.setDamageValue(7);
        ItemStack copy = sword.copy();
        machine.setItem(EnchantmentExtractorBlockEntity.INPUT, sword);
        helper.succeedWhen(() -> {
            List<ItemStack> out = chest(helper, pos);
            check(helper, out.size() == 1 && ItemStack.matches(out.get(0), copy), "the sword passes on as it came: " + out);
            check(helper, machine.getItem(EnchantmentExtractorBlockEntity.BOOKS).getCount() == 2
                    && machine.experience() == EnchantmentExtractorBlockEntity.TANK, "nothing paid");
            check(helper, Enchantments.UNBREAKING.equals(machine.chosen()), "its kind still chosen");
        });
    }

    /** With nothing chosen it says so and keeps the item; chosen with no book, it says it needs one. */
    static void waits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        EnchantmentExtractorBlockEntity machine = extractor(helper, pos, 0);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.enchant(enchantment(helper, Enchantments.EFFICIENCY), 2);
        machine.setItem(EnchantmentExtractorBlockEntity.INPUT, pick);
        helper.runAfterDelay(5, () -> {
            check(helper, machine.machineStatus() == TecStatus.NO_CHOICE, "no choice yet: " + machine.machineStatus());
            check(helper, !machine.getItem(EnchantmentExtractorBlockEntity.INPUT).isEmpty(), "the item kept, not passed on");
            check(helper, machine.clickRow(0) && Enchantments.EFFICIENCY.equals(machine.chosen()), "its row clicked chooses it");
            helper.runAfterDelay(5, () -> {
                check(helper, machine.machineStatus() == TecStatus.NO_BOOK, "no book: " + machine.machineStatus());
                check(helper, machine.clickRow(0) && machine.chosen() == null, "clicked again, none chosen");
                helper.succeed();
            });
        });
    }

    /** Its choice and its liquid experience survive a save, and its item keeps its experience when broken. */
    static void saved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        EnchantmentExtractorBlockEntity machine = extractor(helper, pos, 0);
        machine.choose(Enchantments.MENDING);
        Tanks.set((FluidStacksResourceHandler) machine.fluids(), ExperienceFluids.SOURCE.get(), 4_000);
        EnchantmentExtractorBlockEntity loaded = SaveTests.reload(helper, pos, EnchantmentExtractorBlockEntity.class);
        check(helper, Enchantments.MENDING.equals(loaded.chosen()), "its choice kept: " + loaded.chosen());
        check(helper, loaded.experience() == 4_000, "its experience kept: " + loaded.experience());
        helper.succeed();
    }
}
