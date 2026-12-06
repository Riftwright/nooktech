package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.databank.BankMachineMenu;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobData;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.smithing.PoweredSmithingMenu;
import dev.nooktech.smithing.PoweredSmithingTableBlockEntity;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * The Powered Smithing Table and the Data Bank's collections: a piece trimmed with the template in its slot, one used
 * up; with a template of the bank's, none used up and its own left alone; set to the bank's with no bank, waiting; the
 * netherite upgrade; what it says is missing; the bank learning templates, banner patterns and discs, each used up,
 * drawing its power from the machine beside it; its collections kept through a save and in its item, lost with the rest;
 * the machine's screen - what it would make, a template chosen by its button, the bank's page's slot; its rates.
 */
final class PoweredSmithingTests {
    static void register() {
        test("powered_smithing_table_trims_a_piece_and_uses_up_its_template", 120, PoweredSmithingTests::trims);
        test("powered_smithing_table_uses_the_banks_template_and_none_is_used_up", 160, PoweredSmithingTests::banked);
        test("powered_smithing_table_set_to_the_banks_template_waits_without_the_bank", 60, PoweredSmithingTests::bankAway);
        test("powered_smithing_table_upgrades_to_netherite", 120, PoweredSmithingTests::netherite);
        test("powered_smithing_table_says_what_is_missing", 60, PoweredSmithingTests::missing);
        test("data_bank_learns_templates_patterns_and_discs_from_the_machine_beside_it", 80, PoweredSmithingTests::learns);
        test("data_bank_keeps_its_collections_and_loses_them_with_the_rest", 20, PoweredSmithingTests::kept);
        test("powered_smithing_table_screen_chooses_the_banks_template_and_feeds_the_bank", 60, PoweredSmithingTests::screen);
        test("powered_smithing_table_draws_twenty_and_a_gear_speeds_it", PoweredSmithingTests::rates);
    }

