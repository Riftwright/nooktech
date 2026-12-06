package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;

import io.netty.buffer.Unpooled;

import dev.nooktech.TecNetwork;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.loom.BannerDesign;
import dev.nooktech.loom.PoweredLoomBlockEntity;
import dev.nooktech.loom.PoweredLoomMenu;
import dev.nooktech.loom.SavedDesigns;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * The Powered Loom: a design and a banner read off each other, its layers laid, set, moved, hidden and taken off; a
 * banner woven of a plain banner and a dye a layer, a hidden layer's not; what each slot takes as the design stands; a
 * pattern that wants its item laid only with the item in its slot or learnt by a bank; what it says is missing; stock a
 * new design does not use handed down; its design sent to its screen whole and kept through a save; the design screen's
 * whole design sent and taken, and the player's saved designs.
 */
final class PoweredLoomTests {
    private static final Identifier STRIPE = Identifier.withDefaultNamespace("stripe_bottom");
    private static final Identifier BORDER = Identifier.withDefaultNamespace("border");
    private static final Identifier CREEPER = Identifier.withDefaultNamespace("creeper");

    static void register() {
        test("powered_loom_design_and_banner_are_read_off_each_other", PoweredLoomTests::design);
        test("powered_loom_weaves_its_banner_of_a_plain_one_and_a_dye_a_layer", 200, PoweredLoomTests::weaves);
        test("powered_loom_takes_what_its_design_uses", PoweredLoomTests::takes);
        test("powered_loom_lays_an_item_pattern_only_with_its_item_or_a_bank", 140, PoweredLoomTests::itemPattern);
        test("powered_loom_says_what_is_missing_and_hands_down_stray_stock", 60, PoweredLoomTests::missing);
        test("powered_loom_never_weaves_stock_of_the_design_before", 80, PoweredLoomTests::strayNotWoven);
        test("powered_loom_weaves_no_hidden_layer_and_keeps_its_dye", 200, PoweredLoomTests::hidden);
        test("powered_loom_design_crosses_to_its_screen_whole_and_is_kept", PoweredLoomTests::screen);
        test("powered_loom_design_screen_sends_its_design_whole", PoweredLoomTests::sentWhole);
        test("powered_loom_saved_designs_are_kept_newest_first", PoweredLoomTests::savedDesigns);
        test("powered_loom_design_screen_follows_the_loom_with_two_players_at_it", PoweredLoomTests::echo);
    }

