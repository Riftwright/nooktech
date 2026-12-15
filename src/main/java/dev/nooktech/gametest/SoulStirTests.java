package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.Renewables;
import dev.nooktech.machine.SoulStirring;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.sifter.SoulSoilFinds;
import dev.nookworks.block.entity.SifterBlockEntity;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.experience.Move;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.mercury.StirringTankBlockEntity;
import dev.nookworks.registry.ModBlocks;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Soul sand and soul soil stirred in Nookworks' Stirring Tank (the user, 2026-11-23; dev.nooktech.machine.SoulStirring):
 * the two tanks the add-on gives it - creosote oil, liquid experience - filled through the block's fluid capability and
 * its screen's Liquid tab, saved and kept in its item; sand into soul sand and dirt into soul soil with both, dirt into
 * Nookworks' mud with neither; the tank's still with a part switched off. And what sifting soul soil turns up once in
 * a long while (dev.nooktech.sifter.SoulSoilFinds): the game's own things to collect, the lot under 0.05 % a block.
 */
final class SoulStirTests {
    private SoulStirTests() {}

    static void register() {
        test("stirring_tank_has_creosote_and_experience_tanks", SoulStirTests::tanks);
        test("stirring_tank_stirs_sand_into_soul_sand", 400, SoulStirTests::soulSand);
        test("stirring_tank_stirs_dirt_into_soul_soil_or_mud", 400, SoulStirTests::soulSoilOrMud);
        test("stirring_tank_soul_tanks_in_its_screen", SoulStirTests::screen);
        test("stirring_tank_soul_tanks_stay_with_parts_off", SoulStirTests::switchedOff);
        test("stirring_tank_soul_soil_and_mud_keep_their_work_apart", 200, SoulStirTests::workKeptApart);
        test("soul_soil_sifts_the_games_collectibles_rarely", SoulStirTests::finds);
    }

    private static FluidResource creosote() {
        return FluidResource.of(TecFluids.CREOSOTE_OIL.get());
    }

    private static FluidResource experience() {
        return FluidResource.of(ExperienceFluids.SOURCE.get());
    }

