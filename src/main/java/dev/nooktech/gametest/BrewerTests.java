package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.brewing.AutoBrewerMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecBlocks;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent;
import net.neoforged.neoforge.event.brewing.PotionBrewEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Auto Brewer as a brewing stand: its finished potions handed down - into a container, dropped into open space, or
 * waiting - and only those; dragon's breath's glass bottle handed down or drawn out below, never left in the ingredient's
 * way; the bottles the brewing recipes take; a brewing started over on another ingredient; NeoForge's
 * brewing events; a potion taken out counted as the player's brewing; its places used from the bottom up, a closed place
 * ending the chain and an open empty one waited for, each place refilled with the kind it remembers - from outside, or
 * by a shift-click in its screen.
 */
final class BrewerTests {
    static void register() {
        test("a_brewers_dragons_breath_leaves_its_glass_bottle_below", 120, BrewerTests::dragonsBreath);
        test("a_brewer_brews_26_4s_freezing_from_an_ice_ball", 120, BrewerTests::freezing);
        test("a_brewers_leftover_glass_bottle_makes_way_for_the_next_batch", 200, BrewerTests::leftoverMakesWay);
        test("a_brewer_hands_its_finished_potions_down", 160, BrewerTests::handsDown);
        test("a_brewer_keeps_its_finished_potion_for_another_mods_pipe_that_draws_it", 300, BrewerTests::pipeDraws);
        test("a_brewer_takes_what_brewing_takes_and_starts_over_on_another_ingredient", BrewerTests::takesAndSwaps);
        test("a_brewer_fires_the_brewing_events_and_a_potion_taken_counts_as_brewed", BrewerTests::events);
        test("a_brewer_keeps_its_share_of_a_brew_when_its_power_is_changed", BrewerTests::powerChanged);
        test("a_brewer_brews_a_whole_chain_and_hands_down_only_the_finished_potions", 300, BrewerTests::nightVisionChain);
        test("a_brewers_closed_place_ends_the_chain_and_an_open_empty_one_is_waited_for", 300, BrewerTests::closedPlaces);
        test("a_brewer_refilled_by_hand_keeps_each_place_for_its_kind", BrewerTests::refilledByHand);
        test("a_brewer_fills_empty_glass_bottles_from_its_water_tank_and_brews_them", 200, BrewerTests::fillsBottles);
        test("a_brewers_empty_glass_bottles_wait_for_water_and_are_never_drawn_out_below", 600, BrewerTests::glassWaits);
        test("a_brewer_does_not_hand_down_a_bottle_swapped_in_mid_batch", 300, BrewerTests::swappedMidBatch);
        test("a_brewer_brews_water_bottles_put_in_with_its_tank_empty", 200, BrewerTests::noTankNeeded);
        test("a_brewer_tells_clients_the_colour_of_each_bottles_brew", BrewerTests::bottleColours);
        test("a_brewer_shows_each_places_brew_behind_its_front_glass", BrewerTests::frontBottles);
    }