    private static PoweredLoomBlockEntity loom(GameTestHelper helper, BlockPos pos, boolean chest, boolean powered) {
        if (chest) {
            helper.setBlock(pos.below(), Blocks.CHEST);
        }
        helper.setBlock(pos, TecBlocks.POWERED_LOOM.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH));
        PoweredLoomBlockEntity loom = helper.getBlockEntity(pos, PoweredLoomBlockEntity.class);
        if (powered) {
            loom.energy().set((int) loom.energy().getCapacityAsLong());
        }
        return loom;
    }

    private static BannerDesign two() {
        return BannerDesign.EMPTY.added(new BannerDesign.Layer(STRIPE, DyeColor.RED)).added(new BannerDesign.Layer(BORDER, DyeColor.BLUE));
    }

    private static ItemStack dye(DyeColor colour, int count) {
        return new ItemStack(Items.DYE.pick(colour), count);
    }

    /**
     * A design's banner carries its layers in order on its base's colour, and reads back the same; six layers at most; a
     * hidden layer is kept in the design, in its place, but not on the banner, and shown again is as it was.
     */
    static void design(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        BannerDesign design = two().withBase(DyeColor.YELLOW);
        ItemStack banner = design.banner(registries);
        List<BannerPatternLayers.Layer> layers = banner.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers();
        check(helper, banner.is(Items.BANNER.pick(DyeColor.YELLOW)) && layers.size() == 2 && layers.get(0).color() == DyeColor.RED
                && layers.get(1).color() == DyeColor.BLUE, "a yellow banner with its two layers in order: " + banner);
        check(helper, design.equals(BannerDesign.of(banner)), "read back the same: " + BannerDesign.of(banner));
        check(helper, BannerDesign.of(new ItemStack(Items.DIRT)) == null, "dirt is no banner");
        check(helper, design.movedTo(0, 1).layers().get(0).pattern().equals(BORDER) && design.movedTo(1, 2).equals(design), "a layer laid later, the last no later");
        check(helper, design.removed(0).layers().size() == 1 && design.set(1, new BannerDesign.Layer(CREEPER, DyeColor.BLACK)).layers().get(1).pattern().equals(CREEPER),
                "one taken off, one set anew");
        BannerDesign full = BannerDesign.EMPTY;
        for (int i = 0; i < 8; i++) {
            full = full.added(new BannerDesign.Layer(STRIPE, DyeColor.byId(i)));
        }
        check(helper, full.layers().size() == BannerDesign.MAX && BannerDesign.MAX == 6, "six layers at most: " + full.layers().size());
        check(helper, design.banner(registries).getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().size() == 2
                && BannerDesign.EMPTY.added(new BannerDesign.Layer(Identifier.withDefaultNamespace("no_such_pattern"), DyeColor.RED)).banner(registries)
                        .getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty(), "a pattern that is gone is left out");
        BannerDesign hidden = design.toggled(0);
        List<BannerPatternLayers.Layer> shown = hidden.banner(registries).getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers();
        check(helper, hidden.layers().size() == 2 && hidden.layers().get(0).hidden() && hidden.woven().size() == 1 && shown.size() == 1
                && shown.get(0).color() == DyeColor.BLUE, "a hidden layer kept in the design, not on the banner: " + hidden);
        check(helper, hidden.toggled(0).equals(design) && hidden.toggled(5).equals(hidden) && !hidden.equals(design), "shown again, as it was");
        check(helper, design.toggled(0).toggled(1).banner(registries).getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty()
                && design.toggled(0).toggled(1).banner(registries).is(Items.BANNER.pick(DyeColor.YELLOW)), "every layer hidden: the plain banner");
        JsonElement json = BannerDesign.CODEC.encodeStart(JsonOps.INSTANCE, hidden).getOrThrow();
        check(helper, BannerDesign.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(hidden) && json.toString().split("hidden").length == 2,
                "written with \"hidden\" on the hidden layer alone, and read back the same: " + json);
        helper.succeed();
    }

    /**
     * A hidden layer is not woven (the user, 2026-12-05: an eye on each layer): two white banners, red dye for the stripe,
     * the border hidden - two banners with the stripe alone, the border's blue dye kept in its slot, which still takes
     * it; a hidden layer of a pattern the loom lacks does not stop it.
     */
    static void hidden(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredLoomBlockEntity loom = loom(helper, pos, true, true);
        BannerDesign design = two().added(new BannerDesign.Layer(CREEPER, DyeColor.GREEN)).toggled(1).toggled(2);
        loom.setDesign(design);
        check(helper, loom.missingPattern() < 0, "the hidden creeper's pattern not wanted: " + loom.missingPattern());
        check(helper, loom.canPlaceItem(PoweredLoomBlockEntity.FIRST_DYE + 1, dye(DyeColor.BLUE, 1))
                && !loom.canPlaceItem(PoweredLoomBlockEntity.FIRST_DYE + 1, dye(DyeColor.RED, 1)), "the hidden layer's slot still takes its dye alone");
        loom.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE), 2));
        loom.setItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 2));
        loom.setItem(PoweredLoomBlockEntity.FIRST_DYE + 1, dye(DyeColor.BLUE, 3));
        BannerDesign stripe = BannerDesign.EMPTY.added(new BannerDesign.Layer(STRIPE, DyeColor.RED));
        helper.succeedWhen(() -> {
            Container chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            int woven = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                ItemStack stack = chest.getItem(i);
                if (stripe.equals(BannerDesign.of(stack))) {
                    woven += stack.getCount();
                }
            }
            check(helper, woven == 2, "two banners of the stripe alone: " + woven);
            check(helper, loom.getItem(PoweredLoomBlockEntity.FIRST_DYE).isEmpty() && loom.getItem(PoweredLoomBlockEntity.FIRST_DYE + 1).getCount() == 3
                    && chest.countItem(Items.DYE.pick(DyeColor.BLUE)) == 0, "the red dye used, the hidden border's blue kept where it was");
            check(helper, loom.job() == dev.nookworks.machine.MachineTuning.time(PoweredLoomBlockEntity.TICKS_PER_LAYER), "a layer's time, not three");
        });
    }

    /** Two white banners, two red and two blue dyes: two banners with the stripe in red under the border in blue, all stock used. */
    static void weaves(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredLoomBlockEntity loom = loom(helper, pos, true, true);
        loom.setDesign(two());
        loom.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE), 2));
        loom.setItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 2));
        loom.setItem(PoweredLoomBlockEntity.FIRST_DYE + 1, dye(DyeColor.BLUE, 2));
        helper.succeedWhen(() -> {
            Container chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            int woven = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                ItemStack stack = chest.getItem(i);
                if (two().equals(BannerDesign.of(stack))) {
                    woven += stack.getCount();
                }
            }
            check(helper, woven == 2, "two banners of the design in the chest: " + woven);
            check(helper, loom.getItem(PoweredLoomBlockEntity.BANNER).isEmpty() && loom.getItem(PoweredLoomBlockEntity.FIRST_DYE).isEmpty()
                    && loom.getItem(PoweredLoomBlockEntity.FIRST_DYE + 1).isEmpty(), "a plain banner and a dye a layer used for each");
        });
    }

    /** Its banner slot takes plain banners of the base's colour; each layer's slot that layer's dye; a slot past the layers nothing. */
    static void takes(GameTestHelper helper) {
        PoweredLoomBlockEntity loom = loom(helper, new BlockPos(2, 2, 2), false, false);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        check(helper, loom.canPlaceItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE)))
                && !loom.canPlaceItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 1)), "with no design: a white banner, no dye");
        loom.setDesign(two().withBase(DyeColor.BLACK));
        check(helper, loom.canPlaceItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.BLACK)))
                && !loom.canPlaceItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE)))
                && !loom.canPlaceItem(PoweredLoomBlockEntity.BANNER, two().withBase(DyeColor.BLACK).banner(registries)),
                "banners of the base's colour, plain ones alone");
        check(helper, loom.canPlaceItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 1)) && !loom.canPlaceItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.BLUE, 1))
                && loom.canPlaceItem(PoweredLoomBlockEntity.FIRST_DYE + 1, dye(DyeColor.BLUE, 1))
                && !loom.canPlaceItem(PoweredLoomBlockEntity.FIRST_DYE + 2, dye(DyeColor.BLUE, 1)), "each layer's dye in that layer's slot, none past the layers");
        check(helper, loom.canPlaceItem(PoweredLoomBlockEntity.PATTERN, new ItemStack(Items.CREEPER_BANNER_PATTERN))
                && !loom.canPlaceItem(PoweredLoomBlockEntity.PATTERN, new ItemStack(Items.PAPER)), "its fitting takes a banner pattern");
        check(helper, loom.getSlotsForFace(Direction.UP).length == 7 && loom.getSlotsForFace(Direction.DOWN)[0] == PoweredLoomBlockEntity.OUTPUT,
                "banners and dyes from above, the banner out below");
        helper.succeed();
    }

    /**
     * The creeper charge wants its item at a loom: with none, the loom has it not and says so; with the item in its slot
     * it has it; and with the item learnt by a bank with power beside it, too. A banner woven so, of a pattern only the
     * bank gives, is the bank's owner's quest book's weaving from the bank.
     */
    static void itemPattern(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        PoweredLoomBlockEntity loom = loom(helper, pos, false, true);
        check(helper, loom.has(STRIPE) && !loom.has(CREEPER) && !loom.has(Identifier.withDefaultNamespace("no_such_pattern")), "a plain pattern, not the creeper's");
        loom.setItem(PoweredLoomBlockEntity.PATTERN, new ItemStack(Items.CREEPER_BANNER_PATTERN));
        check(helper, loom.has(CREEPER) && !loom.has(Identifier.withDefaultNamespace("skull")), "with its item in the slot, the creeper's - not the skull's");
        loom.setItem(PoweredLoomBlockEntity.PATTERN, ItemStack.EMPTY);
        loom.setDesign(BannerDesign.EMPTY.added(new BannerDesign.Layer(CREEPER, DyeColor.GREEN)));
        loom.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE)));
        helper.setBlock(pos.east(), TecBlocks.MOB_DATA_BANK.get().defaultBlockState());
        MobDataBankBlockEntity bank = helper.getBlockEntity(pos.east(), MobDataBankBlockEntity.class);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        bank.setOwner(owner.getUUID());
        helper.onEachTick(() -> loom.energy().set((int) loom.energy().getCapacityAsLong()));
        helper.runAfterDelay(20, () -> {
            check(helper, loom.machineStatus() == TecStatus.NO_BANNER_PATTERN && loom.missingPattern() == 0, "it says a pattern is missing: " + loom.machineStatus());
            check(helper, bank.powered() && bank.uses() == 1, "the bank beside it has its power");
            bank.collectForTest(Collected.Kind.PATTERNS, Items.CREEPER_BANNER_PATTERN);
            check(helper, loom.has(CREEPER) && loom.missingPattern() < 0, "learnt by the bank, it has it");
        });
        helper.runAfterDelay(40, () -> {
            check(helper, loom.machineStatus() == TecStatus.NO_DYE, "and now it only wants its dye: " + loom.machineStatus());
            check(helper, !TecGameTests.earned(helper, owner, TecTriggers.LOOM_FROM_BANK), "nothing woven yet, nothing lent");
            loom.setItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.GREEN, 1));
            helper.succeedWhen(() -> {
                check(helper, loom.getItem(PoweredLoomBlockEntity.BANNER).isEmpty(), "its dye given, the banner woven");
                check(helper, TecGameTests.earned(helper, owner, TecTriggers.LOOM_FROM_BANK), "woven of the bank's pattern: its owner's quest");
            });
        });
    }

    /**
     * Stock of the design before is never woven into the new one (r2, Gemini C-01): over a chest with no room, where it
     * cannot go down, a powered loom whose base turns black keeps its white banners and waits; one whose stripe turns blue
     * keeps its red dye; and with room, the stray stock is down the tick after the change, before a geared loom weaves.
     */
    static void strayNotWoven(GameTestHelper helper) {
        BannerDesign red = BannerDesign.EMPTY.added(new BannerDesign.Layer(STRIPE, DyeColor.RED));
        // the base changed, over a full chest
        BlockPos basePos = new BlockPos(1, 2, 1);
        PoweredLoomBlockEntity base = loom(helper, basePos, true, true);
        Container full = helper.getBlockEntity(basePos.below(), ChestBlockEntity.class);
        for (int slot = 0; slot < full.getContainerSize(); slot++) {
            full.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        base.setDesign(red);
        base.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE), 3));
        base.setItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 3));
        base.setDesign(red.withBase(DyeColor.BLACK));
        // a layer's colour changed, over a full chest
        BlockPos dyePos = new BlockPos(4, 2, 1);
        PoweredLoomBlockEntity dyed = loom(helper, dyePos, true, true);
        Container alsoFull = helper.getBlockEntity(dyePos.below(), ChestBlockEntity.class);
        for (int slot = 0; slot < alsoFull.getContainerSize(); slot++) {
            alsoFull.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        dyed.setDesign(red);
        dyed.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE), 3));
        dyed.setItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 3));
        dyed.setDesign(BannerDesign.EMPTY.added(new BannerDesign.Layer(STRIPE, DyeColor.BLUE)));
        // with room below and the fastest gear: down before anything is woven of it
        BlockPos gearPos = new BlockPos(1, 2, 4);
        PoweredLoomBlockEntity geared = loom(helper, gearPos, true, true);
        geared.setItem(PoweredLoomBlockEntity.GEAR, new ItemStack(dev.nookworks.registry.ModItems.VELARIUM_SORTER_GEAR.get()));
        geared.setDesign(red);
        geared.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE), 3));
        geared.setItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 3));
        geared.setDesign(red.withBase(DyeColor.BLACK));
        helper.runAfterDelay(50, () -> {
            check(helper, base.getItem(PoweredLoomBlockEntity.BANNER).getCount() == 3 && base.getItem(PoweredLoomBlockEntity.FIRST_DYE).getCount() == 3
                    && base.getItem(PoweredLoomBlockEntity.OUTPUT).isEmpty(), "white banners over a full chest are not woven black: "
                    + base.getItem(PoweredLoomBlockEntity.BANNER) + ", " + base.getItem(PoweredLoomBlockEntity.OUTPUT));
            check(helper, base.machineStatus() == TecStatus.OUTPUT_BLOCKED, "it waits on room below: " + base.machineStatus());
            check(helper, dyed.getItem(PoweredLoomBlockEntity.FIRST_DYE).getCount() == 3 && dyed.getItem(PoweredLoomBlockEntity.BANNER).getCount() == 3
                    && dyed.getItem(PoweredLoomBlockEntity.OUTPUT).isEmpty(), "red dye over a full chest is not woven into a blue stripe: "
                    + dyed.getItem(PoweredLoomBlockEntity.FIRST_DYE) + ", " + dyed.getItem(PoweredLoomBlockEntity.OUTPUT));
            Container chest = helper.getBlockEntity(gearPos.below(), ChestBlockEntity.class);
            check(helper, chest.countItem(Items.BANNER.pick(DyeColor.WHITE)) == 3 && chest.countItem(Items.BANNER.pick(DyeColor.BLACK)) == 0
                    && geared.getItem(PoweredLoomBlockEntity.OUTPUT).isEmpty(), "geared, with room: the white banners down whole, none woven black");
            helper.succeed();
        });
    }

    /**
     * With no layer it says no design; a design changed over stock it does not use hands that stock down - a banner of
     * another colour, a dye that is no layer's.
     */
    static void missing(GameTestHelper helper) {
        PoweredLoomBlockEntity bare = loom(helper, new BlockPos(1, 2, 1), true, true);
        BlockPos pos = new BlockPos(4, 2, 4);
        PoweredLoomBlockEntity loom = loom(helper, pos, true, false);
        loom.setDesign(two());
        loom.setItem(PoweredLoomBlockEntity.BANNER, new ItemStack(Items.BANNER.pick(DyeColor.WHITE), 3));
        loom.setItem(PoweredLoomBlockEntity.FIRST_DYE, dye(DyeColor.RED, 5));
        loom.setItem(PoweredLoomBlockEntity.FIRST_DYE + 1, dye(DyeColor.BLUE, 5));
        loom.setDesign(BannerDesign.EMPTY.withBase(DyeColor.BLACK).added(new BannerDesign.Layer(STRIPE, DyeColor.RED)));
        helper.runAfterDelay(40, () -> {
            check(helper, bare.machineStatus() == TecStatus.NO_DESIGN, "no layer: " + bare.machineStatus());
            Container chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, chest.countItem(Items.BANNER.pick(DyeColor.WHITE)) == 3 && chest.countItem(Items.DYE.pick(DyeColor.BLUE)) == 5,
                    "the white banners and the blue dye went down");
            check(helper, loom.getItem(PoweredLoomBlockEntity.FIRST_DYE).getCount() == 5 && loom.getItem(PoweredLoomBlockEntity.BANNER).isEmpty()
                    && loom.getItem(PoweredLoomBlockEntity.FIRST_DYE + 1).isEmpty(), "the red dye, still a layer's, stays");
            helper.succeed();
        });
    }

    /**
     * Its design reaches its screen whole, a hidden layer too, on the banner it weaves (which shows the layers woven
     * alone); every pattern there is is offered; a click on the design's slot, which no screen shows, does nothing -
     * not even with a banner in hand, its design no longer copied so (the design screen's own shelf does it); and the
     * design is kept through a save, a hidden layer hidden still.
     */
    static void screen(GameTestHelper helper) {
        PoweredLoomBlockEntity loom = loom(helper, new BlockPos(2, 2, 2), false, false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PoweredLoomMenu menu = PoweredLoomMenu.server(1, player.getInventory(), loom);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        check(helper, menu.patterns().size() == registries.lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN).listElements().count()
                && menu.patterns().size() >= 40, "every pattern offered: " + menu.patterns().size());
        BannerDesign design = two().withBase(DyeColor.CYAN).toggled(0);
        menu.setDesign(player, design);
        ItemStack sent = menu.slots.get(PoweredLoomMenu.DESIGN_SLOT).getItem();
        check(helper, loom.design().equals(design) && menu.design().equals(design), "its screen is sent the design whole, the hidden layer too: " + menu.design());
        check(helper, two().withBase(DyeColor.CYAN).toggled(0).woven().equals(BannerDesign.of(sent).layers()) && sent.is(Items.BANNER.pick(DyeColor.CYAN)),
                "on the banner it weaves, which shows the woven layer alone: " + sent);
        ItemStack finished = two().withBase(DyeColor.PINK).banner(registries);
        menu.setCarried(finished.copy());
        menu.clicked(PoweredLoomMenu.DESIGN_SLOT, 0, ContainerInput.PICKUP, player);
        check(helper, loom.design().equals(design) && ItemStack.matches(menu.getCarried(), finished), "a click on the design's slot does nothing: " + loom.design());
        CompoundTag tag = loom.saveWithoutMetadata(registries);
        loom.setDesign(BannerDesign.EMPTY);
        loom.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        check(helper, loom.design().equals(design), "kept through a save, the layer hidden still: " + loom.design());
        helper.succeed();
    }

    /**
     * The design screen's design, sent whole: it crosses the wire as it was, six layers at most; the loom takes it, its
     * base and its layers in order - one whose pattern it cannot lay yet (the creeper's, without its item) kept, as a
     * copied banner's is, and said to be missing - but not a layer of a pattern the game does not know; and a layer
     * dragged in the list lands where it is let go.
     */
    static void sentWhole(GameTestHelper helper) {
        PoweredLoomBlockEntity loom = loom(helper, new BlockPos(2, 2, 2), false, false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PoweredLoomMenu menu = PoweredLoomMenu.server(1, player.getInventory(), loom);
        BannerDesign asked = new BannerDesign(DyeColor.PINK, List.of(new BannerDesign.Layer(STRIPE, DyeColor.RED, true), new BannerDesign.Layer(CREEPER, DyeColor.GREEN),
                new BannerDesign.Layer(Identifier.withDefaultNamespace("no_such_pattern"), DyeColor.BLACK), new BannerDesign.Layer(BORDER, DyeColor.BLUE)));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        TecNetwork.LoomDesign.STREAM_CODEC.encode(buf, new TecNetwork.LoomDesign(menu.containerId, asked));
        TecNetwork.LoomDesign heard = TecNetwork.LoomDesign.STREAM_CODEC.decode(buf);
        check(helper, heard.containerId() == menu.containerId && heard.design().equals(asked) && buf.readableBytes() == 0, "crossed the wire as it was: " + heard);
        menu.setDesign(player, heard.design());
        BannerDesign taken = new BannerDesign(DyeColor.PINK, List.of(asked.layers().get(0), asked.layers().get(1), asked.layers().get(3)));
        check(helper, loom.design().equals(taken) && menu.design().equals(taken), "taken but for the unknown pattern's layer: " + loom.design());
        check(helper, loom.missingPattern() == 1, "the creeper's said to be missing: " + loom.missingPattern());
        List<BannerDesign.Layer> many = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            many.add(new BannerDesign.Layer(STRIPE, DyeColor.byId(i)));
        }
        menu.setDesign(player, new BannerDesign(DyeColor.WHITE, many));
        check(helper, loom.design().layers().size() == BannerDesign.MAX, "six layers at most: " + loom.design().layers().size());
        BannerDesign three = two().added(new BannerDesign.Layer(CREEPER, DyeColor.BLACK));
        check(helper, three.movedTo(0, 2).layers().stream().map(BannerDesign.Layer::pattern).toList().equals(List.of(BORDER, CREEPER, STRIPE))
                && three.movedTo(2, 0).layers().stream().map(BannerDesign.Layer::pattern).toList().equals(List.of(CREEPER, STRIPE, BORDER))
                && three.movedTo(1, 1).equals(three) && three.movedTo(0, 7).equals(three), "a layer dragged lands where it is let go: " + three.movedTo(0, 2));
        helper.succeed();
    }

    /**
     * The player's saved designs: the newest first, a design saved again moved to the front rather than kept twice, the
     * oldest let go past 32, one taken off by its place; written and read back the same, and a file edited by hand read
     * as the screen would keep it.
     */
    /**
     * The design screen's account of what it sent and heard back (the review of 2026-12-05): a design shown at once and
     * kept while it is on its way; another player's change shown as it comes; sends the server folded into one of its
     * ticks, or one it already had, let go in a few seconds - not left to take another player's same change for their
     * answer - and the screen showing what the loom holds.
     */
    static void echo(GameTestHelper helper) {
        BannerDesign old = two();
        BannerDesign x = old.withBase(DyeColor.RED);
        BannerDesign y = old.withBase(DyeColor.BLUE);
        dev.nooktech.machine.Echo<BannerDesign> echo = new dev.nooktech.machine.Echo<>(old);
        echo.sent(x);
        BannerDesign shown = x;
        for (int i = 0; i < 10; i++) {
            shown = echo.tick(old, shown);
        }
        check(helper, shown.equals(x), "shown while it is on its way: " + shown);
        shown = echo.tick(x, shown);
        check(helper, shown.equals(x) && echo.waiting() == 0, "and heard back");
        shown = echo.tick(y, shown);
        check(helper, shown.equals(y), "another player's change shown: " + shown);

        echo = new dev.nooktech.machine.Echo<>(old);
        for (BannerDesign sent : List.of(x, y, x)) { // a change, another, undone: the server's ticks fold the last two together
            echo.sent(sent);
            shown = sent;
        }
        for (int i = 0; i <= dev.nooktech.machine.Echo.ANSWER_WAIT + 1; i++) {
            shown = echo.tick(x, shown);
        }
        check(helper, shown.equals(x) && echo.waiting() == 0, "sends folded into one let go: " + echo.waiting());
        shown = echo.tick(y, shown);
        check(helper, shown.equals(y), "then another player's change to the same design is shown, not taken for an answer: " + shown);

        echo = new dev.nooktech.machine.Echo<>(old);
        echo.sent(x); // taken as the design the loom had (what the world lacks left out of it)
        shown = x;
        for (int i = 0; i <= dev.nooktech.machine.Echo.ANSWER_WAIT + 1; i++) {
            shown = echo.tick(old, shown);
        }
        check(helper, shown.equals(old), "a send never heard back: the loom's design shown: " + shown);
        helper.succeed();
    }

    static void savedDesigns(GameTestHelper helper) {
        BannerDesign red = two();
        BannerDesign pink = two().withBase(DyeColor.PINK);
        List<BannerDesign> saved = SavedDesigns.saved(SavedDesigns.saved(List.of(), red), pink);
        check(helper, saved.equals(List.of(pink, red)), "the newest first: " + saved);
        saved = SavedDesigns.saved(saved, red);
        check(helper, saved.equals(List.of(red, pink)), "saved again, moved to the front and kept once: " + saved);
        List<BannerDesign> all = List.of();
        for (int i = 0; i < 40; i++) {
            all = SavedDesigns.saved(all, BannerDesign.EMPTY.withBase(DyeColor.byId(i % 16)).added(new BannerDesign.Layer(STRIPE, DyeColor.byId(i / 16))));
        }
        check(helper, all.size() == SavedDesigns.MOST && SavedDesigns.MOST == 32 && all.get(0).layers().get(0).colour() == DyeColor.byId(2),
                "32 at most, the newest kept: " + all.size());
        check(helper, SavedDesigns.removed(saved, 0).equals(List.of(pink)) && SavedDesigns.removed(saved, 5).equals(saved), "one taken off by its place");
        JsonElement json = SavedDesigns.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
        check(helper, SavedDesigns.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(saved), "read back the same: " + json);
        List<BannerDesign> twice = new ArrayList<>(all);
        twice.addAll(all);
        twice.add(0, red);
        twice.add(1, red);
        List<BannerDesign> read = SavedDesigns.CODEC.parse(JsonOps.INSTANCE, SavedDesigns.CODEC.encodeStart(JsonOps.INSTANCE, twice).getOrThrow()).getOrThrow();
        check(helper, read.size() == SavedDesigns.MOST && read.get(0).equals(red) && read.stream().distinct().count() == read.size(),
                "a file with doubles and too many read as kept: " + read.size());
        // the file (the review of 2026-12-05): written whole through a file beside it, and one not read whole kept apart
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("nooktech_designs");
            java.nio.file.Path file = dir.resolve("banner_designs.json");
            SavedDesigns.write(file, saved);
            SavedDesigns.Read back = SavedDesigns.read(file, problem -> {});
            check(helper, back.whole() && back.designs().equals(saved), "written and read back whole: " + back);
            check(helper, !java.nio.file.Files.exists(dir.resolve("banner_designs.json.new")), "nothing left beside it");
            com.google.gson.JsonObject odd = json.getAsJsonObject().deepCopy();
            odd.getAsJsonArray("designs").add(com.google.gson.JsonParser.parseString("{\"base\": \"not_a_colour\", \"layers\": 7}"));
            java.nio.file.Files.writeString(file, odd.toString());
            back = SavedDesigns.read(file, problem -> {});
            check(helper, !back.whole() && back.designs().equals(saved), "a design it cannot read: the rest shown, the file not read whole: " + back);
            java.nio.file.Files.delete(file);
            java.nio.file.Files.delete(dir);
        } catch (java.io.IOException e) {
            throw helper.assertionException("the designs' file: " + e);
        }
        helper.succeed();
    }
}
