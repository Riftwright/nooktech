package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.UUID;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecStats;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.advancement.TecWorks;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.ArcFurnaceBlockEntity;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.ConverterBlockEntity;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * The add-on's statistics (advancement.TecStats): counted to a machine's owner as its machine works - here or away, what
 * was done while away counted when they next join - "Steel Town" on the 1,000th steel; a machine of no owner counts to
 * no one. And the judges asked over time: the works of one day (TecWorks), the barrels moved three times over
 * (TecTriggers#didNext), an owner's judge kept for them while away (TecTriggers#didOwner). The steelworks' and the Wire
 * Drawer's counts as they work.
 */
final class StatTests {
    static void register() {
        test("a_machines_work_counts_to_its_owner_here_or_away", StatTests::owner);
        test("the_thousandth_steel_earns_steel_town", StatTests::steelTown);
        test("the_works_of_one_day_are_the_centrifuge_bank_and_quarry_together", StatTests::works);
        test("a_judge_asked_three_times_counts_each_once", StatTests::next);
        test("an_owners_judge_waits_for_them_while_away", StatTests::owed);
        test("the_blast_furnace_counts_its_pig_iron_and_earns_blowing_in", 400, StatTests::blastFurnace);
        test("the_converter_and_the_arc_furnace_count_their_steel", 400, StatTests::steel);
        test("the_wire_drawer_counts_the_wire_it_draws", 200, StatTests::wire);
        test("the_soul_soil_finds_tag_holds_every_find", StatTests::findsTag);
    }

    /**
     * #nooktech:soul_soil_finds (tools/gen_data.py, for the pack's quest of a find through Nookworks' machine_job trigger)
     * holds every item sifting soul soil can find (SoulSoilFinds#all), and nothing else.
     */
    static void findsTag(GameTestHelper helper) {
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, NookTech.id("soul_soil_finds"));
        java.util.Set<net.minecraft.world.item.Item> finds = new java.util.HashSet<>();
        for (ItemStack find : dev.nooktech.sifter.SoulSoilFinds.all(helper.getLevel())) {
            finds.add(find.getItem());
        }
        java.util.Set<net.minecraft.world.item.Item> tagged = new java.util.HashSet<>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> tagged.add(holder.value()));
        java.util.Set<net.minecraft.world.item.Item> missing = new java.util.HashSet<>(finds);
        missing.removeAll(tagged);
        java.util.Set<net.minecraft.world.item.Item> extra = new java.util.HashSet<>(tagged);
        extra.removeAll(finds);
        check(helper, missing.isEmpty() && extra.isEmpty(), "the tag is the finds: missing " + missing + ", besides " + extra);
        helper.succeed();
    }

    /**
     * Credited to an owner in the game, their statistic goes up at once; to one away, it waits in the world and is theirs
     * when they join; to no owner, nothing. A block statistic (a Block Placer's) counts by its block.
     */
    static void owner(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        TecStats.credit(helper.getLevel(), player.getUUID(), TecStats.WOOD_CUT, 5);
        check(helper, TecStats.value(player, TecStats.WOOD_CUT) == 5, "five counted at once: " + TecStats.value(player, TecStats.WOOD_CUT));
        TecStats.credit(helper.getLevel(), null, TecStats.WOOD_CUT, 5);
        check(helper, TecStats.value(player, TecStats.WOOD_CUT) == 5, "no owner, no one's");
        TecStats.credit(helper.getLevel(), player.getUUID(), TecStats.PLACED_BY_MACHINE.get(), Blocks.COARSE_DIRT, 2);
        check(helper, player.getStats().getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.COARSE_DIRT) == 2
                && player.getStats().getValue(TecStats.PLACED_BY_MACHINE.get(), Blocks.DIRT) == 0, "by the block");
        // away: the player out of the server's list, the count kept, and theirs when they are back
        MinecraftServer server = helper.getLevel().getServer();
        server.getPlayerList().remove(player);
        TecStats.credit(helper.getLevel(), player.getUUID(), TecStats.WOOD_CUT, 7);
        TecStats.credit(helper.getLevel(), player.getUUID(), TecStats.BROKEN_BY_MACHINE.get(), Blocks.DIRT, 3);
        check(helper, TecStats.value(player, TecStats.WOOD_CUT) == 5, "away, not yet: " + TecStats.value(player, TecStats.WOOD_CUT));
        TecStats.settle(player);
        check(helper, TecStats.value(player, TecStats.WOOD_CUT) == 12, "back, theirs: " + TecStats.value(player, TecStats.WOOD_CUT));
        check(helper, player.getStats().getValue(TecStats.BROKEN_BY_MACHINE.get(), Blocks.DIRT) == 3, "the block one too");
        TecStats.settle(player);
        check(helper, TecStats.value(player, TecStats.WOOD_CUT) == 12, "counted once only");
        check(helper, Stats.CUSTOM.contains(TecStats.STEEL_MADE.get()), "the statistics are made");
        helper.succeed();
    }

    /** Steel Town: earned as the 1,000th steel is counted to its owner, not before. */
    static void steelTown(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        TecStats.credit(helper.getLevel(), player.getUUID(), TecStats.STEEL_MADE, TecStats.STEEL_TOWN - 1);
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.STEEL_TOWN), "999 is not yet");
        TecStats.credit(helper.getLevel(), player.getUUID(), TecStats.STEEL_MADE, 1);
        check(helper, TecGameTests.earned(helper, player, TecTriggers.STEEL_TOWN), "the thousandth earns Steel Town");
        helper.succeed();
    }

    /** The three kinds of work within one day: two of them are not enough; all three are; a day apart they are not. */
    static void works(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        UUID owner = player.getUUID();
        TecWorks.worked(helper.getLevel(), owner, TecWorks.Kind.CENTRIFUGE);
        TecWorks.worked(helper.getLevel(), owner, TecWorks.Kind.QUARRY);
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.WORKS_RUNNING), "two of three");
        TecWorks.worked(helper.getLevel(), null, TecWorks.Kind.DATA_BANK);
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.WORKS_RUNNING), "another's bank is not theirs");
        TecWorks.worked(helper.getLevel(), owner, TecWorks.Kind.DATA_BANK);
        check(helper, TecGameTests.earned(helper, player, TecTriggers.WORKS_RUNNING), "all three the same day");
        helper.succeed();
    }

    /** Asked three times over (barrels moved): each time meets one criterion more, done at the third. */
    static void next(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        var advancement = helper.getLevel().getServer().getAdvancements().get(NookTech.id(TecTriggers.BARRELS_MOVED));
        for (int i = 1; i <= 3; i++) {
            check(helper, !TecGameTests.earned(helper, player, TecTriggers.BARRELS_MOVED), "not before the third: " + i);
            TecTriggers.didNext(player, TecTriggers.BARRELS_MOVED);
            int met = 0;
            for (String criterion : advancement.value().criteria().keySet()) {
                met += player.getAdvancements().getOrStartProgress(advancement).getCriterion(criterion).isDone() ? 1 : 0;
            }
            check(helper, met == i, "met " + met + " of " + i);
        }
        check(helper, TecGameTests.earned(helper, player, TecTriggers.BARRELS_MOVED), "done at the third");
        helper.succeed();
    }

    /** A judge of an owner's machine, earned while they are away: theirs when they are back. */
    static void owed(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        helper.getLevel().getServer().getPlayerList().remove(player);
        TecTriggers.didOwner(helper.getLevel(), player.getUUID(), TecTriggers.ROPEWAY_CARGO);
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.ROPEWAY_CARGO), "away, not yet");
        TecStats.settle(player);
        check(helper, TecGameTests.earned(helper, player, TecTriggers.ROPEWAY_CARGO), "back, theirs");
        helper.succeed();
    }

    /**
     * A built Blast Furnace of a player's, its two sinter smelted: two pig iron counted to its owner, Blowing In for the one
     * at the furnace, and the quest book's sinter judge.
     */
    static void blastFurnace(GameTestHelper helper) {
        SteelTests.build(helper, BrickStructure.BLAST_FURNACE, SteelTests.FRONT, TecBlocks.BLAST_FURNACE.get());
        BlastFurnaceBlockEntity furnace = helper.getBlockEntity(SteelTests.FRONT, BlastFurnaceBlockEntity.class);
        ServerPlayer owner = ProgressTests.near(helper, SteelTests.FRONT);
        furnace.setOwner(owner.getUUID());
        furnace.setItem(BlastFurnaceBlockEntity.ORE, new ItemStack(TecItems.SINTER.get(), 2));
        furnace.setItem(BlastFurnaceBlockEntity.COKE, new ItemStack(TecItems.COKE.get(), 2));
        check(helper, !TecGameTests.earned(helper, owner, TecTriggers.PIG_IRON_TAPPED), "nothing tapped yet");
        helper.succeedWhen(() -> {
            check(helper, TecStats.value(owner, TecStats.PIG_IRON_MADE) == 2, "two pig iron counted: " + TecStats.value(owner, TecStats.PIG_IRON_MADE));
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.PIG_IRON_TAPPED), "Blowing In at the furnace");
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.SINTER_SMELTED), "of sinter: the quest book's");
        });
    }

    /** Two pig iron blown and four scrap melted: two steel each, the arc's two of scrap too, counted to their owner. */
    static void steel(GameTestHelper helper) {
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        BlockPos converterAt = new BlockPos(1, 2, 1);
        helper.setBlock(converterAt.below(), Blocks.CHEST);
        helper.setBlock(converterAt, TecBlocks.CONVERTER.get());
        ConverterBlockEntity converter = helper.getBlockEntity(converterAt, ConverterBlockEntity.class);
        converter.setOwner(owner.getUUID());
        converter.setItem(ConverterBlockEntity.INPUT, new ItemStack(TecItems.PIG_IRON.get(), 2));
        BlockPos arcAt = new BlockPos(4, 2, 4);
        helper.setBlock(arcAt.below(), Blocks.CHEST);
        helper.setBlock(arcAt, TecBlocks.ARC_FURNACE.get());
        ArcFurnaceBlockEntity arc = helper.getBlockEntity(arcAt, ArcFurnaceBlockEntity.class);
        arc.setOwner(owner.getUUID());
        arc.setItem(ArcFurnaceBlockEntity.INPUT, new ItemStack(ModRecycling.SCRAP.get(), 2 * ArcFurnaceBlockEntity.SCRAP_PER_STEEL));
        arc.setItem(ArcFurnaceBlockEntity.ELECTRODE, new ItemStack(TecItems.GRAPHITE_ELECTRODE.get()));
        helper.onEachTick(() -> {
            converter.energy().set(ConverterBlockEntity.CAPACITY);
            arc.energy().set(ArcFurnaceBlockEntity.CAPACITY);
        });
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(converterAt.below(), ChestBlockEntity.class), TecItems.STEEL_INGOT.get()) == 2
                    && countIn(helper.getBlockEntity(arcAt.below(), ChestBlockEntity.class), TecItems.STEEL_INGOT.get()) == 2, "four steel made");
            check(helper, TecStats.value(owner, TecStats.STEEL_MADE) == 4, "four steel counted: " + TecStats.value(owner, TecStats.STEEL_MADE));
            check(helper, TecStats.value(owner, TecStats.STEEL_FROM_SCRAP) == 2, "two of scrap: " + TecStats.value(owner, TecStats.STEEL_FROM_SCRAP));
        });
    }

    /** An ingot drawn into four wire: four counted to the drawer's owner; another's drawer, of no owner, counts to no one. */
    static void wire(GameTestHelper helper) {
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, TecBlocks.WIRE_DRAWER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        WireDrawerBlockEntity drawer = helper.getBlockEntity(pos, WireDrawerBlockEntity.class);
        drawer.setOwner(owner.getUUID());
        drawer.setItem(WireDrawerBlockEntity.INPUT, new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT));
        helper.onEachTick(() -> drawer.energy().set((int) drawer.energy().getCapacityAsLong()));
        helper.succeedWhen(() -> check(helper, TecStats.value(owner, TecStats.WIRE_DRAWN) == 4,
                "four wire counted: " + TecStats.value(owner, TecStats.WIRE_DRAWN)));
    }

    private StatTests() {}
}
