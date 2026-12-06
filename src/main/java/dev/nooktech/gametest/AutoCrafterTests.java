package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.nooktech.TecNetwork;
import dev.nooktech.advancement.TecStats;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Auto Crafter: a pattern of ghosts crafted by the game's own recipes from a stock fed in, one a second, faster with a
 * gear; what it makes and what a recipe leaves into the container below, or waiting in its output for room; its stock
 * taking only the pattern's items, spread evenly whether a hopper drips them in or a pipe pours a stack; a changed
 * pattern's old stock handed below; its screen's ghost cells, its shift-click and its statuses; a comparator reading
 * its stock.
 */
final class AutoCrafterTests {
    static void register() {
        test("auto_crafter_crafts_nine_nuggets_into_an_ingot_below", 120, AutoCrafterTests::nuggets);
        test("the_auto_crafter_hands_a_cakes_buckets_down_with_it", 80, AutoCrafterTests::cake);
        test("the_auto_crafter_crafts_a_shapeless_recipe_into_many", 80, AutoCrafterTests::shapeless);
        test("the_auto_crafter_says_what_it_waits_for", 40, AutoCrafterTests::statuses);
        test("the_auto_crafter_waits_for_room_for_what_it_makes", 80, AutoCrafterTests::waits);
        test("the_auto_crafter_keeps_what_a_recipe_leaves_in_sight", 120, AutoCrafterTests::leftovers);
        test("the_auto_crafters_stock_takes_only_the_pattern_spread_evenly", AutoCrafterTests::stock);
        test("a_hopper_fills_the_auto_crafters_cells_evenly", 120, AutoCrafterTests::hopper);
        test("a_vanilla_crafters_batch_is_spread_over_the_auto_crafters_cells", 60, AutoCrafterTests::vanillaCrafter);
        test("a_cell_emptied_by_hand_is_not_filled_from_the_others", 20, AutoCrafterTests::emptiedByHand);
        test("a_changed_pattern_hands_its_old_stock_below", 40, AutoCrafterTests::strays);
        test("a_stopped_crafter_keeps_the_stock_its_pattern_no_longer_takes", 80, AutoCrafterTests::straysHeld);
        test("a_gear_has_the_auto_crafter_craft_faster", AutoCrafterTests::faster);
        test("a_velarium_gear_crafts_four_in_five_ticks", 40, AutoCrafterTests::velarium);
        test("the_auto_crafter_screen_sets_its_pattern_by_ghost_clicks", AutoCrafterTests::ghosts);
        test("the_auto_crafter_screen_spreads_a_shift_click_as_the_server_does", AutoCrafterTests::shiftClick);
        test("a_comparator_reads_the_auto_crafters_stock", AutoCrafterTests::comparator);
        test("the_auto_crafter_is_made_from_a_crafter_on_a_chassis", AutoCrafterTests::recipe);
        test("the_auto_crafter_keeps_its_pattern_when_saved", 20, AutoCrafterTests::saved);
        test("a_pattern_sent_from_a_screen_is_read_as_a_save_would_hold_it", AutoCrafterTests::patternPacket);
        test("the_auto_crafters_clank_is_heard_as_its_ram_lands", AutoCrafterTests::clankHeard);
        test("no_block_or_block_entity_names_a_client_class", AutoCrafterTests::noClientClasses);
    }

    /**
     * On a client, a stroke's clank is heard once, as its ram lands on the plate two ticks after the stroke began, as its
     * renderer draws it - late by a tick if the client's clock skipped one, never twice, and not at all once the arm is
     * back up. Timed on the block entity, its sound played from its client ticker through the level, so the block entity
     * names no client class.
     */
    static void clankHeard(GameTestHelper helper) {
        AutoCrafterBlockEntity crafter = crafter(helper, new BlockPos(2, 2, 2), false, false);
        crafter.strokeBegun(500);
        check(helper, !crafter.clankHeard(500) && !crafter.clankHeard(501), "not heard while the ram goes down");
        check(helper, crafter.clankHeard(502), "heard as it lands, two ticks on");
        check(helper, !crafter.clankHeard(502) && !crafter.clankHeard(503), "and once only");
        crafter.strokeBegun(600);
        check(helper, crafter.clankHeard(603) && !crafter.clankHeard(604), "a skipped tick hears it a tick late, once");
        crafter.strokeBegun(700);
        check(helper, !crafter.clankHeard(700 + AutoCrafterBlockEntity.STROKE_TICKS), "none once the arm is back up");
        check(helper, crafter.strokeAt() == 700, "its renderer draws from the same stroke");
        helper.succeed();
    }

    /**
     * A dedicated server has no client classes: none of the add-on's blocks or block entities, nor the classes of ours they
     * build on, names one (net.minecraft.client or our client package) - a machine's client-side sound timed through a
     * client class from its block entity ran there only because the JVM links a call lazily, and was a trap for the next
     * edit. GameTests run with the client classes on hand, so a server run alone would not catch it: their bytecode is read.
     */
    static void noClientClasses(GameTestHelper helper) {
        Set<Class<?>> classes = new LinkedHashSet<>();
        for (var holder : TecBlocks.BLOCKS.getEntries()) {
            Block block = holder.get();
            ours(classes, block.getClass());
            if (block instanceof EntityBlock entity) {
                BlockEntity made = entity.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
                if (made != null) {
                    ours(classes, made.getClass());
                }
            }
        }
        List<String> naming = new ArrayList<>();
        for (Class<?> type : classes) {
            String path = "/" + type.getName().replace('.', '/') + ".class";
            try (InputStream in = type.getResourceAsStream(path)) {
                check(helper, in != null, "the class file of " + type.getName() + " is there to read");
                String code = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                if (code.contains("net/minecraft/client/") || code.contains("dev/nooktech/client/")) {
                    naming.add(type.getSimpleName());
                }
            } catch (IOException e) {
                check(helper, false, "the class file of " + type.getName() + " could not be read: " + e);
            }
        }
        check(helper, classes.size() > 40, "every block and block entity read: " + classes.size());
        check(helper, naming.isEmpty(), "common classes that name a client class: " + naming);
        helper.succeed();
    }