    /** A powered Stirring Tank over a chest. */
    private static StirringTankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.CHEST);
        helper.setBlock(pos, ModBlocks.STIRRING_TANK.get());
        StirringTankBlockEntity tank = helper.getBlockEntity(pos, StirringTankBlockEntity.class);
        helper.onEachTick(() -> tank.energy().set(10_000));
        return tank;
    }

    private static SoulStirring.Held held(StirringTankBlockEntity tank) {
        return (SoulStirring.Held) tank;
    }

    /** The block's fluid handler as a pipe at {@code side} finds it. */
    private static ResourceHandler<FluidResource> piped(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), side);
    }

    static void tanks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos);
        ResourceHandler<FluidResource> side = piped(helper, pos, Direction.NORTH);
        check(helper, Move.insert(side, creosote(), 1_000) == 1_000 && held(tank).nooktech$soulStored(SoulStirring.CREOSOTE) == 1_000,
                "a pipe at its side fills its creosote oil tank: " + held(tank).nooktech$soulStored(SoulStirring.CREOSOTE));
        check(helper, !tank.topFeeds(), "fed from the side, its top is no feed");
        ResourceHandler<FluidResource> top = piped(helper, pos, Direction.UP);
        check(helper, Move.insert(top, experience(), 600) == 600 && held(tank).nooktech$soulStored(SoulStirring.EXPERIENCE) == 600,
                "and one above its liquid experience tank: " + held(tank).nooktech$soulStored(SoulStirring.EXPERIENCE));
        // the top a feed for our tanks as for Nookworks' own: no biodiesel is pushed up into that line (r2, Gemini C-03)
        check(helper, tank.topFeeds(), "what comes into them from above makes the top a feed");
        check(helper, Move.insert(side, creosote(), 9_000) == SoulStirring.TANK - 1_000, "each holds four buckets, no more");
        check(helper, Move.insert(side, FluidResource.of(Fluids.WATER), 500) == 500 && tank.waterStored() == 500
                && held(tank).nooktech$soulStored(SoulStirring.CREOSOTE) == SoulStirring.TANK, "water still goes to Nookworks' water tank");
        check(helper, Move.insert(side, FluidResource.of(TecFluids.COAL_TAR.get()), 100) == 0, "coal tar is taken by none of them");
        try (var transaction = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            check(helper, side.extract(creosote(), 100, transaction) == 0, "a pipe draws nothing back out of them");
        }
        // saved under our names, read again
        CompoundTag saved = SaveTests.saved(helper, tank);
        check(helper, saved.contains("nooktech_creosote_oil") && saved.contains("nooktech_experience"), "saved with the tank: " + saved.keySet());
        StirringTankBlockEntity loaded = SaveTests.reload(helper, pos, StirringTankBlockEntity.class);
        check(helper, held(loaded).nooktech$soulStored(SoulStirring.CREOSOTE) == SoulStirring.TANK
                && held(loaded).nooktech$soulStored(SoulStirring.EXPERIENCE) == 600, "and read again");
        // broken, its item keeps them with Nookworks' own liquids, and they are its own again set down
        BlockPos at = helper.absolutePos(pos);
        List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(helper.getLevel().getBlockState(at), helper.getLevel(), at, loaded, null, ItemStack.EMPTY);
        ItemStack item = drops.stream().filter(stack -> stack.is(ModBlocks.STIRRING_TANK.get().asItem())).findFirst().orElse(ItemStack.EMPTY);
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, ModBlocks.STIRRING_TANK.get());
        StirringTankBlockEntity again = helper.getBlockEntity(pos, StirringTankBlockEntity.class);
        check(helper, held(again).nooktech$soulStored(SoulStirring.CREOSOTE) == 0, "a new tank holds none");
        again.applyComponentsFromItemStack(item);
        check(helper, held(again).nooktech$soulStored(SoulStirring.CREOSOTE) == SoulStirring.TANK
                && held(again).nooktech$soulStored(SoulStirring.EXPERIENCE) == 600 && again.waterStored() == 500,
                "broken and set down, it holds what it held: " + item.getComponents());
        // a tank that never held any saves nothing of ours
        helper.setBlock(pos.east(2), ModBlocks.STIRRING_TANK.get());
        CompoundTag plain = SaveTests.saved(helper, helper.getBlockEntity(pos.east(2), StirringTankBlockEntity.class));
        check(helper, !plain.contains("nooktech_creosote_oil") && !plain.contains("nooktech_experience"), "an empty one saves nothing of ours");
        helper.succeed();
    }

    /**
     * Sand stirred with creosote oil and liquid experience: soul sand, each block taking its share of both; short of
     * experience the last waits. The player near the tank earns the quest book's soul stirring.
     */
    static void soulSand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos);
        ServerPlayer near = ProgressTests.near(helper, pos);
        check(helper, !TecGameTests.earned(helper, near, TecTriggers.SOUL_STIRRED), "nothing stirred yet, nothing earned");
        check(helper, tank.canPlaceItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.SAND))
                && !tank.canPlaceItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.RED_SAND)), "its input takes sand, not red sand");
        check(helper, Renewables.Stir.of(new ItemStack(Items.SAND)) == Renewables.Stir.SOUL_SAND
                && Renewables.Stir.SOUL_SAND.creosote() == SoulStirring.CREOSOTE_PER_BLOCK
                && Renewables.Stir.SOUL_SAND.experience() == SoulStirring.EXPERIENCE_PER_BLOCK, "sand is stirred with both liquids");
        tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.SAND, 3));
        ResourceHandler<FluidResource> side = piped(helper, pos, Direction.NORTH);
        // creosote for three, experience for two: the third waits for its experience
        Move.insert(side, creosote(), 3 * SoulStirring.CREOSOTE_PER_BLOCK);
        Move.insert(side, experience(), 2 * SoulStirring.EXPERIENCE_PER_BLOCK);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.SOUL_SAND) == 2, "two soul sand: " + countIn(chest, Items.SOUL_SAND));
            check(helper, tank.getItem(StirringTankBlockEntity.INPUT).getCount() == 1, "one sand left");
            check(helper, held(tank).nooktech$soulStored(SoulStirring.CREOSOTE) == SoulStirring.CREOSOTE_PER_BLOCK
                    && held(tank).nooktech$soulStored(SoulStirring.EXPERIENCE) == 0, "each took its creosote oil and its experience");
            check(helper, tank.guiStatus() == MachineStatus.NO_REAGENT, "short of experience it waits, saying so: " + tank.guiStatus());
            check(helper, TecGameTests.earned(helper, near, TecTriggers.SOUL_STIRRED), "soul sand stirred earns the player near it the quest book's");
        });
    }

    static void soulSoilOrMud(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity soul = tank(helper, pos);
        soul.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.DIRT, 2));
        ResourceHandler<FluidResource> side = piped(helper, pos, Direction.NORTH);
        Move.insert(side, creosote(), 1_000);
        Move.insert(side, experience(), 1_000);
        Move.insert(side, FluidResource.of(Fluids.WATER), 1_000); // water too: the two liquids decide
        // beside it, a tank with water alone: Nookworks' mud, as ever
        BlockPos mudPos = new BlockPos(3, 2, 1);
        StirringTankBlockEntity mud = tank(helper, mudPos);
        mud.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.DIRT, 2));
        Move.insert(piped(helper, mudPos, Direction.NORTH), FluidResource.of(Fluids.WATER), 1_000);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, countIn(chest, Items.SOUL_SOIL) == 2 && countIn(chest, Items.MUD) == 0,
                    "dirt with the two liquids is soul soil: " + countIn(chest, Items.SOUL_SOIL));
            check(helper, soul.waterStored() == 1_000 && held(soul).nooktech$soulStored(SoulStirring.CREOSOTE) == 1_000 - 2 * SoulStirring.CREOSOTE_PER_BLOCK
                    && held(soul).nooktech$soulStored(SoulStirring.EXPERIENCE) == 1_000 - 2 * SoulStirring.EXPERIENCE_PER_BLOCK,
                    "its water untouched, its two liquids taken");
            ChestBlockEntity mudChest = helper.getBlockEntity(mudPos.below(), ChestBlockEntity.class);
            check(helper, countIn(mudChest, Items.MUD) == 2 && countIn(mudChest, Items.SOUL_SOIL) == 0,
                    "dirt with neither is Nookworks' mud: " + countIn(mudChest, Items.MUD));
        });
    }

    static void screen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.STIRRING_TANK, tank, MachineMenu.data(tank), tank);
        SoulStirring.Shown shown = (SoulStirring.Shown) menu;
        check(helper, shown.nooktech$soulTanks(), "the Stirring Tank's screen has the two tanks");
        // in its row after its own five, as Nookworks draws its own (MachineLayout#addTanks; the user, 2026-11-25: not
        // in the Extra Slots tab), the bay crowded up to make room
        check(helper, MachineLayout.STIRRING_TANK.addOnTanks().size() == 2 && MachineLayout.STIRRING_TANK.arrowDown(),
                "two tanks of ours in its row: " + MachineLayout.STIRRING_TANK.addOnTanks());
        // the Liquid tab works them after Nookworks' five: a bucket of creosote oil, a bottle of experience poured in
        SoulStirring.Liquids liquids = new SoulStirring.Liquids(new dev.nookworks.machine.MachineLiquids(menu), menu);
        int own = MachineLayout.STIRRING_TANK.tanks().size();
        check(helper, liquids.count() == own + 2 && liquids.which(own) == SoulStirring.CREOSOTE && liquids.which(own + 1) == SoulStirring.EXPERIENCE
                && liquids.which(0) < 0, "seven tanks in its Liquid tab, ours last");
        // what it makes is drawn first, as Nookworks' own tab has it (LiquidTab.Tanks#makes): its biodiesel, none of ours
        dev.nookworks.machine.MachineLiquids nookworks = new dev.nookworks.machine.MachineLiquids(menu);
        for (int i = 0; i < liquids.count(); i++) {
            check(helper, liquids.makes(i) == (i < own && nookworks.makes(i)), "tank " + i + " holds what it makes: " + liquids.makes(i));
        }
        check(helper, java.util.stream.IntStream.range(0, own).anyMatch(liquids::makes), "one of its own does");
        ItemStack bucket = new ItemStack(TecFluids.CREOSOTE_OIL_BUCKET.get());
        check(helper, liquids.takes(bucket) && liquids.takes(new ItemStack(Items.WATER_BUCKET)) && !liquids.takes(new ItemStack(Items.LAVA_BUCKET)),
                "its bottom slot takes a creosote oil bucket, and water as before");
        ItemStack emptied = liquids.pour(bucket, false);
        check(helper, emptied.is(Items.BUCKET) && held(tank).nooktech$soulStored(SoulStirring.CREOSOTE) == 1_000, "poured in: " + emptied);
        check(helper, shown.nooktech$soulAmount(SoulStirring.CREOSOTE) == 1_000 && liquids.drawable(own) && !liquids.drawable(own + 1),
                "the screen is told what it holds, and creosote oil can be drawn");
        ItemStack filled = liquids.draw(own, new ItemStack(Items.BUCKET), false);
        check(helper, filled.is(TecFluids.CREOSOTE_OIL_BUCKET.get()) && held(tank).nooktech$soulStored(SoulStirring.CREOSOTE) == 0, "and drawn back: " + filled);
        ItemStack water = liquids.pour(new ItemStack(Items.WATER_BUCKET), false);
        check(helper, water.is(Items.BUCKET) && tank.waterStored() == 1_000, "Nookworks' own tanks are worked as before");
        // the menu its screen opens wraps its tanks so (mixin.MachineMenuMixin): a client's has the same count of numbers
        MachineMenu client = new MachineMenu(0, player.getInventory(), MachineLayout.STIRRING_TANK, new net.minecraft.world.SimpleContainer(
                MachineLayout.STIRRING_TANK.slotCount()), new net.minecraft.world.inventory.SimpleContainerData(MachineMenu.DATA_COUNT), null);
        check(helper, ((SoulStirring.Shown) client).nooktech$soulTanks() && ((SoulStirring.Shown) client).nooktech$soulAmount(0) == 0,
                "a client's menu has them too");
        MachineMenu crusher = new MachineMenu(0, player.getInventory(), MachineLayout.CRUSHER, new net.minecraft.world.SimpleContainer(
                MachineLayout.CRUSHER.slotCount()), new net.minecraft.world.inventory.SimpleContainerData(MachineMenu.DATA_COUNT), null);
        check(helper, !((SoulStirring.Shown) crusher).nooktech$soulTanks(), "another machine's has none");
        helper.succeed();
    }

    /**
     * With a part switched off the tank keeps its two tanks and its jobs, as everything of a part switched off stays and
     * works: what it held is not shut in, and its screen's menu is the same whatever the settings are (r2, Gemini I-03 and
     * I-07) - with the machine upgrades (the gear's slot) off, no Extra Slots tab, its gauges in its tank row now (the
     * 2026-11-26 review: the tab stood there empty).
     */
    static void switchedOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Move.insert(piped(helper, pos, Direction.NORTH), creosote(), 1_000);
        TecStartupConfig.followServer(Map.of(TecParts.COAL_TAR, false, TecParts.MACHINE_UPGRADES, false));
        try {
            check(helper, !SoulStirring.offered(), "with the coal tar off soul stirring is not told of");
            check(helper, Renewables.Stir.of(new ItemStack(Items.SAND)) == Renewables.Stir.SOUL_SAND
                    && tank.canPlaceItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.SAND)), "but the job is still the tank's");
            MachineMenu menu = new MachineMenu(0, player.getInventory(), MachineLayout.STIRRING_TANK, tank, MachineMenu.data(tank), tank);
            check(helper, ((SoulStirring.Shown) menu).nooktech$soulTanks() && ((SoulStirring.Shown) menu).nooktech$soulAmount(SoulStirring.CREOSOTE) == 1_000,
                    "its screen still has the two tanks and what they hold");
            check(helper, !menu.tabs().has(dev.nookworks.menu.tab.MachineTab.ADDON),
                    "and no Extra Slots tab, with no gear's slot to stand in it");
            MachineMenu client = new MachineMenu(0, player.getInventory(), MachineLayout.STIRRING_TANK, new net.minecraft.world.SimpleContainer(
                    MachineLayout.STIRRING_TANK.slotCount()), new net.minecraft.world.inventory.SimpleContainerData(MachineMenu.DATA_COUNT), null);
            check(helper, !client.tabs().has(dev.nookworks.menu.tab.MachineTab.ADDON) && client.slots.size() == menu.slots.size(),
                    "a client's menu the same: " + client.slots.size() + " and " + menu.slots.size() + " slots");
            SoulStirring.Liquids liquids = new SoulStirring.Liquids(new dev.nookworks.machine.MachineLiquids(menu), menu);
            ItemStack drawn = liquids.draw(MachineLayout.STIRRING_TANK.tanks().size(), new ItemStack(Items.BUCKET), false);
            check(helper, drawn.is(TecFluids.CREOSOTE_OIL_BUCKET.get()) && held(tank).nooktech$soulStored(SoulStirring.CREOSOTE) == 0,
                    "what it held is drawn out, not shut in: " + drawn);
            check(helper, Move.insert(piped(helper, pos, Direction.NORTH), creosote(), 100) == 100, "and a pipe still fills it");
        } finally {
            TecStartupConfig.followServer(null);
        }
        check(helper, SoulStirring.offered(), "switched on again");
        helper.succeed();
    }

    /**
     * Dirt is two jobs' input, and neither takes over the other's work: a soul soil half stirred when the two liquids
     * are gone is not mud a tick later (r2, Gemini M-02).
     */
    static void workKeptApart(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        StirringTankBlockEntity tank = tank(helper, pos);
        tank.setItem(StirringTankBlockEntity.INPUT, new ItemStack(Items.DIRT, 4));
        ResourceHandler<FluidResource> side = piped(helper, pos, Direction.NORTH);
        Move.insert(side, creosote(), 1_000);
        Move.insert(side, experience(), 1_000);
        Move.insert(side, FluidResource.of(Fluids.WATER), 1_000);
        helper.runAfterDelay(StirringTankBlockEntity.TICKS / 2, () -> {
            check(helper, tank.guiProgress() > 10, "soul soil half stirred: " + tank.guiProgress());
            for (int which = SoulStirring.CREOSOTE; which <= SoulStirring.EXPERIENCE; which++) {
                var held = held(tank).nooktech$soulTank(which);
                dev.nookworks.fluid.Tanks.set(held, held.getResource(0).getFluid(), 0);
            }
            helper.runAfterDelay(2, () -> {
                check(helper, tank.guiProgress() <= 2, "the two liquids gone, mud starts from nothing: " + tank.guiProgress());
                ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
                check(helper, countIn(chest, Items.MUD) == 0 && countIn(chest, Items.SOUL_SOIL) == 0, "and nothing made on the other's work");
                helper.succeed();
            });
        });
    }

    static void finds(GameTestHelper helper) {
        List<ItemStack> all = SoulSoilFinds.all(helper.getLevel());
        int sherds = 0;
        int horns = 0;
        int discs = 0;
        int patterns = 0;
        int templates = 0;
        for (ItemStack stack : all) {
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            check(helper, id.getNamespace().equals("minecraft"), "only the game's own: " + id);
            if (stack.is(net.minecraft.tags.ItemTags.DECORATED_POT_SHERDS)) {
                sherds++;
            } else if (stack.is(Items.GOAT_HORN)) {
                check(helper, stack.has(DataComponents.INSTRUMENT), "a goat horn with its call");
                horns++;
            } else if (stack.has(DataComponents.JUKEBOX_PLAYABLE)) {
                discs++;
            } else if (stack.has(DataComponents.PROVIDES_BANNER_PATTERNS)) {
                patterns++;
            } else {
                check(helper, id.getPath().endsWith("smithing_template"), "what is left is a smithing template: " + id);
                templates++;
            }
        }
        check(helper, sherds >= 23 && horns == 8 && discs >= 19 && patterns >= 8 && templates >= 18,
                "every sherd, horn, disc, pattern and template: " + sherds + ", " + horns + ", " + discs + ", " + patterns + ", " + templates);
        check(helper, all.stream().anyMatch(stack -> stack.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE))
                && all.stream().anyMatch(stack -> stack.is(Items.MUSIC_DISC_PIGSTEP)), "the netherite upgrade and Pigstep among them");
        check(helper, all.stream().map(stack -> stack.getItem() + "|" + stack.get(DataComponents.INSTRUMENT)).distinct().count() == all.size(),
                "each once: " + all.size());

        // the modifier as the game loaded it: under 0.05 % a block, on the soul soil tables alone
        IGlobalLootModifier loaded = helper.getLevel().getServer().getServerResources().managers()
                .getListener(net.neoforged.neoforge.resource.NeoForgeReloadListeners.LOOT_MODIFIERS_KEY).getModifier(SoulSoilFinds.ID);
        check(helper, loaded instanceof SoulSoilFinds, "the game loaded the modifier: " + loaded);
        SoulSoilFinds finds = (SoulSoilFinds) loaded;
        check(helper, finds.chance() > 0 && finds.chance() < SoulSoilFinds.MOST, "all of them together under 0.05 % a block: " + finds.chance());
        SoulSoilFinds sure = finds.withChance(1.0);
        for (boolean fine : new boolean[] {false, true}) {
            ObjectArrayList<ItemStack> soil = sure.apply(new ObjectArrayList<>(), context(helper, SifterBlockEntity.tableFor(new ItemStack(Items.SOUL_SOIL), fine).identifier()));
            check(helper, soil.size() == 1 && all.stream().anyMatch(stack -> ItemStack.isSameItemSameComponents(stack, soil.get(0))),
                    "sifting soul soil (fine: " + fine + ") finds one of them: " + soil);
        }
        ObjectArrayList<ItemStack> sand = sure.apply(new ObjectArrayList<>(), context(helper, SifterBlockEntity.tableFor(new ItemStack(Items.SOUL_SAND)).identifier()));
        check(helper, sand.isEmpty(), "sifting soul sand finds none: " + sand);
        // and never by chance alone in a few rolls of the real thing, which still sifts as it did
        for (int i = 0; i < 20; i++) {
            SifterBlockEntity.sift(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)), new ItemStack(Items.SOUL_SOIL), false);
        }
        check(helper, SoulSoilFinds.find(helper.getLevel(), helper.getLevel().getRandom(), 0.0).isEmpty(), "no chance, no find");
        helper.succeed();
    }

    private static LootContext context(GameTestHelper helper, Identifier table) {
        LootParams params = new LootParams.Builder(helper.getLevel()).create(LootContextParamSets.EMPTY);
        return new LootContext.Builder(params).withQueriedLootTableId(table).create(Optional.empty());
    }
}