    private static PoweredSmithingTableBlockEntity table(GameTestHelper helper, BlockPos pos, boolean chest, boolean powered) {
        if (chest) {
            helper.setBlock(pos.below(), Blocks.CHEST);
        }
        helper.setBlock(pos, TecBlocks.POWERED_SMITHING_TABLE.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        PoweredSmithingTableBlockEntity table = helper.getBlockEntity(pos, PoweredSmithingTableBlockEntity.class);
        if (powered) {
            table.energy().set((int) table.energy().getCapacityAsLong());
        }
        return table;
    }

    private static MobDataBankBlockEntity bank(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        return helper.getBlockEntity(pos, MobDataBankBlockEntity.class);
    }

    private static ItemStack first(Container container, Item item) {
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                return container.getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    /** A chestplate, a sentry template and redstone: a chestplate trimmed so in the chest below, one template and one redstone used. */
    static void trims(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredSmithingTableBlockEntity table = table(helper, pos, true, true);
        table.setItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE, 2));
        table.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_CHESTPLATE));
        table.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.REDSTONE, 3));
        helper.succeedWhen(() -> {
            ItemStack made = first(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.IRON_CHESTPLATE);
            ArmorTrim trim = made.get(DataComponents.TRIM);
            check(helper, trim != null && trim.pattern().is(TrimPatterns.SENTRY) && trim.material().is(TrimMaterials.REDSTONE),
                    "a chestplate with the sentry trim in redstone in the chest: " + made);
            check(helper, table.getItem(PoweredSmithingTableBlockEntity.TEMPLATE).getCount() == 1
                    && table.getItem(PoweredSmithingTableBlockEntity.ADDITION).getCount() == 2 && table.getItem(PoweredSmithingTableBlockEntity.BASE).isEmpty(),
                    "one template and one redstone used up, the piece gone on");
        });
    }

    /**
     * Beside a Data Bank that has the sentry template, set to it: a helmet is trimmed with it - the coast template in the
     * machine's own slot left as it was, and nothing of the bank's used up. The template lent is the bank's owner's quest
     * book's smithing from the bank.
     */
    static void banked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredSmithingTableBlockEntity table = table(helper, pos, true, true);
        MobDataBankBlockEntity bank = bank(helper, pos.east());
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        bank.setOwner(owner.getUUID());
        bank.collectForTest(Collected.Kind.TEMPLATES, Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        table.choose(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        table.setItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
        table.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_HELMET));
        table.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.GOLD_INGOT));
        helper.onEachTick(() -> table.energy().set((int) table.energy().getCapacityAsLong()));
        helper.succeedWhen(() -> {
            ItemStack made = first(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.IRON_HELMET);
            ArmorTrim trim = made.get(DataComponents.TRIM);
            check(helper, trim != null && trim.pattern().is(TrimPatterns.SENTRY) && trim.material().is(TrimMaterials.GOLD),
                    "a helmet with the bank's sentry trim in gold: " + made);
            check(helper, table.getItem(PoweredSmithingTableBlockEntity.TEMPLATE).is(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE)
                    && table.getItem(PoweredSmithingTableBlockEntity.TEMPLATE).getCount() == 1, "its own template left alone");
            check(helper, bank.has(Collected.Kind.TEMPLATES, Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE), "the bank keeps what it learnt");
            check(helper, bank.uses() == 1 && bank.powered(), "the bank serves it, on its power: " + bank.uses());
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.SMITHING_FROM_BANK), "the template lent earns the bank's owner its quest");
        });
    }

    /** Set to a template of the bank's with no bank beside it: it waits and says so, its own template and its piece untouched. */
    static void bankAway(GameTestHelper helper) {
        PoweredSmithingTableBlockEntity table = table(helper, new BlockPos(2, 2, 2), true, true);
        table.choose(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        table.setItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
        table.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_HELMET));
        table.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.GOLD_INGOT));
        helper.runAfterDelay(50, () -> {
            check(helper, table.machineStatus() == TecStatus.NO_BANK, "it says the bank is not there: " + table.machineStatus());
            check(helper, table.getItem(PoweredSmithingTableBlockEntity.TEMPLATE).getCount() == 1
                    && table.getItem(PoweredSmithingTableBlockEntity.BASE).is(Items.IRON_HELMET)
                    && table.getItem(PoweredSmithingTableBlockEntity.BASE).get(DataComponents.TRIM) == null, "nothing spent, nothing made");
            // its screen's way back needs no bank: the button its own empty template slot sends (r2, Gemini I-01)
            PoweredSmithingMenu menu = PoweredSmithingMenu.server(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), table);
            check(helper, menu.bankState() == 0, "no bank beside it: " + menu.bankState());
            // its screen frames the template red and marks it "!" by what the menu sends (the user, 2026-11-26)
            check(helper, menu.chosen() == Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE && menu.bankAway(),
                    "the menu sends the template it is set to, and that no bank has it: " + menu.chosen());
            check(helper, menu.clickMenuButton(helper.makeMockPlayer(GameType.SURVIVAL), PoweredSmithingMenu.CLEAR_TEMPLATE) && table.chosen() == null,
                    "with no bank its screen still sets it back to its own slot");
            check(helper, !table.bankAway() && table.template().is(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE), "back on its own slot's template");
            // one set to a thing that is no template any more (a mod gone) is set back the same way
            table.choose(Items.DIRT);
            check(helper, table.bankAway(), "set to what no bank can hold, it waits");
            check(helper, menu.clickMenuButton(helper.makeMockPlayer(GameType.SURVIVAL), PoweredSmithingMenu.CLEAR_TEMPLATE) && !table.bankAway(),
                    "and is set back too");
            helper.succeed();
        });
    }

    /** The netherite upgrade: a diamond pickaxe, the template and a netherite ingot make a netherite pickaxe. */
    static void netherite(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredSmithingTableBlockEntity table = table(helper, pos, true, true);
        table.setItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        table.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.DIAMOND_PICKAXE));
        table.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.NETHERITE_INGOT));
        helper.succeedWhen(() -> {
            check(helper, !first(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.NETHERITE_PICKAXE).isEmpty(),
                    "a netherite pickaxe in the chest");
            check(helper, table.getItem(PoweredSmithingTableBlockEntity.TEMPLATE).isEmpty() && table.getItem(PoweredSmithingTableBlockEntity.ADDITION).isEmpty(),
                    "the template and the ingot used up");
        });
    }

    /**
     * With a piece and no template it says so; with a template and no material, or a trim the piece has already, that
     * these make nothing; with nothing in, it idles. What each slot takes is what the smithing table's own takes.
     */
    static void missing(GameTestHelper helper) {
        PoweredSmithingTableBlockEntity none = table(helper, new BlockPos(1, 2, 1), true, true);
        none.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_BOOTS));
        none.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.COPPER_INGOT));
        PoweredSmithingTableBlockEntity bare = table(helper, new BlockPos(4, 2, 1), true, true);
        bare.setItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE));
        bare.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_BOOTS));
        PoweredSmithingTableBlockEntity same = table(helper, new BlockPos(1, 2, 4), true, true);
        ItemStack trimmed = new ItemStack(Items.IRON_BOOTS);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        trimmed.set(DataComponents.TRIM, new ArmorTrim(registries.lookupOrThrow(net.minecraft.core.registries.Registries.TRIM_MATERIAL)
                .getOrThrow(TrimMaterials.COPPER), registries.lookupOrThrow(net.minecraft.core.registries.Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SENTRY)));
        same.setItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE));
        same.setItem(PoweredSmithingTableBlockEntity.BASE, trimmed);
        same.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.COPPER_INGOT));
        PoweredSmithingTableBlockEntity idle = table(helper, new BlockPos(4, 2, 4), true, true);
        check(helper, idle.canPlaceItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE))
                && !idle.canPlaceItem(PoweredSmithingTableBlockEntity.TEMPLATE, new ItemStack(Items.IRON_INGOT)), "its top slot takes templates");
        check(helper, idle.canPlaceItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_CHESTPLATE))
                && !idle.canPlaceItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.DIRT)), "its piece's slot takes armour, no dirt");
        check(helper, idle.canPlaceItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.AMETHYST_SHARD))
                && !idle.canPlaceItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.DIRT)), "its material's slot takes materials");
        check(helper, idle.getSlotsForFace(Direction.DOWN)[0] == PoweredSmithingTableBlockEntity.OUTPUT && idle.getSlotsForFace(Direction.UP).length == 3,
                "fed from above, emptied below");
        helper.runAfterDelay(40, () -> {
            check(helper, none.machineStatus() == TecStatus.NO_TEMPLATE, "a piece and no template: " + none.machineStatus());
            check(helper, bare.machineStatus() == TecStatus.NO_SMITHING, "a template and no material: " + bare.machineStatus());
            check(helper, same.machineStatus() == TecStatus.NO_SMITHING && same.getItem(PoweredSmithingTableBlockEntity.TEMPLATE).getCount() == 1,
                    "the trim it has already is not put on again: " + same.machineStatus());
            check(helper, idle.machineStatus() == TecStatus.IDLE, "nothing in: " + idle.machineStatus());
            helper.succeed();
        });
    }

    /**
     * A bank beside a powered machine and nothing else draws on the machine, and learns what stands in its collecting
     * slots - a template, a banner pattern, a disc, each used up; one it has already stays; nothing else is taken.
     */
    static void learns(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredSmithingTableBlockEntity table = table(helper, pos, false, true);
        MobDataBankBlockEntity bank = bank(helper, pos.east());
        Container slots = bank.collecting();
        helper.runAfterDelay(15, () -> {
            check(helper, bank.powered() && bank.uses() == 1, "it has power from the machine beside it: " + bank.uses());
            check(helper, table.energy().getAmountAsLong() < table.energy().getCapacityAsLong(), "which paid for it");
            check(helper, slots.canPlaceItem(0, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE)) && !slots.canPlaceItem(0, new ItemStack(Items.DIRT))
                    && !slots.canPlaceItem(0, new ItemStack(Items.MUSIC_DISC_13)), "its first slot takes smithing templates alone");
            check(helper, slots.canPlaceItem(1, new ItemStack(Items.CREEPER_BANNER_PATTERN)) && !slots.canPlaceItem(1, new ItemStack(Items.PAPER)),
                    "its second banner patterns");
            check(helper, slots.canPlaceItem(2, new ItemStack(Items.MUSIC_DISC_13)) && !slots.canPlaceItem(2, new ItemStack(Items.CREEPER_BANNER_PATTERN)),
                    "its third music discs");
            slots.setItem(0, new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE, 2));
            slots.setItem(1, new ItemStack(Items.CREEPER_BANNER_PATTERN));
            slots.setItem(2, new ItemStack(Items.MUSIC_DISC_13));
        });
        helper.runAfterDelay(40, () -> {
            check(helper, bank.has(Collected.Kind.TEMPLATES, Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE)
                    && bank.has(Collected.Kind.PATTERNS, Items.CREEPER_BANNER_PATTERN) && bank.has(Collected.Kind.DISCS, Items.MUSIC_DISC_13),
                    "all three learnt");
            check(helper, slots.getItem(0).getCount() == 1 && slots.getItem(1).isEmpty() && slots.getItem(2).isEmpty(),
                    "each used up, the second template it has already left: " + slots.getItem(0));
            check(helper, bank.hasData() && bank.collected(Collected.Kind.TEMPLATES).size() == 1, "and they are its data");
            helper.succeed();
        });
    }

    /**
     * Its collections go through a save and into its item, as its book does, and an old save - with none - reads as
     * before; ten hours without power take them with the rest.
     */
    static void kept(GameTestHelper helper) {
        MobDataBankBlockEntity bank = bank(helper, new BlockPos(2, 2, 2));
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        bank.collectForTest(Collected.Kind.TEMPLATES, Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        bank.collectForTest(Collected.Kind.TEMPLATES, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
        bank.collectForTest(Collected.Kind.DISCS, Items.MUSIC_DISC_CAT);
        CompoundTag tag = bank.saveWithoutMetadata(registries);
        MobDataBankBlockEntity other = bank(helper, new BlockPos(4, 2, 2));
        other.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        check(helper, other.collected(Collected.Kind.TEMPLATES).size() == 2 && other.has(Collected.Kind.DISCS, Items.MUSIC_DISC_CAT)
                && other.collected(Collected.Kind.PATTERNS).isEmpty(), "read back from a save, in the order learnt: " + other.collected(Collected.Kind.TEMPLATES));
        check(helper, other.collected(Collected.Kind.TEMPLATES).iterator().next().equals(Identifier.withDefaultNamespace("sentry_armor_trim_smithing_template")),
                "the first learnt first");
        MobData data = bank.collectComponents().get(TecComponents.MOB_DATA.get());
        check(helper, data != null && data.collected().templates().size() == 2 && data.hasData(), "and in its item: " + data);
        MobData old = new MobData(java.util.List.of(), java.util.List.of(), 0L, 0L, java.util.Optional.empty());
        check(helper, old.collected().isEmpty() && !old.hasData(), "a bank from before has none");
        check(helper, BankMachineMenu.memory(bank, Collected.Kind.TEMPLATES).get(DataComponents.CONTAINER).nonEmptyItems().iterator().hasNext(),
                "what it has learnt crosses to a screen as one stack's contents");
        // once it has ticked (its clock starts at its first tick), with nothing beside it to power it
        helper.runAfterDelay(3, () -> {
            bank.period(helper.getLevel(), helper.getLevel().getGameTime() + MobDataBankBlockEntity.DATA_LIFE + 100);
            check(helper, !bank.hasData() && bank.collected(Collected.Kind.TEMPLATES).isEmpty() && bank.collected(Collected.Kind.DISCS).isEmpty(),
                    "ten hours without power take the collections with the rest");
            helper.succeed();
        });
    }

    /**
     * Its screen: what it would make is sent; a template the bank has, clicked, is the one in use, and clicked again the
     * machine's own slot's; one the bank has not does nothing; on the bank's page a shift-clicked template goes into the
     * bank's slot; and the client is told which pattern each template lays.
     */
    static void screen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredSmithingTableBlockEntity table = table(helper, pos, false, true);
        MobDataBankBlockEntity bank = bank(helper, pos.east());
        bank.collectForTest(Collected.Kind.TEMPLATES, Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        var patterns = PoweredSmithingTableBlockEntity.patterns(helper.getLevel().getServer());
        check(helper, Identifier.withDefaultNamespace("sentry").equals(patterns.get(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE))
                && !patterns.containsKey(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) && patterns.size() >= 18, "each trim template's pattern: " + patterns.size());
        helper.onEachTick(() -> table.energy().set((int) table.energy().getCapacityAsLong()));
        helper.runAfterDelay(15, () -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            PoweredSmithingMenu menu = PoweredSmithingMenu.server(1, player.getInventory(), table);
            check(helper, menu.bankState() == 2 && menu.learnt().equals(java.util.List.of(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE)),
                    "the bank's state and what it has learnt: " + menu.bankState() + " " + menu.learnt());
            table.setItem(PoweredSmithingTableBlockEntity.BASE, new ItemStack(Items.IRON_LEGGINGS));
            table.setItem(PoweredSmithingTableBlockEntity.ADDITION, new ItemStack(Items.EMERALD));
            check(helper, menu.made().isEmpty(), "with no template it makes nothing");
            int sentry = menu.all().indexOf(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
            int coast = menu.all().indexOf(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE);
            check(helper, sentry >= 0 && coast >= 0 && menu.all().size() >= 19, "every template has its place: " + menu.all().size());
            menu.clickMenuButton(player, PoweredSmithingMenu.TEMPLATE_BUTTON + coast);
            check(helper, table.chosen() == null, "a template the bank has not is not chosen");
            menu.clickMenuButton(player, PoweredSmithingMenu.TEMPLATE_BUTTON + sentry);
            check(helper, !menu.bankAway(), "the bank has it, with power: not marked as out of reach");
            check(helper, table.chosen() == Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE && menu.chosen() == Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE,
                    "one it has is: " + table.chosen());
            ArmorTrim trim = menu.made().get(DataComponents.TRIM);
            check(helper, menu.made().is(Items.IRON_LEGGINGS) && trim != null && trim.pattern().is(TrimPatterns.SENTRY) && trim.material().is(TrimMaterials.EMERALD),
                    "and the screen is sent what it would make: " + menu.made());
            menu.clickMenuButton(player, PoweredSmithingMenu.TEMPLATE_BUTTON + sentry);
            check(helper, table.chosen() == null, "clicked again, its own slot's again");
            // the bank's page: a template shift-clicked from the inventory goes into the bank's slot
            player.getInventory().setItem(9, new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
            menu.clickMenuButton(player, BankMachineMenu.BANK_PAGE);
            int from = menu.slots.size() - 36;
            check(helper, menu.onBankPage() && menu.slots.get(menu.collectSlot()).isActive() && !menu.slots.get(0).isActive(),
                    "on the bank's page its slot is shown, the machine's hidden");
            menu.quickMoveStack(player, from);
            check(helper, bank.collecting().getItem(Collected.Kind.TEMPLATES.ordinal()).is(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE),
                    "the template went into the bank's slot: " + bank.collecting().getItem(0));
        });
        helper.runAfterDelay(40, () -> {
            check(helper, bank.has(Collected.Kind.TEMPLATES, Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE) && bank.collecting().getItem(0).isEmpty(),
                    "and the bank learnt it");
            helper.succeed();
        });
    }

    /** A piece in forty ticks at 20 FE/t; a diamond gear works four times as fast at 5.6 times the power. */
    static void rates(GameTestHelper helper) {
        PoweredSmithingTableBlockEntity table = table(helper, new BlockPos(2, 2, 2), true, true);
        check(helper, PoweredSmithingTableBlockEntity.job() == 40 && table.guiEnergyRate() == 20, "a piece in forty ticks at 20 FE/t: " + table.guiEnergyRate());
        table.setItem(PoweredSmithingTableBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Math.abs(table.gear().speed() - 4) < 1e-9 && Math.abs(table.energyPerTick() - 20 * 5.6) < 0.01,
                "a diamond gear: four times as fast at 5.6 times the power: " + table.energyPerTick());
        helper.succeed();
    }
}