    /** {@code type} and the classes of ours it builds on (Nookworks' and vanilla's are theirs to keep). */
    private static void ours(Set<Class<?>> classes, Class<?> type) {
        for (Class<?> c = type; c != null && c.getName().startsWith("dev.nooktech."); c = c.getSuperclass()) {
            classes.add(c);
        }
    }

    private static AutoCrafterBlockEntity crafter(GameTestHelper helper, BlockPos pos, boolean chest, boolean powered) {
        if (chest) {
            helper.setBlock(pos.below(), Blocks.CHEST);
        }
        helper.setBlock(pos, TecBlocks.AUTO_CRAFTER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        AutoCrafterBlockEntity crafter = helper.getBlockEntity(pos, AutoCrafterBlockEntity.class);
        if (powered) {
            crafter.energy().set((int) crafter.energy().getCapacityAsLong());
        }
        return crafter;
    }

    /** Nine cells of one item. */
    private static List<ItemStack> all(ItemStack stack) {
        return new ArrayList<>(Collections.nCopies(AutoCrafterBlockEntity.STOCK, stack));
    }

    /**
     * The cake's pattern: milk across the top, sugar, an egg and sugar, and across the bottom wheat - or flour, where
     * Nookworks' flour bakery has the cake made of it (its recipe stands in for vanilla's).
     */
    private static List<ItemStack> cakePattern(GameTestHelper helper) {
        ItemStack milk = new ItemStack(Items.MILK_BUCKET);
        ItemStack sugar = new ItemStack(Items.SUGAR);
        ItemStack egg = new ItemStack(Items.EGG);
        List<ItemStack> bottoms = new ArrayList<>(List.of(new ItemStack(Items.WHEAT)));
        BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.create(Identifier.parse("c:flours/wheat"))).forEach(flour -> bottoms.add(new ItemStack(flour)));
        for (ItemStack bottom : bottoms) {
            List<ItemStack> pattern = List.of(milk, milk, milk, sugar, egg, sugar, bottom, bottom, bottom);
            if (helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, pattern), helper.getLevel()).isPresent()) {
                return pattern;
            }
        }
        throw helper.assertionException(Component.literal("no cake recipe takes wheat or flour"));
    }

    /** Eighteen iron nuggets, a pattern of nine: two ingots in the chest below, nothing left in the crafter. */
    static void nuggets(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, true, true);
        crafter.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        check(helper, crafter.result().is(Items.IRON_INGOT), "a pattern of nine nuggets makes an ingot: " + crafter.result());
        check(helper, crafter.stockUp(new ItemStack(Items.IRON_NUGGET, 18)) == 18, "eighteen nuggets go into its stock");
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.IRON_INGOT) == 2,
                    "two ingots should be in the chest below");
            for (int i = 0; i < AutoCrafterBlockEntity.SLOTS; i++) {
                check(helper, crafter.getItem(i).isEmpty(), "with nothing left in the crafter: slot " + i + " " + crafter.getItem(i));
            }
        });
    }

    /** A cake: its three buckets go below with it, and the milk, sugar, egg and wheat are used up. */
    static void cake(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, true, true);
        List<ItemStack> pattern = cakePattern(helper);
        crafter.setPattern(pattern);
        check(helper, crafter.result().is(Items.CAKE), "the pattern makes a cake: " + crafter.result());
        for (ItemStack ingredient : pattern) {
            crafter.stockUp(ingredient.copy());
        }
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.CAKE) == 1, "a cake in the chest below");
            check(helper, countIn(chest, Items.BUCKET) == 3, "and the three buckets the milk came in: " + countIn(chest, Items.BUCKET));
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                check(helper, crafter.getItem(i).isEmpty(), "its stock used up: cell " + i + " " + crafter.getItem(i));
            }
        });
    }

    /**
     * One iron ingot in one cell: nine nuggets (the game's shapeless recipe), and it says it makes nine. What it made
     * counts to its owner, nine a craft.
     */
    static void shapeless(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, true, true);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        crafter.setOwner(owner.getUUID());
        List<ItemStack> pattern = new ArrayList<>(Collections.nCopies(AutoCrafterBlockEntity.STOCK, ItemStack.EMPTY));
        pattern.set(8, new ItemStack(Items.IRON_INGOT));
        crafter.setPattern(pattern);
        check(helper, crafter.result().is(Items.IRON_NUGGET) && crafter.result().getCount() == 9, "an ingot in a corner makes nine nuggets");
        List<String> lines = keys(crafter);
        check(helper, lines.contains("gui.nooktech.auto_crafter.makes_many"), "Jade says it makes nine: " + lines);
        crafter.setItem(8, new ItemStack(Items.IRON_INGOT, 2));
        helper.succeedWhen(() -> {
            check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.IRON_NUGGET) == 18, "eighteen nuggets below");
            check(helper, TecStats.value(owner, TecStats.AUTO_CRAFTED) == 18, "eighteen counted: " + TecStats.value(owner, TecStats.AUTO_CRAFTED));
        });
    }

    /**
     * Stopped, it says why: no pattern; a pattern that makes nothing; part of a set (and what is missing, on its screen);
     * nothing to work on; no power; held by its redstone mode.
     */
    static void statuses(GameTestHelper helper) {
        AutoCrafterBlockEntity noPattern = crafter(helper, new BlockPos(0, 1, 0), false, true);
        AutoCrafterBlockEntity nonsense = crafter(helper, new BlockPos(2, 1, 0), false, true);
        nonsense.setPattern(List.of(new ItemStack(Items.DIRT), new ItemStack(Items.FEATHER)));
        AutoCrafterBlockEntity partial = crafter(helper, new BlockPos(4, 1, 0), false, true);
        partial.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        partial.stockUp(new ItemStack(Items.IRON_NUGGET, 5));
        AutoCrafterBlockEntity empty = crafter(helper, new BlockPos(6, 1, 0), false, true);
        empty.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        AutoCrafterBlockEntity unpowered = crafter(helper, new BlockPos(0, 1, 3), false, false);
        unpowered.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        unpowered.stockUp(new ItemStack(Items.IRON_NUGGET, 9));
        AutoCrafterBlockEntity held = crafter(helper, new BlockPos(3, 1, 3), false, true);
        held.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        held.stockUp(new ItemStack(Items.IRON_NUGGET, 9));
        held.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        check(helper, nonsense.result().isEmpty(), "dirt and a feather make nothing");
        helper.runAfterDelay(5, () -> {
            expect(helper, noPattern, TecStatus.NO_PATTERN, "with no pattern");
            expect(helper, nonsense, TecStatus.NO_RECIPE, "with a pattern no recipe takes");
            expect(helper, partial, TecStatus.MISSING_INGREDIENTS, "with five of nine nuggets");
            // said in Nookworks' words and amber, as its Retort short of a reagent, but told as idle: no stop heard, no bell
            check(helper, TecStatus.MISSING_INGREDIENTS.translationKey().equals(dev.nookworks.machine.MachineStatus.NO_REAGENT.translationKey())
                    && TecStatus.MISSING_INGREDIENTS.tone == dev.nookworks.machine.MachineStatus.Tone.WARN,
                    "short of a set it says Nookworks' no_reagent, in amber");
            check(helper, partial.guiStatus() == dev.nookworks.machine.MachineStatus.IDLE && !partial.guiStatus().alerts(),
                    "short of a set it is told as idle: " + partial.guiStatus());
            check(helper, net.minecraft.locale.Language.getInstance().has("gui.nookworks.machine.status.no_reagent.detail"),
                    "the line naming what is missing is Nookworks'");
            expect(helper, empty, TecStatus.IDLE, "with a pattern and nothing in stock");
            expect(helper, unpowered, TecStatus.NO_POWER, "with a full set and no power");
            check(helper, unpowered.getItem(0).getCount() == 1, "crafting nothing without power");
            expect(helper, held, TecStatus.REDSTONE, "set to work only with a signal, and none");
            check(helper, held.getItem(0).getCount() == 1, "crafting nothing while redstone holds it");
            helper.succeed();
        });
    }

    private static void expect(GameTestHelper helper, AutoCrafterBlockEntity crafter, TecStatus status, String what) {
        check(helper, crafter.machineStatus() == status, what + " it should say " + status + ", not " + crafter.machineStatus());
    }

    /**
     * With no container under it, what it makes is dropped out as Nookworks' machines drop theirs (on top, stone under it)
     * and it crafts on; over a full chest it waits, its stock kept, nothing made out of sight; with room there, it crafts
     * again.
     */
    static void waits(GameTestHelper helper) {
        AutoCrafterBlockEntity alone = crafter(helper, new BlockPos(1, 1, 1), false, true);
        alone.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        fillResults(alone, new ItemStack(Items.IRON_INGOT, 64));
        alone.stockUp(new ItemStack(Items.IRON_NUGGET, 9));
        BlockPos over = new BlockPos(4, 2, 4);
        AutoCrafterBlockEntity overFull = crafter(helper, over, true, true);
        ChestBlockEntity chest = helper.getBlockEntity(over.below(), ChestBlockEntity.class);
        for (int s = 0; s < chest.getContainerSize(); s++) {
            chest.setItem(s, new ItemStack(Items.DIRT, 64));
        }
        overFull.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        fillResults(overFull, new ItemStack(Items.IRON_INGOT, 64));
        overFull.stockUp(new ItemStack(Items.IRON_NUGGET, 9));
        helper.runAfterDelay(30, () -> {
            check(helper, alone.getItem(0).isEmpty() && TecGameTests.lying(helper, new BlockPos(1, 1, 1), Items.IRON_INGOT, true)
                    == 64 * AutoCrafterBlockEntity.RESULTS.size() + 1, "with nothing below its results drop out on top and it crafts on");
            expect(helper, overFull, TecStatus.OUTPUT_BLOCKED, "over a full chest");
            check(helper, overFull.getItem(0).getCount() == 1, "over a full chest it takes nothing from its stock");
            chest.clearContent();
        });
        helper.runAfterDelay(60, () -> {
            check(helper, overFull.getItem(0).isEmpty() && countIn(chest, Items.IRON_INGOT) > 0,
                    "with room below, it crafts: " + countIn(chest, Items.IRON_INGOT));
            helper.succeed();
        });
    }

    /** Puts a copy of {@code stack} in each of its result slots. */
    private static void fillResults(AutoCrafterBlockEntity crafter, ItemStack stack) {
        for (int slot : AutoCrafterBlockEntity.RESULTS) {
            crafter.setItem(slot, stack.copy());
        }
    }

    private static int inResults(AutoCrafterBlockEntity crafter, Item item) {
        int count = 0;
        for (int slot : AutoCrafterBlockEntity.RESULTS) {
            ItemStack held = crafter.getItem(slot);
            count += held.is(item) ? held.getCount() : 0;
        }
        return count;
    }

    /** Whether it keeps anything back out of sight, as its save says (what its result slots had no room for). */
    private static boolean keepsBack(GameTestHelper helper, AutoCrafterBlockEntity crafter) {
        return crafter.saveWithoutMetadata(helper.getLevel().registryAccess()).contains("pending");
    }

    /**
     * Over a full chest, what a recipe leaves waits beside what it makes, in sight and in a hopper's reach (it was kept
     * out of sight, where no hopper or screen reached it, until what was made had been taken): a cake and its three
     * buckets; three honey blocks and their twelve bottles, each kind stacked in a slot of its own, so one hand takes all
     * three crafts' worth. With room for a cake but none for its buckets it crafts nothing, its stock kept.
     */
    static void leftovers(GameTestHelper helper) {
        List<ItemStack> cake = cakePattern(helper);
        AutoCrafterBlockEntity cakes = crafter(helper, new BlockPos(1, 2, 1), false, true);
        TecGameTests.fullChest(helper, new BlockPos(1, 1, 1));
        cakes.setPattern(cake);
        for (ItemStack ingredient : cake) {
            cakes.stockUp(ingredient.copy());
        }
        AutoCrafterBlockEntity honey = crafter(helper, new BlockPos(5, 2, 1), false, true);
        TecGameTests.fullChest(helper, new BlockPos(5, 1, 1));
        List<ItemStack> bottles = new ArrayList<>(Collections.nCopies(AutoCrafterBlockEntity.STOCK, ItemStack.EMPTY));
        for (int cell : new int[] {0, 1, 3, 4}) {
            bottles.set(cell, new ItemStack(Items.HONEY_BOTTLE));
        }
        honey.setPattern(bottles);
        check(helper, honey.result().is(Items.HONEY_BLOCK), "four honey bottles make a honey block: " + honey.result());
        honey.stockUp(new ItemStack(Items.HONEY_BOTTLE, 12));
        AutoCrafterBlockEntity noRoom = crafter(helper, new BlockPos(3, 2, 5), false, true);
        TecGameTests.fullChest(helper, new BlockPos(3, 1, 5));
        noRoom.setPattern(cake);
        for (ItemStack ingredient : cake) {
            noRoom.stockUp(ingredient.copy());
        }
        for (int slot : AutoCrafterBlockEntity.RESULTS) {
            if (slot != AutoCrafterBlockEntity.OUTPUT) {
                noRoom.setItem(slot, new ItemStack(Items.DIRT, 64));
            }
        }
        helper.succeedWhen(() -> {
            check(helper, inResults(cakes, Items.CAKE) == 1 && inResults(cakes, Items.BUCKET) == 3,
                    "a cake and its three buckets in its result slots: " + inResults(cakes, Items.CAKE) + " cakes, "
                            + inResults(cakes, Items.BUCKET) + " buckets");
            check(helper, !keepsBack(helper, cakes), "nothing it made kept out of sight");
            check(helper, inResults(honey, Items.HONEY_BLOCK) == 3 && inResults(honey, Items.GLASS_BOTTLE) == 12,
                    "three honey blocks and their twelve bottles: " + inResults(honey, Items.HONEY_BLOCK) + " blocks, "
                            + inResults(honey, Items.GLASS_BOTTLE) + " bottles");
            check(helper, honey.getItem(AutoCrafterBlockEntity.OUTPUT).getCount() == 3, "the blocks stacked in one slot: "
                    + honey.getItem(AutoCrafterBlockEntity.OUTPUT));
            check(helper, !keepsBack(helper, honey), "nor of the honey");
            expect(helper, noRoom, TecStatus.OUTPUT_BLOCKED, "with room for a cake and none for its buckets");
            check(helper, noRoom.getItem(AutoCrafterBlockEntity.OUTPUT).isEmpty() && noRoom.getItem(0).is(Items.MILK_BUCKET),
                    "it crafts nothing: " + noRoom.getItem(AutoCrafterBlockEntity.OUTPUT) + ", " + noRoom.getItem(0));
            check(helper, !keepsBack(helper, noRoom), "and keeps nothing out of sight");
        });
    }

    /**
     * Its stock takes only the pattern's items, each cell its own, its fitting a gear, its output nothing; a pipe from
     * above pours a stack in spread over the cells that take it (none of them more than one ahead), and puts in no gear;
     * a pipe from below puts in the same as from above - a machine is one to other mods' pipes from any face, as
     * Nookworks' are (the user, 2026-11-12: 「テックの面もNWにそろえていいです」; before, nothing went in from below); only
     * what it makes comes out, from no side as from any.
     */
    static void stock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, false, false);
        List<ItemStack> pattern = all(new ItemStack(Items.IRON_NUGGET));
        pattern.set(4, new ItemStack(Items.STICK));
        crafter.setPattern(pattern);
        check(helper, crafter.canPlaceItem(0, new ItemStack(Items.IRON_NUGGET)) && !crafter.canPlaceItem(0, new ItemStack(Items.STICK)),
                "a nugget's cell takes nuggets, not a stick");
        check(helper, crafter.canPlaceItem(4, new ItemStack(Items.STICK)) && !crafter.canPlaceItem(4, new ItemStack(Items.IRON_NUGGET)),
                "the stick's cell takes a stick");
        check(helper, !crafter.canPlaceItem(0, new ItemStack(Items.GOLD_NUGGET)) && !crafter.canPlaceItem(AutoCrafterBlockEntity.OUTPUT,
                new ItemStack(Items.IRON_INGOT)), "nothing else, and nothing into its output");
        check(helper, crafter.canPlaceItem(AutoCrafterBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get())),
                "its fitting takes a speed gear");
        BlockPos at = helper.absolutePos(pos);
        ResourceHandler<ItemResource> above = helper.getLevel().getCapability(Capabilities.Item.BLOCK, at, Direction.UP);
        ResourceHandler<ItemResource> below = helper.getLevel().getCapability(Capabilities.Item.BLOCK, at, Direction.DOWN);
        ResourceHandler<ItemResource> sideless = helper.getLevel().getCapability(Capabilities.Item.BLOCK, at, null);
        check(helper, above != null && below != null && sideless != null, "it offers its slots to pipes");
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, insert(above, new ItemStack(Items.IRON_NUGGET, 64), transaction) == 64, "a pipe above pours in a stack of nuggets");
            check(helper, insert(above, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()), transaction) == 0, "and no gear");
            check(helper, insert(below, new ItemStack(Items.STICK), transaction) == 1, "a pipe below puts the stick into its cell");
            check(helper, insert(below, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()), transaction) == 0, "and no gear from below either");
            transaction.commit();
        }
        int least = Integer.MAX_VALUE;
        int most = 0;
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            if (i != 4) {
                least = Math.min(least, crafter.getItem(i).getCount());
                most = Math.max(most, crafter.getItem(i).getCount());
            }
        }
        check(helper, least >= 7 && most - least <= 1 && crafter.getItem(4).is(Items.STICK) && crafter.getItem(4).getCount() == 1,
                "the stack spread over the eight nugget cells, none more than one ahead: " + least + " to " + most);
        crafter.setItem(AutoCrafterBlockEntity.OUTPUT, new ItemStack(Items.IRON_INGOT, 3));
        crafter.setItem(AutoCrafterBlockEntity.RESULTS.getLast(), new ItemStack(Items.IRON_INGOT, 2));
        try (Transaction transaction = Transaction.openRoot()) {
            int nuggets = 0;
            int ingots = 0;
            for (int i = 0; i < sideless.size(); i++) {
                nuggets += sideless.extract(i, ItemResource.of(Items.IRON_NUGGET), 64, transaction);
                ingots += sideless.extract(i, ItemResource.of(Items.IRON_INGOT), 64, transaction);
            }
            check(helper, nuggets == 0 && ingots == 5, "from no side only what it made comes out, from every result slot: " + nuggets
                    + " nuggets, " + ingots + " ingots");
        }
        helper.succeed();
    }

    private static int insert(ResourceHandler<ItemResource> handler, ItemStack stack, Transaction transaction) {
        int moved = 0;
        for (int i = 0; i < handler.size() && moved < stack.getCount(); i++) {
            moved += handler.insert(i, ItemResource.of(stack), stack.getCount() - moved, transaction);
        }
        return moved;
    }

    /** A vanilla hopper over it drips nine nuggets in one at a time: one into each cell, as into vanilla's Crafter. */
    static void hopper(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, false, false);
        crafter.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        helper.setBlock(pos.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        helper.getBlockEntity(pos.above(), HopperBlockEntity.class).setItem(0, new ItemStack(Items.IRON_NUGGET, 9));
        helper.succeedWhen(() -> {
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                check(helper, crafter.getItem(i).getCount() == 1, "each cell one nugget: cell " + i + " has " + crafter.getItem(i).getCount());
            }
        });
    }

    /**
     * Vanilla's Crafter over it, crafting an iron ingot into nine nuggets, hands in its whole batch through the
     * container's own way (as another mod's may): the nine are spread one to a cell, and its next batch two to a cell -
     * not nine piled into the first cell and the next nine on them, a set waiting for eighty-one.
     */
    static void vanillaCrafter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, false, false);
        crafter.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        BlockPos above = pos.above();
        helper.setBlock(above, Blocks.CRAFTER.defaultBlockState().setValue(BlockStateProperties.ORIENTATION, FrontAndTop.DOWN_NORTH));
        helper.getBlockEntity(above, CrafterBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        BlockPos power = above.east();
        helper.pulseRedstone(power, 2);
        helper.runAfterDelay(15, () -> {
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                check(helper, crafter.getItem(i).getCount() == 1, "one nugget a cell after a batch: cell " + i + " has "
                        + crafter.getItem(i).getCount());
            }
            helper.pulseRedstone(power, 2);
        });
        helper.runAfterDelay(30, () -> {
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                check(helper, crafter.getItem(i).getCount() == 2, "two a cell after the next: cell " + i + " has " + crafter.getItem(i).getCount());
            }
            helper.succeed();
        });
    }

    /**
     * What comes in is spread, what a hand takes out is not made up from the other cells: a cell emptied in its screen
     * stays empty (a stock is taken out cell by cell), and the next nugget fed in evens the set out again.
     */
    static void emptiedByHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, false, false);
        crafter.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        crafter.stockUp(new ItemStack(Items.IRON_NUGGET, 27));
        helper.runAfterDelay(2, () -> crafter.removeItem(0, 3));
        helper.runAfterDelay(5, () -> {
            check(helper, crafter.getItem(0).isEmpty() && crafter.getItem(1).getCount() == 3, "the emptied cell stays empty: " + crafter.getItem(0));
            HopperBlockEntity.addItem(null, crafter, new ItemStack(Items.IRON_NUGGET), Direction.UP);
        });
        helper.runAfterDelay(8, () -> {
            int least = Integer.MAX_VALUE;
            int most = 0;
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                least = Math.min(least, crafter.getItem(i).getCount());
                most = Math.max(most, crafter.getItem(i).getCount());
            }
            check(helper, least == 2 && most == 3, "a nugget fed in evens the set out again: " + least + " to " + most);
            helper.succeed();
        });
    }

    /**
     * Its pattern changed under a full stock, what it no longer takes goes into the container below; with none, it is
     * dropped out as its results are (on top, stone under it); over a full chest it stays and it says so.
     */
    static void strays(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        AutoCrafterBlockEntity handed = crafter(helper, pos, true, false);
        handed.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        handed.stockUp(new ItemStack(Items.IRON_NUGGET, 18));
        handed.setPattern(all(new ItemStack(Items.GOLD_NUGGET)));
        AutoCrafterBlockEntity dropped = crafter(helper, new BlockPos(3, 1, 5), false, false);
        dropped.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        dropped.stockUp(new ItemStack(Items.IRON_NUGGET, 9));
        dropped.setPattern(all(new ItemStack(Items.GOLD_NUGGET)));
        AutoCrafterBlockEntity kept = crafter(helper, new BlockPos(5, 2, 5), false, false);
        TecGameTests.fullChest(helper, new BlockPos(5, 1, 5));
        kept.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        kept.stockUp(new ItemStack(Items.IRON_NUGGET, 9));
        kept.setPattern(all(new ItemStack(Items.GOLD_NUGGET)));
        helper.runAfterDelay(5, () -> {
            check(helper, countIn(helper.getBlockEntity(pos.below(), ChestBlockEntity.class), Items.IRON_NUGGET) == 18,
                    "the iron nuggets the gold pattern does not take go into the chest below");
            for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
                check(helper, handed.getItem(i).isEmpty(), "leaving its stock empty: cell " + i);
            }
            check(helper, dropped.getItem(0).isEmpty() && TecGameTests.lying(helper, new BlockPos(3, 1, 5), Items.IRON_NUGGET, true) == 9,
                    "with nothing below, they drop out on top");
            check(helper, kept.getItem(0).is(Items.IRON_NUGGET), "over a full chest, they stay");
            expect(helper, kept, TecStatus.WRONG_STOCK, "holding what its pattern does not take");
            helper.succeed();
        });
    }

    /**
     * Stopped by redstone, a crafter whose pattern was changed under its stock keeps that stock, as it keeps what it made
     * (the 2026-11-26 review: it still went into the chest below); running again, it goes down.
     */
    static void straysHeld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, true, false);
        helper.setBlock(pos.west(), Blocks.REDSTONE_BLOCK);
        crafter.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        crafter.stockUp(new ItemStack(Items.IRON_NUGGET, 9));
        crafter.setPattern(all(new ItemStack(Items.GOLD_NUGGET)));
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
        helper.runAfterDelay(20, () -> {
            check(helper, chest.isEmpty() && crafter.getItem(0).is(Items.IRON_NUGGET), "stopped, the iron nuggets stay in it");
            helper.setBlock(pos.west(), Blocks.AIR);
            helper.succeedWhen(() -> check(helper, countIn(chest, Items.IRON_NUGGET) == 9,
                    "running again, they go down: " + countIn(chest, Items.IRON_NUGGET)));
        });
    }

    /** A diamond gear: four times as fast at 5.6 times the power; Jade says what it makes and what it is fitted with. */
    static void faster(GameTestHelper helper) {
        AutoCrafterBlockEntity crafter = crafter(helper, new BlockPos(3, 2, 3), true, true);
        crafter.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        double plain = crafter.craftsPerTick();
        check(helper, Math.abs(plain - 1.0 / AutoCrafterBlockEntity.job()) < 1e-9 && crafter.guiEnergyRate() == 10,
                "a craft in twenty ticks at 10 FE/t: " + plain + ", " + crafter.guiEnergyRate());
        crafter.setItem(AutoCrafterBlockEntity.GEAR, new ItemStack(ModItems.DIAMOND_SORTER_GEAR.get()));
        check(helper, Math.abs(crafter.craftsPerTick() - plain * 4) < 1e-9, "a diamond gear crafts four times as fast: " + crafter.craftsPerTick());
        check(helper, Math.abs(crafter.energyPerTick() - 10 * 5.6) < 0.01, "at 5.6 times the power: " + crafter.energyPerTick());
        List<String> lines = keys(crafter);
        check(helper, lines.contains("gui.nooktech.jade.fitted") && lines.contains("gui.nooktech.auto_crafter.makes"),
                "Jade says what it makes and what gear it is fitted with: " + lines);
        helper.succeed();
    }

    /** A velarium gear (x16) crafts four in five ticks: what a tick's work leaves over of a craft is kept. */
    static void velarium(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, true, true);
        crafter.setItem(AutoCrafterBlockEntity.GEAR, new ItemStack(ModItems.VELARIUM_SORTER_GEAR.get()));
        List<ItemStack> pattern = new ArrayList<>(Collections.nCopies(AutoCrafterBlockEntity.STOCK, ItemStack.EMPTY));
        pattern.set(0, new ItemStack(Items.IRON_INGOT));
        crafter.setPattern(pattern);
        crafter.setItem(0, new ItemStack(Items.IRON_INGOT, 64));
        helper.runAfterDelay(10, () -> {
            int crafted = 64 - crafter.getItem(0).getCount();
            check(helper, crafted >= 6 && crafted <= 10, "in ten ticks it should craft about eight: " + crafted);
            helper.succeed();
        });
    }

    private static List<String> keys(AutoCrafterBlockEntity crafter) {
        List<String> lines = new ArrayList<>();
        crafter.jade(line -> lines.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : line.getString()));
        return lines;
    }

    /**
     * Its screen's pattern cells, as Nookworks' Sorter's filter: an item clicked onto one sets a copy (the item stays in
     * hand), an empty hand clears it, a shift-click on it does nothing; what the pattern makes is sent to the screen; the
     * cells sit in the bay clear of the machine's slots, its arrow and its power gauge. A pattern set whole (JEI's +) is the
     * machine's.
     */
    static void ghosts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, false, false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        AutoCrafterMenu menu = new AutoCrafterMenu(0, player.getInventory(), crafter, crafter.pattern(), crafter.made(), TecMachineMenu.data(crafter),
                crafter, crafter.getBlockPos());
        menu.setCarried(new ItemStack(Items.IRON_NUGGET, 5));
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            menu.clicked(AutoCrafterMenu.PATTERN_SLOT + i, 0, ContainerInput.PICKUP, player);
        }
        check(helper, menu.getCarried().getCount() == 5, "the nuggets stay in hand: " + menu.getCarried());
        check(helper, crafter.pattern().getItem(4).is(Items.IRON_NUGGET) && crafter.pattern().getItem(4).getCount() == 1,
                "each cell holds one, a copy: " + crafter.pattern().getItem(4));
        check(helper, menu.made().is(Items.IRON_INGOT), "the screen is sent what the pattern makes: " + menu.made());
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(AutoCrafterMenu.PATTERN_SLOT + 4, 0, ContainerInput.PICKUP, player);
        check(helper, crafter.pattern().getItem(4).isEmpty() && crafter.result().isEmpty(), "an empty hand clears a cell, and eight nuggets make nothing");
        menu.setCarried(new ItemStack(Items.GOLD_NUGGET));
        menu.clicked(AutoCrafterMenu.PATTERN_SLOT + 4, 0, ContainerInput.QUICK_MOVE, player);
        check(helper, crafter.pattern().getItem(4).isEmpty(), "a shift-click on a cell does nothing");
        menu.setCarried(ItemStack.EMPTY);
        check(helper, !menu.slots.get(AutoCrafterMenu.PATTERN_SLOT).mayPickup(player) && !menu.slots.get(AutoCrafterMenu.MADE_SLOT).isActive(),
                "nothing is taken out of a cell, and what it makes is only shown");
        menu.setPattern(all(new ItemStack(Items.GOLD_NUGGET)));
        check(helper, crafter.result().is(Items.GOLD_INGOT), "a pattern set whole is the machine's: " + crafter.result());
        // the cells' place on the screen: inside the bay, clear of every machine slot, the arrow and the power gauge
        TecLayout layout = TecLayout.AUTO_CRAFTER;
        List<int[]> taken = new ArrayList<>();
        for (TecLayout.Spot spot : layout.spots()) {
            taken.add(new int[] {spot.x() - 1, spot.y() - 1, spot.x() + 17, spot.y() + 17});
        }
        taken.add(new int[] {layout.gaugeX(), layout.gaugeY(), layout.gaugeX() + 24, layout.gaugeY() + 16}); // Nookworks' arrow
        taken.add(new int[] {6, TecLayout.BAY_TOP + 3, 20, TecLayout.BAY_BOTTOM - 3});
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            Slot cell = menu.slots.get(AutoCrafterMenu.PATTERN_SLOT + i);
            int[] box = {cell.x - 1, cell.y - 1, cell.x + 17, cell.y + 17};
            check(helper, box[1] >= TecLayout.BAY_TOP + 1 && box[3] <= TecLayout.BAY_BOTTOM - 1, "cell " + i + " in the bay's upper part");
            for (int[] other : taken) {
                check(helper, !(box[0] < other[2] && other[0] < box[2] && box[1] < other[3] && other[1] < box[3]), "cell " + i + " clear of the rest");
            }
        }
        check(helper, menu.slots.size() - menu.slots.indexOf(menu.slots.stream().filter(s -> s.container == player.getInventory()).findFirst()
                .orElseThrow()) == 36, "the player's inventory is the last 36 slots");
        helper.succeed();
    }

    /**
     * A shift-clicked stack spreads over the cells that take it, one at a time into the least stocked, on the server and
     * on the screen's stand-in alike (the stand-in knows the pattern, as the screen is sent it); a gear goes into its
     * fitting while the Add-on tab is open, never while it is shut. A click with a stack on the block spreads it too.
     */
    static void shiftClick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, false, false);
        crafter.setPattern(all(new ItemStack(Items.IRON_NUGGET)));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        String server = shift(player, crafter, crafter, crafter.pattern(), new ItemStack(Items.IRON_NUGGET, 20));
        SimpleContainer pattern = new SimpleContainer(AutoCrafterBlockEntity.STOCK);
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            pattern.setItem(i, crafter.pattern().getItem(i).copy());
        }
        Container standIn = new SimpleContainer(TecLayout.AUTO_CRAFTER.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return AutoCrafterBlockEntity.takes(slot, stack, pattern);
            }
        };
        String screen = shift(player, crafter, standIn, pattern, new ItemStack(Items.IRON_NUGGET, 20));
        check(helper, server.equals("0=3 1=3 2=2 3=2 4=2 5=2 6=2 7=2 8=2"), "twenty nuggets spread over nine cells: " + server);
        check(helper, server.equals(screen), "the screen shows the server's spread: " + screen + " vs " + server);
        String shut = shift(player, crafter, crafter, crafter.pattern(), new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 2));
        check(helper, shut.equals("10=1"), "with the Add-on tab shut the click opens it and one gear goes into its fitting: " + shut);
        String gear = shift(player, crafter, crafter, crafter.pattern(), new ItemStack(ModItems.GOLD_SORTER_GEAR.get(), 2), true);
        check(helper, gear.equals("10=1"), "with it open a gear goes into its fitting, one: " + gear);
        // a click with a stack on the block: its screen, nothing put in (the click rules, 2026-11-05)
        ItemStack held = new ItemStack(Items.IRON_NUGGET, 18);
        BlockPos at = helper.absolutePos(pos);
        InteractionResult clicked = helper.getBlockState(pos).useItemOn(held, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        check(helper, clicked == InteractionResult.TRY_WITH_EMPTY_HAND && held.getCount() == 18 && crafter.getItem(0).isEmpty(),
                "a click with a stack opens its screen, putting nothing in: " + clicked);
        helper.succeed();
    }

    /** Shift-clicks {@code stack} from the player's inventory into a crafter's menu over {@code slots}; what each slot then holds. */
    private static String shift(Player player, AutoCrafterBlockEntity crafter, Container slots, Container pattern, ItemStack stack) {
        return shift(player, crafter, slots, pattern, stack, false);
    }

    /** As above, the screen's Add-on tab (its gear's fitting) open or shut. */
    private static String shift(Player player, AutoCrafterBlockEntity crafter, Container slots, Container pattern, ItemStack stack, boolean addonOpen) {
        for (int s = 0; s < slots.getContainerSize(); s++) {
            slots.setItem(s, ItemStack.EMPTY);
        }
        player.getInventory().setItem(9, stack.copy());
        AutoCrafterMenu menu = new AutoCrafterMenu(0, player.getInventory(), slots, pattern, new SimpleContainer(1), TecMachineMenu.data(crafter),
                null, crafter.getBlockPos());
        menu.tabs().setOpen(addonOpen ? dev.nookworks.menu.tab.MachineTab.ADDON : null);
        int first = menu.slots.size() - 36; // the player's inventory, its first row first (the screen has no Liquid tab)
        menu.quickMoveStack(player, first);
        StringBuilder held = new StringBuilder();
        for (int s = 0; s < slots.getContainerSize(); s++) {
            ItemStack in = slots.getItem(s);
            if (!in.isEmpty()) {
                held.append(s).append('=').append(in.getCount()).append(' ');
            }
            slots.setItem(s, ItemStack.EMPTY);
        }
        player.getInventory().setItem(9, ItemStack.EMPTY);
        return held.toString().trim();
    }

    /** A comparator reads how full its stock is: nothing empty, the full fifteen with a stack in every cell its pattern uses. */
    static void comparator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        AutoCrafterBlockEntity crafter = crafter(helper, pos, false, false);
        List<ItemStack> pattern = new ArrayList<>(Collections.nCopies(AutoCrafterBlockEntity.STOCK, ItemStack.EMPTY));
        pattern.set(0, new ItemStack(Items.COAL));
        pattern.set(3, new ItemStack(Items.STICK));
        crafter.setPattern(pattern);
        BlockPos at = helper.absolutePos(pos);
        check(helper, signal(helper, pos, at) == 0, "an empty stock reads nothing");
        crafter.setItem(0, new ItemStack(Items.COAL, 16));
        int some = signal(helper, pos, at);
        check(helper, some > 0 && some < 15, "a little in it reads a little: " + some);
        crafter.setItem(0, new ItemStack(Items.COAL, 64));
        crafter.setItem(3, new ItemStack(Items.STICK, 64));
        crafter.setItem(AutoCrafterBlockEntity.OUTPUT, ItemStack.EMPTY);
        check(helper, signal(helper, pos, at) == 15, "a stack in each cell it uses reads full: " + signal(helper, pos, at));
        crafter.setItem(AutoCrafterBlockEntity.GEAR, new ItemStack(ModItems.GOLD_SORTER_GEAR.get()));
        check(helper, signal(helper, pos, at) == 15, "its gear counts for nothing");
        helper.succeed();
    }

    private static int signal(GameTestHelper helper, BlockPos pos, BlockPos at) {
        return helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), at, Direction.NORTH);
    }

    /** Saved and loaded, its pattern stays (as "pattern", snake_case) and what it makes is looked up again from it. */
    static void saved(GameTestHelper helper) {
        AutoCrafterBlockEntity crafter = crafter(helper, new BlockPos(3, 1, 3), false, false);
        crafter.setPattern(all(new ItemStack(Items.GOLD_NUGGET)));
        crafter.stockUp(new ItemStack(Items.GOLD_NUGGET, 4));
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = crafter.saveWithoutMetadata(registries);
        check(helper, tag.contains("pattern"), "its pattern is saved: " + tag.keySet());
        crafter.setPattern(List.of());
        check(helper, crafter.result().isEmpty(), "cleared, it makes nothing");
        crafter.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        check(helper, crafter.pattern().getItem(8).is(Items.GOLD_NUGGET) && crafter.getItem(0).is(Items.GOLD_NUGGET),
                "loaded, its pattern and stock are back");
        helper.runAfterDelay(2, () -> {
            check(helper, crafter.result().is(Items.GOLD_INGOT), "and it makes a gold ingot again: " + crafter.result());
            helper.succeed();
        });
    }

    /**
     * A pattern set from a screen (JEI's +) is read as vanilla reads a creative inventory's slot: a cell with data no save
     * takes (a negative damage, a stack size past 99) refuses the packet - it was kept as the pattern, shown to everyone
     * opening it and lost at the next save; a real recipe's cells, a cake's milk buckets among them, come through as sent.
     */
    static void patternPacket(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        List<ItemStack> cake = cakePattern(helper);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        TecNetwork.Pattern.STREAM_CODEC.encode(buf, new TecNetwork.Pattern(7, cake));
        TecNetwork.Pattern read = TecNetwork.Pattern.STREAM_CODEC.decode(buf);
        check(helper, read.containerId() == 7 && read.cells().size() == cake.size(), "a cake's pattern comes through: " + read);
        for (int i = 0; i < cake.size(); i++) {
            check(helper, ItemStack.isSameItemSameComponents(read.cells().get(i), cake.get(i)), "cell " + i + " as sent: " + read.cells().get(i));
        }
        ItemStack damaged = new ItemStack(Items.IRON_NUGGET);
        damaged.set(DataComponents.DAMAGE, -5);
        ItemStack tall = new ItemStack(Items.IRON_NUGGET);
        tall.set(DataComponents.MAX_STACK_SIZE, 100);
        for (ItemStack bad : List.of(damaged, tall)) {
            List<ItemStack> cells = all(new ItemStack(Items.IRON_NUGGET));
            cells.set(4, bad);
            RegistryFriendlyByteBuf forged = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
            TecNetwork.Pattern.STREAM_CODEC.encode(forged, new TecNetwork.Pattern(7, cells));
            boolean refused = false;
            try {
                TecNetwork.Pattern.STREAM_CODEC.decode(forged);
            } catch (RuntimeException e) {
                refused = true;
            }
            check(helper, refused, "a cell no save takes refuses the packet: " + bad.getComponentsPatch());
        }
        helper.succeed();
    }

    /**
     * Vanilla's Crafter on a Machine Chassis, in Nookworks' machines' grammar: the station on top, the chassis flanked by
     * iron, redstone below. No Motor: it works on power, not on a turning shaft.
     */
    static void recipe(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        CraftingInput input = CraftingInput.of(3, 3, List.of(iron, new ItemStack(Items.CRAFTER), iron,
                iron, new ItemStack(TecItems.REINFORCED_MACHINE_CHASSIS.get()), iron,
                iron, new ItemStack(Items.REDSTONE), iron));
        var made = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        check(helper, made.isPresent() && made.get().value().assemble(input).is(TecItems.AUTO_CRAFTER.get()), "a Crafter on a chassis");
        CraftingInput old = CraftingInput.of(1, 3, List.of(new ItemStack(Items.CRAFTER), new ItemStack(ModItems.MACHINE_CHASSIS.get()),
                new ItemStack(ModOil.MOTOR_ITEM.get())));
        check(helper, level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, old, level).isEmpty(), "and not over a Motor");
        Component name = TecItems.AUTO_CRAFTER.get().getName(new ItemStack(TecItems.AUTO_CRAFTER.get()));
        check(helper, name.getContents() instanceof TranslatableContents t && t.getKey().equals("block.nooktech.auto_crafter"), "named as a block");
        helper.succeed();
    }

    private AutoCrafterTests() {}
}