    /**
     * Each bottle on its lid is tinted the colour of what is in that place (AutoBrewerTint), as its block entity tells
     * clients: a water bottle water's blue, a potion its own colour, an empty glass bottle the glass - not rose, blue and
     * green whatever is in them.
     */
    static void bottleColours(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        ItemStack nightVision = PotionContents.createItemStack(Items.POTION, Potions.NIGHT_VISION);
        brewer.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        brewer.setItem(1, nightVision);
        brewer.setItem(2, new ItemStack(Items.GLASS_BOTTLE));
        AutoBrewerBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), brewer);
        int vision = nightVision.get(DataComponents.POTION_CONTENTS).getColor() | 0xFF000000;
        check(helper, brewer.bottleColour(0) == 0xFF385DC6, "a water bottle is water's blue: " + Integer.toHexString(brewer.bottleColour(0)));
        check(helper, brewer.bottleColour(1) == vision, "Night Vision its own colour: " + Integer.toHexString(brewer.bottleColour(1)));
        check(helper, brewer.bottleColour(2) == AutoBrewerBlockEntity.GLASS_COLOUR, "an empty glass bottle the glass");
        CompoundTag update = brewer.getUpdateTag(helper.getLevel().registryAccess());
        AutoBrewerBlockEntity seen = new AutoBrewerBlockEntity(brewer.getBlockPos(), brewer.getBlockState());
        ProblemReporter.Collector problems = new ProblemReporter.Collector();
        seen.handleUpdateTag(TagValueInput.create(problems, helper.getLevel().registryAccess(), update));
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            check(helper, seen.bottleColour(i) == brewer.bottleColour(i), "a client is told place " + i + "'s colour: " + update);
        }
        helper.succeed();
    }

    /**
     * Behind its front's glass a bottle a place, each showing that place's brew (tint index i, as the bottle on its lid):
     * an overlay over its body that comes with the bottle in that place (its model auto_brewer_bottle_i), so an empty
     * place shows empty glass - place 2 (the west bottle nearer the front) at the left, 1 (the one behind it) beside it,
     * 0 at the right, as the lid shows them from the front (1 leftmost showed the two west bottles mirrored). Not fixed
     * colours in the front's own texture (rose, blue and green whatever stood where), and its item tints the front's
     * three as it does the lid's.
     */
    static void frontBottles(GameTestHelper helper) {
        int[] left = {10, 7, 4};
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            JsonObject model = DataTests.read("/assets/" + NookTech.MODID + "/models/block/auto_brewer_bottle_" + i + ".json");
            check(helper, model != null, "auto_brewer_bottle_" + i + " is there");
            boolean front = false;
            for (JsonElement e : model.getAsJsonArray("elements")) {
                JsonObject element = e.getAsJsonObject();
                JsonObject south = element.getAsJsonObject("faces").getAsJsonObject("south");
                JsonArray from = element.getAsJsonArray("from");
                JsonArray to = element.getAsJsonArray("to");
                front |= south != null && south.has("tintindex") && south.get("tintindex").getAsInt() == i
                        && from.get(2).getAsDouble() == 15.05 && to.get(2).getAsDouble() == 15.05
                        && from.get(0).getAsDouble() == left[i] && to.get(0).getAsDouble() == left[i] + 2
                        && model.getAsJsonObject("textures").get(south.get("texture").getAsString().substring(1)).getAsString()
                        .equals(NookTech.MODID + ":block/auto_brewer_bottles");
            }
            check(helper, front, "place " + i + "'s bottle draws its brew over the front's bottle at column " + left[i] + ", tinted as the place (tint index " + i + ")");
        }
        JsonObject cabinet = DataTests.read("/assets/" + NookTech.MODID + "/models/block/auto_brewer.json");
        for (JsonElement e : cabinet.getAsJsonArray("elements")) {
            for (var face : e.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                check(helper, !face.getValue().getAsJsonObject().has("tintindex"), "the cabinet itself tints nothing: its front's brews come with the bottles");
            }
        }
        JsonObject item = DataTests.read("/assets/" + NookTech.MODID + "/items/auto_brewer.json");
        check(helper, item.getAsJsonObject("model").getAsJsonArray("tints").size() == AutoBrewerBlockEntity.BOTTLES,
                "its item tints each of its places, on the lid and behind the glass alike");
        helper.succeed();
    }

    private static AutoBrewerBlockEntity brewer(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.AUTO_BREWER.get());
        AutoBrewerBlockEntity brewer = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
        brewer.energy().set((int) brewer.energy().getCapacityAsLong());
        brewer.setPowerStep(4); // x16: the stand's twenty seconds in a second and a quarter
        return brewer;
    }

    /** Closes the places of {@code brewer} from {@code place} (0 the bottom) to the top: its chain ends under them. */
    static void closeFrom(AutoBrewerBlockEntity brewer, int place) {
        for (int p = place; p < AutoBrewerBlockEntity.INGREDIENTS; p++) {
            if (!brewer.closed(p)) {
                brewer.toggleClosed(p);
            }
        }
    }

    private static ItemStack splash() {
        return PotionContents.createItemStack(Items.SPLASH_POTION, Potions.WATER);
    }

    /**
     * Two dragon's breath over three splash potions above a chest: the potions turn lingering and go into the chest (the
     * breath left does nothing more to them), with the glass bottle the used breath leaves, the other breath staying for
     * the next. One breath over open air: its potion drops below, its bottle waits in the ingredient's place, and a
     * hopper below draws it out (from above it does not) - the breath itself is never drawn out below.
     */
    static void dragonsBreath(GameTestHelper helper) {
        BlockPos chested = new BlockPos(1, 2, 1);
        helper.setBlock(chested.below(), Blocks.CHEST);
        AutoBrewerBlockEntity a = brewer(helper, chested);
        for (int b = 0; b < AutoBrewerBlockEntity.BOTTLES; b++) {
            a.setItem(b, splash());
        }
        a.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.DRAGON_BREATH, 2));
        closeFrom(a, 1);
        BlockPos alone = new BlockPos(5, 2, 1);
        AutoBrewerBlockEntity b = brewer(helper, alone);
        b.setItem(0, splash());
        b.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.DRAGON_BREATH));
        closeFrom(b, 1);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(chested.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, Items.LINGERING_POTION) == 3, "the splash potions turn lingering and go into the chest");
            check(helper, TecGameTests.countIn(chest, Items.GLASS_BOTTLE) == 1, "the used breath's glass bottle goes into the chest below");
            check(helper, a.getItem(AutoBrewerBlockEntity.INGREDIENT).is(Items.DRAGON_BREATH)
                    && a.getItem(AutoBrewerBlockEntity.INGREDIENT).getCount() == 1, "the other breath stays for the next");
            check(helper, b.getItem(0).isEmpty() && b.getItem(AutoBrewerBlockEntity.INGREDIENT).is(Items.GLASS_BOTTLE),
                    "over open air, the potion goes and the bottle waits in the ingredient's place");
            double top = helper.absolutePos(alone).getY();
            check(helper, helper.getEntities(EntityTypes.ITEM).stream().allMatch(item -> item.getY() < top && item.getItem().is(Items.LINGERING_POTION)),
                    "the potion drops below it, nothing is spilled on top");
            ServerLevel level = helper.getLevel();
            var below = level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(alone), Direction.DOWN);
            var above = level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(alone), Direction.UP);
            var breath = level.getCapability(Capabilities.Item.BLOCK, helper.absolutePos(chested), Direction.DOWN);
            try (Transaction transaction = Transaction.openRoot()) {
                check(helper, above.extract(0, ItemResource.of(Items.GLASS_BOTTLE), 1, transaction) == 0, "from above the bottle stays");
                check(helper, below.extract(AutoBrewerBlockEntity.INGREDIENT, ItemResource.of(Items.GLASS_BOTTLE), 1, transaction) == 1,
                        "a hopper below draws it out");
                check(helper, breath.extract(AutoBrewerBlockEntity.INGREDIENT, ItemResource.of(Items.DRAGON_BREATH), 1, transaction) == 0,
                        "but not the breath itself");
            }
        });
    }

    /**
     * 26.4's Potion of Freezing, an awkward potion and an ice ball as the brewing stand makes it, made by the brewer too
     * (the 26.4 review, 2026-12-09: it brews from the game's brewing recipes, so the new one comes with them). Looked up by
     * id, so on 26.3, which has neither, it passes at once.
     */
    static void freezing(GameTestHelper helper) {
        var iceBall = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace("ice_ball"));
        var freezing = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.POTION)
                .get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.POTION, Identifier.withDefaultNamespace("freezing")));
        if (iceBall.isEmpty() || freezing.isEmpty()) {
            helper.succeed();
            return;
        }
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        for (int b = 0; b < AutoBrewerBlockEntity.BOTTLES; b++) {
            brewer.setItem(b, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(iceBall.get()));
        closeFrom(brewer, 1);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            int frozen = 0;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                PotionContents contents = chest.getItem(slot).get(DataComponents.POTION_CONTENTS);
                if (chest.getItem(slot).is(Items.POTION) && contents != null && contents.is(freezing.get())) {
                    frozen += chest.getItem(slot).getCount();
                }
            }
            check(helper, frozen == AutoBrewerBlockEntity.BOTTLES, "three Potions of Freezing in the chest below: " + frozen);
        });
    }

    /**
     * Dragon's breath used up over open air leaves its glass bottle in its place; once bottles are in for the next batch
     * it goes out of the machine, and the place takes dragon's breath again from a hopper - left there, the next batch
     * passed the place by and brewed no lingering potions.
     */
    static void leftoverMakesWay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 1);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        brewer.setItem(0, splash());
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.DRAGON_BREATH));
        closeFrom(brewer, 1);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, brewer.getItem(0).isEmpty() && brewer.getItem(AutoBrewerBlockEntity.INGREDIENT).is(Items.GLASS_BOTTLE),
                        "the first batch done, its bottle left in the place"))
                .thenExecute(() -> brewer.setItem(1, splash()))
                .thenWaitUntil(() -> check(helper, brewer.getItem(AutoBrewerBlockEntity.INGREDIENT).isEmpty(), "the next batch's bottles in, the place is cleared"))
                .thenExecute(() -> check(helper, brewer.canPlaceItemThroughFace(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.DRAGON_BREATH), Direction.UP),
                        "and takes dragon's breath again from above"))
                .thenExecute(() -> check(helper, helper.getEntities(EntityTypes.ITEM).stream().anyMatch(item -> item.getItem().is(Items.GLASS_BOTTLE)),
                        "the glass bottle put out of the machine, not lost"))
                .thenSucceed();
    }

    /**
     * Over open air, with another mod's pipe on it that draws (machine.ForeignOutlets, as OutletTests): the potion it
     * finished is not dropped below but waits in its place, and the pipe has it. The water bottle it had not brewed yet
     * was never the pipe's to take.
     */
    static void pipeDraws(GameTestHelper helper) {
        BlockPos open = new BlockPos(3, 4, 3);
        AutoBrewerBlockEntity brewer = brewer(helper, open);
        brewer.setItem(0, water());
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        closeFrom(brewer, 1);
        OutletTests.Pipe pipe = new OutletTests.Pipe(helper, open, Direction.EAST);
        OutletTests.every(helper, 10, () -> pipe.draw(1));
        helper.succeedWhen(() -> {
            check(helper, pipe.got(Items.POTION) == 1 && brewer.getItem(0).isEmpty(), "the pipe has the potion: " + pipe.got(Items.POTION)
                    + ", " + brewer.getItem(0) + " in its place");
            check(helper, OutletTests.lying(helper, open, Items.POTION) == 0, "none dropped: " + OutletTests.lying(helper, open, Items.POTION));
        });
    }

    /**
     * Finished potions go down: three water bottles and two nether wart over a chest give three awkward potions into it
     * (the wart left does nothing to them), and three more bottles after them three more - set after set from one stack -
     * with a player near it earning Brewing Up; one over open air drops it below; one over stone drops it out on top, as
     * Nookworks' machines do. A bottle put in and never brewed (water with no ingredient, an awkward potion under wart)
     * is not finished and stays.
     */
    static void handsDown(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos chested = new BlockPos(1, 2, 1);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(chested)));
        helper.setBlock(chested.below(), Blocks.CHEST);
        AutoBrewerBlockEntity a = brewer(helper, chested);
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            a.setItem(i, water());
        }
        a.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 2));
        closeFrom(a, 1);
        BlockPos open = new BlockPos(4, 2, 1);
        AutoBrewerBlockEntity b = brewer(helper, open);
        b.setItem(0, water());
        b.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        closeFrom(b, 1);
        BlockPos stone = new BlockPos(4, 2, 4);
        helper.setBlock(stone.below(), Blocks.STONE);
        AutoBrewerBlockEntity c = brewer(helper, stone);
        c.setItem(0, water());
        c.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        closeFrom(c, 1);
        BlockPos unbrewed = new BlockPos(1, 2, 4);
        helper.setBlock(unbrewed.below(), Blocks.CHEST);
        AutoBrewerBlockEntity d = brewer(helper, unbrewed);
        d.setItem(0, water());
        d.setItem(1, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
        closeFrom(d, 1);
        boolean[] refilled = {false};
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(chested.below(), ChestBlockEntity.class);
            if (!refilled[0]) {
                check(helper, TecGameTests.countIn(chest, Items.POTION) == 3, "three awkward potions go into the chest: " + a.machineStatus());
                check(helper, TecGameTests.earned(helper, player, TecTriggers.POTION_BREWED), "a player near it earns Brewing Up");
                for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
                    a.setItem(i, water());
                }
                a.energy().set((int) a.energy().getCapacityAsLong()); // a brew at x16 takes most of its store
                refilled[0] = true;
                check(helper, false, "three more bottles in");
            }
            check(helper, TecGameTests.countIn(chest, Items.POTION) == 6 && a.getItem(AutoBrewerBlockEntity.INGREDIENT).isEmpty(),
                    "three more after them from the same stack: " + TecGameTests.countIn(chest, Items.POTION));
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                PotionContents contents = chest.getItem(slot).get(DataComponents.POTION_CONTENTS);
                check(helper, chest.getItem(slot).isEmpty() || contents != null && contents.is(Potions.AWKWARD), "awkward potions: " + chest.getItem(slot));
            }
            check(helper, b.getItem(0).isEmpty() && helper.getEntities(EntityTypes.ITEM).stream()
                    .anyMatch(item -> item.getY() < helper.absolutePos(open).getY() && item.getItem().is(Items.POTION)), "over open air it drops below");
            check(helper, c.getItem(0).isEmpty() && TecGameTests.lying(helper, stone, Items.POTION, true) == 1,
                    "over stone it drops it out on top, as Nookworks' machines do: " + c.getItem(0));
            ChestBlockEntity under = helper.getBlockEntity(unbrewed.below(), ChestBlockEntity.class);
            check(helper, d.getItem(0).is(Items.POTION) && d.getItem(1).is(Items.POTION) && under.isEmpty(), "bottles never brewed stay");
        });
    }

    private static ItemStack water() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    /**
     * Its bottle places take what brewing starts from (a glass bottle and the potions, #minecraft:brewing_potion_inputs),
     * not a bucket; a different ingredient clicked in over the one brewing starts it over, more of the same does not.
     */
    static void takesAndSwaps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        brewer.setPowerStep(0);
        for (ItemStack bottle : new ItemStack[] {new ItemStack(Items.GLASS_BOTTLE), splash(), PotionContents.createItemStack(Items.POTION, Potions.WATER)}) {
            check(helper, brewer.canPlaceItem(0, bottle), "a bottle place takes " + bottle);
        }
        check(helper, !brewer.canPlaceItem(0, new ItemStack(Items.WATER_BUCKET)), "not a bucket of water");
        brewer.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        BlockPos at = helper.absolutePos(pos);
        for (int t = 0; t < 10; t++) {
            AutoBrewerBlockEntity.serverTick(helper.getLevel(), at, helper.getBlockState(pos), brewer);
        }
        check(helper, brewer.guiProgress() == 10, "ten ticks into the brewing: " + brewer.guiProgress());
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 2));
        check(helper, brewer.guiProgress() == 10, "more of the same ingredient goes on brewing");
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.REDSTONE));
        check(helper, brewer.guiProgress() == 0, "another ingredient starts it over, as at a stand");
        helper.succeed();
    }

    /**
     * A brewing goes through NeoForge's events as at a stand: a mod cancelling it may brew its own way (here a healing
     * potion) and the ingredient is not used; done, it is told. A potion shift-clicked out of its screen counts as the
     * player's brewing: NeoForge's event and vanilla's Local Brewery.
     */
    static void events(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        brewer.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        // glowstone: an ingredient no other test brews with, so the stand-in mod below touches this brewer only
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.GLOWSTONE_DUST));
        int[] brewed = {0};
        Consumer<PotionBrewEvent.Pre> ownWay = event -> {
            if (event.getLength() > AutoBrewerBlockEntity.INGREDIENT && event.getItem(AutoBrewerBlockEntity.INGREDIENT).is(Items.GLOWSTONE_DUST)) {
                event.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.HEALING));
                event.setCanceled(true);
            }
        };
        Consumer<PotionBrewEvent.Post> told = event -> {
            if (event.getItem(0).get(DataComponents.POTION_CONTENTS) instanceof PotionContents contents && contents.is(Potions.HEALING)) {
                brewed[0]++;
            }
        };
        NeoForge.EVENT_BUS.addListener(PotionBrewEvent.Pre.class, ownWay);
        NeoForge.EVENT_BUS.addListener(PotionBrewEvent.Post.class, told);
        BlockPos at = helper.absolutePos(pos);
        try {
            for (int t = 0; t <= brewer.ticksPerBrew(); t++) {
                AutoBrewerBlockEntity.serverTick(helper.getLevel(), at, helper.getBlockState(pos), brewer);
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(ownWay);
            NeoForge.EVENT_BUS.unregister(told);
        }
        PotionContents contents = brewer.getItem(0).get(DataComponents.POTION_CONTENTS);
        check(helper, contents != null && contents.is(Potions.HEALING), "the mod brewed its own way: " + brewer.getItem(0));
        check(helper, brewer.getItem(AutoBrewerBlockEntity.INGREDIENT).is(Items.GLOWSTONE_DUST), "and the ingredient was not used");
        check(helper, brewed[0] == 1, "the brewing was told once: " + brewed[0]);

        ServerPlayer player = TecGameTests.serverPlayer(helper);
        int[] taken = {0};
        Consumer<PlayerBrewedPotionEvent> takes = event -> {
            if (event.getEntity() == player) {
                taken[0]++;
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayerBrewedPotionEvent.class, takes);
        try {
            TecMachineMenu menu = new TecMachineMenu(0, player.getInventory(), TecLayout.AUTO_BREWER, brewer, TecMachineMenu.data(brewer), brewer);
            menu.quickMoveStack(player, 0);
        } finally {
            NeoForge.EVENT_BUS.unregister(takes);
        }
        check(helper, brewer.getItem(0).isEmpty() && player.getInventory().contains(PotionContents.createItemStack(Items.POTION, Potions.HEALING)),
                "the potion is shift-clicked out");
        check(helper, taken[0] == 1, "and counts as the player's brewing: " + taken[0]);
        AdvancementHolder brewery = helper.getLevel().getServer().getAdvancements().get(Identifier.withDefaultNamespace("nether/brew_potion"));
        check(helper, brewery != null && player.getAdvancements().getOrStartProgress(brewery).isDone(), "it earns Local Brewery");
        helper.succeed();
    }

    /**
     * A brewing under way keeps the share of its way it had when the power setting is changed: 24 of x1's 400 ticks are
     * one of x16's 25 (counted on as they were, the next tick brewed - a brew for a seventh of its power), and 24 of x16's
     * 25 are 384 of x1's 400 (not 24 of them: back near its start).
     */
    static void powerChanged(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        brewer.setPowerStep(0);
        brewer.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 4));
        BlockPos at = helper.absolutePos(pos);
        for (int t = 0; t < 24; t++) {
            AutoBrewerBlockEntity.serverTick(helper.getLevel(), at, helper.getBlockState(pos), brewer);
        }
        int slow = brewer.ticksPerBrew();
        check(helper, brewer.guiProgress() == 24, "24 ticks into the brewing at x1: " + brewer.guiProgress());
        brewer.setPowerStep(4);
        int fast = brewer.ticksPerBrew();
        check(helper, brewer.guiProgress() == 24 * fast / slow, "at x16 it is as far on as it was, " + 24 * fast / slow + " of " + fast
                + " ticks, not " + brewer.guiProgress());
        AutoBrewerBlockEntity.serverTick(helper.getLevel(), at, helper.getBlockState(pos), brewer);
        PotionContents contents = brewer.getItem(0).get(DataComponents.POTION_CONTENTS);
        check(helper, contents != null && contents.is(Potions.WATER), "a tick on, the brew is not done yet: " + brewer.getItem(0));
        for (int t = 0; t < fast && brewer.guiProgress() < fast - 1; t++) {
            AutoBrewerBlockEntity.serverTick(helper.getLevel(), at, helper.getBlockState(pos), brewer);
        }
        check(helper, brewer.guiProgress() == fast - 1, "a tick from done at x16: " + brewer.guiProgress());
        brewer.setPowerStep(0);
        check(helper, brewer.guiProgress() == (fast - 1) * slow / fast, "all but done at x16, it is all but done at x1: "
                + brewer.guiProgress() + " of " + slow);
        helper.succeed();
    }

    /**
     * The user's chain (2026-10-26, from the bottom up 2026-10-28): nether wart in place 1, a golden carrot in 2 and
     * redstone in 3, place 4 closed, over three water bottles give three Night Vision 8:00 into the chest below, one of
     * each ingredient used - and nothing goes down before the last brewing (an awkward or a short potion in the chest
     * would show it). Three brewings in one batch: a player near it earns the quest book's three-step brew.
     */
    static void nightVisionChain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        ServerPlayer player = ProgressTests.near(helper, pos);
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, water());
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 2));
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + 1, new ItemStack(Items.GOLDEN_CARROT, 2));
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + 2, new ItemStack(Items.REDSTONE, 2));
        closeFrom(brewer, 3);
        helper.onEachTick(() -> {
            brewer.energy().set((int) brewer.energy().getCapacityAsLong()); // three brews at x16 take more than its store
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                PotionContents contents = chest.getItem(slot).get(DataComponents.POTION_CONTENTS);
                if (!chest.getItem(slot).isEmpty() && (contents == null || !contents.is(Potions.LONG_NIGHT_VISION))) {
                    helper.fail("only finished potions should go down, not " + chest.getItem(slot));
                }
            }
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, Items.POTION) == 3, "three Night Vision 8:00 into the chest: " + brewer.machineStatus());
            for (int place = 0; place < 3; place++) {
                check(helper, brewer.getItem(AutoBrewerBlockEntity.INGREDIENT + place).getCount() == 1, "one of each ingredient used");
            }
            check(helper, !brewer.brewing(), "and the next batch waits at the foot of the column");
            check(helper, TecGameTests.earned(helper, player, TecTriggers.BREWED_THREE), "three steps brewed, earned by the player near it");
        });
    }

    /**
     * The places, from the bottom up: a place holding something is not closed; a closed place takes nothing (by hand or
     * hopper) and forgets its kind. A place that held a golden carrot remembers it when emptied: from outside it takes
     * only carrots, and a kind another place holds goes into no unknown place. Nether wart in place 1 over water bottles,
     * place 2 empty (remembering the carrot), places 3 and 4 closed: the chain waits at place 2 rather than finishing
     * short - nothing goes down, the bottles stay awkward - and a carrot put in brews on to Night Vision, handed down as
     * place 3 is closed. A brewer with every place open and only wart waits at its empty place 2 too. Kept through a save.
     */
    static void closedPlaces(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        int second = AutoBrewerBlockEntity.INGREDIENT + 1;
        brewer.setItem(second, new ItemStack(Items.GOLDEN_CARROT));
        check(helper, !brewer.toggleClosed(1) && !brewer.closed(1), "a place holding something is not closed");
        AutoBrewerBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), brewer);
        brewer.setItem(second, ItemStack.EMPTY);
        check(helper, brewer.rememberedKind(1).is(Items.GOLDEN_CARROT), "emptied, the place remembers the carrot");
        check(helper, brewer.canPlaceItemThroughFace(second, new ItemStack(Items.GOLDEN_CARROT), Direction.UP), "it takes its kind from outside");
        check(helper, !brewer.canPlaceItemThroughFace(second, new ItemStack(Items.GLOWSTONE_DUST), Direction.UP), "and nothing else");
        check(helper, brewer.canPlaceItem(second, new ItemStack(Items.GLOWSTONE_DUST)), "though a hand may put anything in");
        check(helper, brewer.canPlaceItemThroughFace(second + 1, new ItemStack(Items.GLOWSTONE_DUST), Direction.UP),
                "an open place that knows no kind takes a new one");
        check(helper, !brewer.canPlaceItemThroughFace(second + 1, new ItemStack(Items.GOLDEN_CARROT), Direction.UP),
                "but not one another place remembers");
        check(helper, brewer.toggleClosed(2) && brewer.toggleClosed(3) && brewer.closed(2) && brewer.closed(3), "places 3 and 4 close");
        check(helper, !brewer.canPlaceItem(second + 1, new ItemStack(Items.REDSTONE))
                && !brewer.canPlaceItemThroughFace(second + 1, new ItemStack(Items.GLOWSTONE_DUST), Direction.UP), "a closed place takes nothing");
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, water());
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        BlockPos allOpen = new BlockPos(4, 2, 1);
        helper.setBlock(allOpen.below(), Blocks.CHEST);
        AutoBrewerBlockEntity open = brewer(helper, allOpen);
        open.setItem(0, water());
        open.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        helper.onEachTick(() -> {
            AutoBrewerBlockEntity now = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
            now.energy().set((int) now.energy().getCapacityAsLong());
        });
        helper.runAfterDelay(80, () -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, chest.isEmpty() && brewer.brewing(), "the chain waits at the open place 2, nothing handed down");
            PotionContents contents = brewer.getItem(0).get(DataComponents.POTION_CONTENTS);
            check(helper, contents != null && contents.is(Potions.AWKWARD), "the bottles stay awkward: " + brewer.getItem(0));
            check(helper, brewer.machineStatus() == TecStatus.NO_INGREDIENT && brewer.guiExtra() == 2,
                    "waiting for place 2's ingredient: " + brewer.machineStatus() + " at " + brewer.guiExtra());
            check(helper, !brewer.canPlaceItemThroughFace(1, water(), Direction.NORTH), "no bottle goes in mid-batch");
            ChestBlockEntity under = helper.getBlockEntity(allOpen.below(), ChestBlockEntity.class);
            check(helper, under.isEmpty() && open.brewing() && open.guiExtra() == 2, "every place open, the awkward potion waits at place 2");
            AutoBrewerBlockEntity loaded = SaveTests.reload(helper, pos, AutoBrewerBlockEntity.class);
            check(helper, loaded.rememberedKind(1).is(Items.GOLDEN_CARROT) && loaded.closed(2) && loaded.closed(3) && !loaded.closed(1)
                    && loaded.brewing(), "its places and its batch kept through a save");
            loaded.setItem(second, new ItemStack(Items.GOLDEN_CARROT));
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, Items.POTION) == 3, "three potions down once the carrot came");
            PotionContents contents = chest.getItem(0).get(DataComponents.POTION_CONTENTS);
            check(helper, contents != null && contents.is(Potions.NIGHT_VISION), "Night Vision: " + chest.getItem(0));
            AutoBrewerBlockEntity now = helper.getBlockEntity(pos, AutoBrewerBlockEntity.class);
            check(helper, now.rememberedKind(1).is(Items.GOLDEN_CARROT) && now.getItem(second).isEmpty() && !now.brewing(),
                    "the place still remembers its carrot, empty, and the next batch waits at the foot");
        });
    }

    /**
     * Its water tank: a water bucket poured in by hand (the empty given back) and water piped in fill it; empty glass
     * bottles in its bottle places are filled from it, a bottle's worth each, and brewed - three awkward potions into
     * the chest below from three glass bottles and nether wart. With too little water an empty bottle waits, saying so.
     */
    static void fillsBottles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        check(helper, brewer.pourFrom(player, net.minecraft.world.InteractionHand.MAIN_HAND) && brewer.water() == 1000,
                "a water bucket pours in: " + brewer.water());
        check(helper, player.getMainHandItem().is(Items.BUCKET), "the empty bucket given back");
        var pipe = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.NORTH);
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, pipe != null && pipe.insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER),
                    500, transaction) == 500, "water piped in goes into its tank");
            check(helper, pipe.extract(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER),
                    100, transaction) == 0, "and none is drawn out");
            check(helper, pipe.insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA),
                    100, transaction) == 0, "lava is not taken");
            transaction.commit();
        }
        check(helper, brewer.water() == 1500, "1,500 mB in: " + brewer.water());
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            check(helper, brewer.canPlaceItemThroughFace(i, new ItemStack(Items.GLASS_BOTTLE), Direction.NORTH), "an empty bottle goes in");
            brewer.setItem(i, new ItemStack(Items.GLASS_BOTTLE));
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        closeFrom(brewer, 1);
        BlockPos dry = new BlockPos(4, 2, 1);
        AutoBrewerBlockEntity empty = brewer(helper, dry);
        empty.setItem(0, new ItemStack(Items.GLASS_BOTTLE));
        empty.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        closeFrom(empty, 1);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, Items.POTION) == 3, "three potions into the chest: " + brewer.machineStatus());
            PotionContents contents = chest.getItem(0).get(DataComponents.POTION_CONTENTS);
            check(helper, contents != null && contents.is(Potions.AWKWARD), "awkward: " + chest.getItem(0));
            check(helper, brewer.water() == 1500 - 3 * AutoBrewerBlockEntity.BOTTLE_WATER, "a bottle's worth each: " + brewer.water());
            check(helper, empty.getItem(0).is(Items.GLASS_BOTTLE) && empty.machineStatus() == dev.nooktech.machine.TecStatus.LOW_WATER,
                    "with no water the empty bottle waits, saying so: " + empty.machineStatus());
        });
    }

    /**
     * An empty glass bottle waits in its bottle place for water, never drawn out below: no recipe brews the glass itself,
     * so a hopper under it took one as a bottle no batch would brew, before the tank had filled it (the trial Wither line
     * of 2026-12-10 threw four to twelve a Wither). Three over a hopper with its tank dry stay there, saying so; then a
     * hopper at its side feeds five more as water comes in, and all eight go down brewed - awkward, no glass among them.
     */
    static void glassWaits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 3, 1);
        helper.setBlock(pos.below(2), Blocks.CHEST);
        helper.setBlock(pos.below(), Blocks.HOPPER); // facing down, into the chest
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, new ItemStack(Items.GLASS_BOTTLE));
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 16));
        closeFrom(brewer, 1);
        check(helper, !brewer.canTakeItemThroughFace(0, new ItemStack(Items.GLASS_BOTTLE), Direction.DOWN), "an empty glass bottle is not let out below");
        var hopper = helper.getBlockEntity(pos.below(), net.minecraft.world.level.block.entity.HopperBlockEntity.class);
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(2), ChestBlockEntity.class);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
                        check(helper, brewer.getItem(i).is(Items.GLASS_BOTTLE), "with its tank dry, bottle " + i + " waits in its place: " + brewer.getItem(i));
                    }
                    check(helper, hopper.isEmpty() && chest.isEmpty(), "and none went down");
                    check(helper, brewer.machineStatus() == TecStatus.LOW_WATER, "saying it wants water: " + brewer.machineStatus());
                    BlockPos side = pos.east();
                    helper.setBlock(side, Blocks.HOPPER.defaultBlockState().setValue(net.minecraft.world.level.block.HopperBlock.FACING, Direction.WEST));
                    helper.getBlockEntity(side, net.minecraft.world.level.block.entity.HopperBlockEntity.class)
                            .setItem(0, new ItemStack(Items.GLASS_BOTTLE, 5));
                })
                .thenExecuteFor(400, () -> {
                    // water a little at a time, as a pump's: the bottles come in while the tank is low as well as full
                    var pipe = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.NORTH);
                    check(helper, pipe != null, "its tank takes water piped in");
                    try (Transaction transaction = Transaction.openRoot()) {
                        pipe.insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), 25, transaction);
                        transaction.commit();
                    }
                    brewer.energy().set((int) brewer.energy().getCapacityAsLong()); // a brew at x16 takes most of its store
                })
                .thenWaitUntil(() -> {
                    check(helper, TecGameTests.countIn(hopper, Items.GLASS_BOTTLE) + TecGameTests.countIn(chest, Items.GLASS_BOTTLE) == 0,
                            "no empty glass bottle went down");
                    check(helper, TecGameTests.countIn(chest, Items.POTION) == 8, "all eight brewed into the chest: "
                            + TecGameTests.countIn(chest, Items.POTION) + ", " + brewer.machineStatus());
                    for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                        PotionContents contents = chest.getItem(slot).get(DataComponents.POTION_CONTENTS);
                        check(helper, chest.getItem(slot).isEmpty() || contents != null && contents.is(Potions.AWKWARD), "awkward: " + chest.getItem(slot));
                    }
                })
                .thenSucceed();
    }

    /**
     * Wart in place 1, a golden carrot in place 2, the rest closed, over three water bottles: once the wart has brewed
     * them awkward, the first is swapped for a water bottle by hand. The carrot does nothing to water, so that bottle was
     * not brewed in the batch: two Night Vision go down, the water bottle stays.
     */
    static void swappedMidBatch(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, water());
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + 1, new ItemStack(Items.GOLDEN_CARROT));
        closeFrom(brewer, 2);
        boolean[] swapped = {false};
        helper.onEachTick(() -> {
            brewer.energy().set((int) brewer.energy().getCapacityAsLong());
            PotionContents first = brewer.getItem(0).get(DataComponents.POTION_CONTENTS);
            if (!swapped[0] && brewer.brewing() && first != null && first.is(Potions.AWKWARD)) {
                brewer.setItem(0, water());
                swapped[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, swapped[0] && TecGameTests.countIn(chest, Items.POTION) == 2, "two potions down: " + TecGameTests.countIn(chest, Items.POTION));
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                PotionContents contents = chest.getItem(slot).get(DataComponents.POTION_CONTENTS);
                check(helper, chest.getItem(slot).isEmpty() || contents != null && contents.is(Potions.NIGHT_VISION), "Night Vision only: " + chest.getItem(slot));
            }
            PotionContents left = brewer.getItem(0).get(DataComponents.POTION_CONTENTS);
            check(helper, left != null && left.is(Potions.WATER) && !brewer.brewing(), "the water bottle swapped in stays: " + brewer.getItem(0));
        });
    }

    /** Water bottles put in brew as they are, its tank empty and untouched. */
    static void noTankNeeded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, water());
        }
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART));
        closeFrom(brewer, 1);
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
            check(helper, TecGameTests.countIn(chest, Items.POTION) == 3 && brewer.water() == 0, "three awkward potions, no tank needed");
        });
    }

    /**
     * Refilled by hand, a chain keeps its order (the 2026-10-31 review: a shift-click or a click put each ingredient into
     * the first open place, so redstone refilled first took the wart's place). Nether wart, a golden carrot and redstone
     * brewed dry, their places remembering them: shift-clicked back in - redstone first - each goes into its own place,
     * while wart clicked on the brewer opens its screen, nothing going in by a click (the click rules, 2026-11-05). More
     * wart shift-clicked onto a place of 60 tops it up to 64 and stops there, the rest left in the inventory, and wart
     * clicked on the full place opens the screen too. A new kind goes into
     * the open place that knows none; glowstone, with every place keeping another kind, goes nowhere (a click with it
     * opens the screen), though a hand may still carry it onto an open place. The chain brews Night Vision 8:00 again.
     */
    static void refilledByHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 2, 1);
        helper.setBlock(pos.below(), Blocks.CHEST);
        AutoBrewerBlockEntity brewer = brewer(helper, pos);
        Item[] chain = {Items.NETHER_WART, Items.GOLDEN_CARROT, Items.REDSTONE};
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, water());
        }
        for (int place = 0; place < chain.length; place++) {
            brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + place, new ItemStack(chain[place]));
        }
        closeFrom(brewer, chain.length);
        brewInto(helper, pos, brewer, 3);
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
        check(helper, longNightVision(chest) == 3, "the chain brews three Night Vision 8:00: " + brewer.machineStatus());
        for (int place = 0; place < chain.length; place++) {
            check(helper, brewer.getItem(AutoBrewerBlockEntity.INGREDIENT + place).isEmpty() && brewer.rememberedKind(place).is(chain[place]),
                    "brewed dry, place " + (place + 1) + " remembers its " + chain[place]);
        }

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        AutoBrewerMenu menu = AutoBrewerMenu.server(0, player.getInventory(), brewer);
        for (int place = chain.length - 1; place >= 0; place--) {
            ItemStack left = shiftClick(menu, player, new ItemStack(chain[place], 8));
            check(helper, left.isEmpty() && holds(brewer, place, chain[place], 8),
                    "shift-clicked, " + chain[place] + " goes back into place " + (place + 1) + ": " + places(brewer));
        }

        for (int place = 0; place < chain.length; place++) {
            brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + place, ItemStack.EMPTY);
        }
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        ItemStack clicked = new ItemStack(chain[0], 8);
        InteractionResult opens = helper.getBlockState(pos).useItemOn(clicked, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, opens == InteractionResult.TRY_WITH_EMPTY_HAND && clicked.getCount() == 8 && brewer.getItem(AutoBrewerBlockEntity.INGREDIENT).isEmpty(),
                "clicked on the brewer, wart opens its screen, going in only there (the click rules, 2026-11-05): " + opens);
        for (int place = chain.length - 1; place >= 0; place--) {
            shiftClick(menu, player, new ItemStack(chain[place], 8));
        }

        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 60));
        ItemStack wart = shiftClick(menu, player, new ItemStack(Items.NETHER_WART, 64));
        check(helper, wart.getCount() == 60 && holds(brewer, 0, Items.NETHER_WART, 64)
                && holds(brewer, 1, Items.GOLDEN_CARROT, 8) && holds(brewer, 2, Items.REDSTONE, 8),
                "64 wart shift-clicked onto 60: four go in and the rest stay, " + wart + " left, " + places(brewer));
        ItemStack more = new ItemStack(Items.NETHER_WART, 5);
        InteractionResult full = helper.getBlockState(pos).useItemOn(more, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, !full.consumesAction() && more.getCount() == 5, "wart clicked on its full place opens the screen: " + full);

        brewer.toggleClosed(3);
        ItemStack sugar = shiftClick(menu, player, new ItemStack(Items.SUGAR, 4));
        check(helper, sugar.isEmpty() && holds(brewer, 3, Items.SUGAR, 4), "a new kind goes into the open place that knows none: " + places(brewer));
        AutoBrewerBlockEntity.serverTick(helper.getLevel(), at, helper.getBlockState(pos), brewer);
        brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + 3, ItemStack.EMPTY);
        check(helper, brewer.rememberedKind(3).is(Items.SUGAR), "and is remembered there");
        ItemStack glowstone = shiftClick(menu, player, new ItemStack(Items.GLOWSTONE_DUST, 4));
        check(helper, glowstone.getCount() == 4 && brewer.getItem(AutoBrewerBlockEntity.INGREDIENT + 3).isEmpty(),
                "glowstone, every place keeping another kind, is shift-clicked nowhere: " + places(brewer));
        ItemStack glowstoneHand = new ItemStack(Items.GLOWSTONE_DUST, 4);
        opens = helper.getBlockState(pos).useItemOn(glowstoneHand, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, !opens.consumesAction() && glowstoneHand.getCount() == 4, "and clicked on the brewer it opens the screen: " + opens);
        check(helper, brewer.canPlaceItem(AutoBrewerBlockEntity.INGREDIENT + 3, glowstoneHand), "though a hand may carry it onto an open place");

        brewer.toggleClosed(3);
        for (int i = 0; i < AutoBrewerBlockEntity.BOTTLES; i++) {
            brewer.setItem(i, water());
        }
        brewInto(helper, pos, brewer, 6);
        check(helper, longNightVision(chest) == 6, "refilled by hand, the chain brews Night Vision 8:00 again: " + brewer.machineStatus());
        helper.succeed();
    }

    /**
     * Ticks {@code brewer} on at once, its store kept full, until {@code potions} potions are in the chest under it: a
     * chain of three brewings at x16 takes under a hundred ticks, and 600 leave room for a slower machine tuning.
     */
    private static void brewInto(GameTestHelper helper, BlockPos pos, AutoBrewerBlockEntity brewer, int potions) {
        ChestBlockEntity chest = helper.getBlockEntity(pos.below(), ChestBlockEntity.class);
        BlockPos at = helper.absolutePos(pos);
        for (int t = 0; t < 600 && TecGameTests.countIn(chest, Items.POTION) < potions; t++) {
            brewer.energy().set((int) brewer.energy().getCapacityAsLong());
            AutoBrewerBlockEntity.serverTick(helper.getLevel(), at, helper.getBlockState(pos), brewer);
        }
    }

    /** The Night Vision 8:00 potions in {@code chest}. */
    private static int longNightVision(ChestBlockEntity chest) {
        int count = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            PotionContents contents = chest.getItem(slot).get(DataComponents.POTION_CONTENTS);
            if (chest.getItem(slot).is(Items.POTION) && contents != null && contents.is(Potions.LONG_NIGHT_VISION)) {
                count += chest.getItem(slot).getCount();
            }
        }
        return count;
    }

    /**
     * Shift-clicks {@code stack} from {@code player}'s first inventory slot in {@code menu} as the game does - again while
     * some moved and the same item is left - and returns what is left in that slot, taking it out.
     */
    private static ItemStack shiftClick(AutoBrewerMenu menu, Player player, ItemStack stack) {
        Slot from = menu.slots.stream().filter(slot -> slot.container == player.getInventory()).findFirst().orElseThrow();
        from.set(stack);
        ItemStack moved = menu.quickMoveStack(player, from.index);
        while (!moved.isEmpty() && ItemStack.isSameItem(from.getItem(), moved)) {
            moved = menu.quickMoveStack(player, from.index);
        }
        return from.remove(from.getItem().getCount());
    }

    /** Whether ingredient place {@code place} (0 the bottom) of {@code brewer} holds {@code count} of {@code item}. */
    private static boolean holds(AutoBrewerBlockEntity brewer, int place, Item item, int count) {
        ItemStack held = brewer.getItem(AutoBrewerBlockEntity.INGREDIENT + place);
        return held.is(item) && held.getCount() == count;
    }

    /** What the ingredient places of {@code brewer} hold, bottom first: for a failure's message. */
    private static String places(AutoBrewerBlockEntity brewer) {
        List<ItemStack> held = new ArrayList<>();
        for (int place = 0; place < AutoBrewerBlockEntity.INGREDIENTS; place++) {
            held.add(brewer.getItem(AutoBrewerBlockEntity.INGREDIENT + place));
        }
        return held.toString();
    }

    private BrewerTests() {}
}
