package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import dev.nooktech.advancement.TecStats;
import dev.nooktech.brewing.AutoBrewerBlock;
import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.farm.FeederBlock;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.machine.SlotRules;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.sifter.ElectricSifterBlock;
import dev.nooktech.sifter.ElectricSifterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Animal Feeder feeds as a player feeds, by hand: only food goes into it, every slot of a food counts, the game's
 * own rules for each animal hold (a horse breeds tame and on golden food; an axolotl's bucket leaves its water bucket),
 * an animal it fed is left alone a while, and a claim that keeps animals from a stranger's hand keeps them from a
 * stranger's feeder. And what the machines hold shows from outside: the feeder's trough, the brewer's bottles, the
 * sifter's tray.
 */
final class FeederTests {
    static void register() {
        test("feeder_takes_only_animal_food", FeederTests::onlyFood);
        test("feeder_feeds_from_every_slot_that_holds_the_food", FeederTests::everySlot);
        test("feeder_breeds_horses_only_tame_and_on_golden_food", FeederTests::horses);
        test("feeder_leaves_an_animal_it_fed_alone_a_while", FeederTests::rests);
        test("feeder_food_eaten_without_breeding_is_saved_as_eaten", FeederTests::eatenSaved);
        test("feeder_hands_down_the_water_bucket_an_axolotl_leaves", FeederTests::axolotls);
        test("feeder_puts_out_the_water_bucket_a_full_chest_below_cannot_take", FeederTests::fullBelow);
        test("feeder_feeds_no_animals_a_claim_keeps_from_its_owner", FeederTests::claims);
        test("feeder_shows_its_feed_and_is_shaped_as_drawn", FeederTests::fillAndShape);
        test("brewer_and_sifter_show_what_is_in_them", FeederTests::shows);
    }

    private static final BlockPos AT = new BlockPos(3, 1, 3);

    private static FeederBlockEntity feeder(GameTestHelper helper) {
        helper.setBlock(AT, TecBlocks.FEEDER.get());
        return helper.getBlockEntity(AT, FeederBlockEntity.class);
    }

    private static Animal spawn(GameTestHelper helper, EntityType<? extends Animal> type, int x, int z) {
        return helper.spawn(type, new BlockPos(x, 1, z));
    }

    /**
     * Cobblestone clicked on it opens its screen, and so does wheat: nothing goes in by a click (the click rules,
     * 2026-11-05). A hopper cannot put a block, a torch or cobblestone in, nor can a slot of its screen take it; wheat and
     * golden carrots go in.
     */
    static void onlyFood(GameTestHelper helper) {
        FeederBlockEntity feeder = feeder(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(AT);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        ItemStack stone = new ItemStack(Items.COBBLESTONE, 64);
        player.setItemInHand(InteractionHand.MAIN_HAND, stone);
        InteractionResult clicked = helper.getBlockState(AT).useItemOn(stone, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, clicked == InteractionResult.TRY_WITH_EMPTY_HAND, "cobblestone clicked on it should open its screen: " + clicked);
        check(helper, feeder.isEmpty() && stone.getCount() == 64, "and stay in hand, not go in");
        ItemStack wheat = new ItemStack(Items.WHEAT, 10);
        player.setItemInHand(InteractionHand.MAIN_HAND, wheat);
        clicked = helper.getBlockState(AT).useItemOn(wheat, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        check(helper, clicked == InteractionResult.TRY_WITH_EMPTY_HAND && feeder.isEmpty() && wheat.getCount() == 10,
                "wheat clicked on it opens its screen too, not going in: " + clicked);
        for (ItemStack junk : List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.TORCH), new ItemStack(Items.OAK_FENCE))) {
            check(helper, !feeder.canPlaceItemThroughFace(1, junk, Direction.UP), "a hopper should not put " + junk + " in");
            check(helper, !SlotRules.takes(TecLayout.FEEDER, 1, junk, ItemStack.EMPTY, null), "nor a slot of its screen take " + junk);
        }
        for (ItemStack food : List.of(new ItemStack(Items.GOLDEN_CARROT), new ItemStack(Items.HAY_BLOCK), new ItemStack(Items.SWEET_BERRIES),
                new ItemStack(Items.TROPICAL_FISH_BUCKET), new ItemStack(Items.WHEAT_SEEDS))) {
            check(helper, feeder.canPlaceItem(1, food) && SlotRules.takes(TecLayout.FEEDER, 1, food, ItemStack.EMPTY, null), food + " is food");
        }
        var items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, at, Direction.UP);
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, items != null && items.insert(ItemResource.of(Items.COBBLESTONE), 8, transaction) == 0,
                    "a hopper's cobblestone goes nowhere into it");
        }
        helper.succeed();
    }

    /**
     * One wheat in its first slot and four in its second: two cows are both fed (the first slot alone holds one too few).
     * Each pair put in love counts a breeding to its owner.
     */
    static void everySlot(GameTestHelper helper) {
        FeederBlockEntity feeder = feeder(helper);
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        feeder.setOwner(owner.getUUID());
        feeder.setItem(0, new ItemStack(Items.WHEAT, 1));
        feeder.setItem(1, new ItemStack(Items.WHEAT, 4));
        Animal a = spawn(helper, EntityTypes.COW, 1, 1);
        Animal b = spawn(helper, EntityTypes.COW, 5, 5);
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.RUNNING, "it should feed the pair");
        check(helper, a.isInLove() && b.isInLove(), "both cows fed to breed");
        check(helper, countIn(feeder, Items.WHEAT) == 3, "two wheat eaten, three left: " + countIn(feeder, Items.WHEAT));
        check(helper, TecStats.value(owner, TecStats.FEEDER_BRED) == 1, "a pair counted: " + TecStats.value(owner, TecStats.FEEDER_BRED));
        // pigs eat carrots and potatoes alike: one carrot and some potatoes feed a pair too
        Animal c = spawn(helper, EntityTypes.PIG, 1, 5);
        Animal d = spawn(helper, EntityTypes.PIG, 5, 1);
        feeder.setItem(2, new ItemStack(Items.CARROT, 1));
        feeder.setItem(3, new ItemStack(Items.POTATO, 3));
        feeder.feed(helper.getLevel());
        check(helper, c.isInLove() && d.isInLove(), "both pigs fed, on a carrot and a potato");
        check(helper, TecStats.value(owner, TecStats.FEEDER_BRED) == 2, "a second pair counted: " + TecStats.value(owner, TecStats.FEEDER_BRED));
        helper.succeed();
    }

    /**
     * Horses as a player feeds them: untamed, not offered food at all (they would only grow tamer, never breed); tame, they
     * breed on golden carrots - and a tame pair offered only wheat at full health eats none of it, and says why.
     */
    static void horses(GameTestHelper helper) {
        FeederBlockEntity feeder = feeder(helper);
        feeder.setItem(0, new ItemStack(Items.GOLDEN_CARROT, 4));
        AbstractHorse a = (AbstractHorse) spawn(helper, EntityTypes.HORSE, 1, 1);
        AbstractHorse b = (AbstractHorse) spawn(helper, EntityTypes.HORSE, 5, 5);
        check(helper, feeder.feed(helper.getLevel()) != TecStatus.RUNNING, "untamed horses are not fed");
        check(helper, !a.isInLove() && !b.isInLove() && countIn(feeder, Items.GOLDEN_CARROT) == 4, "and no golden carrot spent on them");
        a.setTamed(true);
        b.setTamed(true);
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.RUNNING, "tame, they are fed");
        check(helper, a.isInLove() && b.isInLove() && countIn(feeder, Items.GOLDEN_CARROT) == 2, "on a golden carrot each, to breed");
        BlockPos other = new BlockPos(3, 1, 0);
        helper.setBlock(other, TecBlocks.FEEDER.get());
        FeederBlockEntity wheat = helper.getBlockEntity(other, FeederBlockEntity.class);
        wheat.setItem(0, new ItemStack(Items.WHEAT, 8));
        AbstractHorse c = (AbstractHorse) helper.spawn(EntityTypes.HORSE, new BlockPos(1, 1, 0));
        AbstractHorse d = (AbstractHorse) helper.spawn(EntityTypes.HORSE, new BlockPos(5, 1, 0));
        c.setTamed(true);
        d.setTamed(true);
        a.discard();
        b.discard();
        check(helper, wheat.feed(helper.getLevel()) == TecStatus.NO_FOOD, "wheat breeds no horse: no food for them, it says");
        check(helper, !c.isInLove() && !d.isInLove() && countIn(wheat, Items.WHEAT) == 8, "and a horse at full health eats none of it");
        helper.succeed();
    }

    /**
     * A hurt tame horse eats wheat to heal and does not fall in love: the wheat is gone, and the feeder is marked to be
     * saved so - unmarked, a reload gave the wheat back.
     */
    static void eatenSaved(GameTestHelper helper) {
        FeederBlockEntity feeder = feeder(helper);
        feeder.setItem(0, new ItemStack(Items.WHEAT, 8));
        AbstractHorse a = (AbstractHorse) spawn(helper, EntityTypes.HORSE, 1, 1);
        AbstractHorse b = (AbstractHorse) spawn(helper, EntityTypes.HORSE, 5, 5);
        a.setTamed(true);
        b.setTamed(true);
        a.setHealth(a.getMaxHealth() / 2);
        var chunk = helper.getLevel().getChunkAt(helper.absolutePos(AT));
        chunk.tryMarkSaved();
        feeder.feed(helper.getLevel());
        check(helper, countIn(feeder, Items.WHEAT) == 7 && !a.isInLove(), "the hurt horse ate one to heal: " + countIn(feeder, Items.WHEAT));
        check(helper, chunk.isUnsaved(), "and the feeder is to be saved without it");
        helper.succeed();
    }

    /** A pair it fed that did not breed (their love ran out) is not fed again at once: no food spent on them every few seconds. */
    static void rests(GameTestHelper helper) {
        FeederBlockEntity feeder = feeder(helper);
        feeder.setItem(0, new ItemStack(Items.WHEAT, 8));
        Animal a = spawn(helper, EntityTypes.COW, 1, 1);
        Animal b = spawn(helper, EntityTypes.COW, 5, 5);
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.RUNNING, "it feeds the pair");
        a.resetLove();
        b.resetLove();
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.NO_ANIMALS, "a pair just fed is left alone: " + feeder.machineStatus());
        check(helper, countIn(feeder, Items.WHEAT) == 6 && !a.isInLove(), "no more wheat spent on them");
        Animal c = spawn(helper, EntityTypes.COW, 1, 5);
        Animal d = spawn(helper, EntityTypes.COW, 5, 1);
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.RUNNING && c.isInLove() && d.isInLove(), "a pair not fed lately still is");
        helper.succeed();
    }

    /** An axolotl fed a bucket of tropical fish leaves its water bucket in the hand: the feeder hands it down into the chest below. */
    static void axolotls(GameTestHelper helper) {
        helper.setBlock(AT.below(), Blocks.CHEST);
        FeederBlockEntity feeder = feeder(helper);
        feeder.setItem(0, new ItemStack(Items.TROPICAL_FISH_BUCKET));
        feeder.setItem(1, new ItemStack(Items.TROPICAL_FISH_BUCKET));
        Animal a = spawn(helper, EntityTypes.AXOLOTL, 1, 1);
        Animal b = spawn(helper, EntityTypes.AXOLOTL, 5, 5);
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.RUNNING, "it should feed the axolotls");
        check(helper, a.isInLove() && b.isInLove() && feeder.isEmpty(), "both fed, both buckets of fish used");
        ChestBlockEntity chest = helper.getBlockEntity(AT.below(), ChestBlockEntity.class);
        check(helper, countIn(chest, Items.WATER_BUCKET) == 2, "and their water buckets handed down: " + countIn(chest, Items.WATER_BUCKET));
        helper.succeed();
    }

    /**
     * Over a chest with no room left (water buckets do not stack: twenty-seven feedings fill one), the water buckets two
     * axolotls leave are put out on top of the feeder, not lost.
     */
    static void fullBelow(GameTestHelper helper) {
        helper.setBlock(AT.below(), Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(AT.below(), ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.WATER_BUCKET));
        }
        FeederBlockEntity feeder = feeder(helper);
        feeder.setItem(0, new ItemStack(Items.TROPICAL_FISH_BUCKET));
        feeder.setItem(1, new ItemStack(Items.TROPICAL_FISH_BUCKET));
        Animal a = spawn(helper, EntityTypes.AXOLOTL, 1, 1);
        Animal b = spawn(helper, EntityTypes.AXOLOTL, 5, 5);
        check(helper, feeder.feed(helper.getLevel()) == TecStatus.RUNNING, "it should feed the axolotls");
        check(helper, a.isInLove() && b.isInLove() && feeder.isEmpty(), "both fed, both buckets of fish used");
        int out = helper.getEntities(EntityTypes.ITEM, AT, 2.0).stream().map(item -> item.getItem())
                .filter(stack -> stack.is(Items.WATER_BUCKET)).mapToInt(ItemStack::getCount).sum();
        check(helper, out == 2, "the full chest takes none, so both water buckets are put out: " + out);
        check(helper, countIn(chest, Items.WATER_BUCKET) == chest.getContainerSize(), "and the chest is as it was");
        helper.succeed();
    }

    /**
     * A claim mod that keeps animals from a stranger's hand (NeoForge's entity-interact event, as for a player's click)
     * keeps them from a stranger's feeder: it says they are protected and spends nothing. Its owner's feeds them.
     */
    static void claims(GameTestHelper helper) {
        FeederBlockEntity feeder = feeder(helper);
        feeder.setItem(0, new ItemStack(Items.WHEAT, 8));
        Animal a = spawn(helper, EntityTypes.COW, 1, 1);
        Animal b = spawn(helper, EntityTypes.COW, 5, 5);
        UUID claimant = UUID.randomUUID();
        Consumer<PlayerInteractEvent.EntityInteract> claim = event -> {
            if ((event.getTarget() == a || event.getTarget() == b) && !claimant.equals(event.getEntity().getUUID())) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, claim);
        try {
            feeder.setOwner(UUID.randomUUID());
            check(helper, feeder.feed(helper.getLevel()) == TecStatus.ANIMALS_PROTECTED, "a stranger's feeder feeds no claimed animals: "
                    + feeder.machineStatus());
            check(helper, !a.isInLove() && countIn(feeder, Items.WHEAT) == 8, "and spends nothing on them");
            BlockPos other = new BlockPos(2, 1, 2);
            helper.setBlock(other, TecBlocks.FEEDER.get());
            FeederBlockEntity theirs = helper.getBlockEntity(other, FeederBlockEntity.class);
            theirs.setItem(0, new ItemStack(Items.WHEAT, 8));
            theirs.setOwner(claimant);
            check(helper, theirs.feed(helper.getLevel()) == TecStatus.RUNNING && a.isInLove() && b.isInLove(), "the claimant's feeds them");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.succeed();
    }

    /** Its trough shows as full as its slots are; it is shaped as drawn - a low trough, the hopper's column behind it. */
    static void fillAndShape(GameTestHelper helper) {
        FeederBlockEntity feeder = feeder(helper);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        FeederBlockEntity.serverTick(level, at, helper.getBlockState(AT), feeder);
        check(helper, helper.getBlockState(AT).getValue(FeederBlock.FILL) == 0, "empty, its trough shows empty");
        feeder.setItem(0, new ItemStack(Items.WHEAT, 5));
        FeederBlockEntity.serverTick(level, at, helper.getBlockState(AT), feeder);
        check(helper, helper.getBlockState(AT).getValue(FeederBlock.FILL) == 1, "a little feed shows a little");
        for (int i = 0; i < FeederBlockEntity.SLOTS; i++) {
            feeder.setItem(i, new ItemStack(Items.WHEAT, 64));
        }
        FeederBlockEntity.serverTick(level, at, helper.getBlockState(AT), feeder);
        check(helper, helper.getBlockState(AT).getValue(FeederBlock.FILL) == FeederBlockEntity.FILL_STEPS, "full, it brims");
        BlockState north = TecBlocks.FEEDER.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.NORTH);
        VoxelShape shape = north.getShape(level, at);
        check(helper, inside(shape, 8, 6, 3) && !inside(shape, 8, 9, 3), "the trough is low: its rim at seven pixels, open over it");
        check(helper, inside(shape, 8, 12, 11), "the hopper stands behind it");
        BlockState east = north.setValue(TecMachineBlock.FACING, Direction.EAST);
        check(helper, inside(east.getShape(level, at), 5, 12, 8) && !inside(east.getShape(level, at), 11, 12, 8),
                "turned east, its hopper is at the west");
        helper.succeed();
    }

    /** The Auto Brewer shows a bottle in each place that holds one; the Electric Sifter its tray heaped while something is in. */
    static void shows(GameTestHelper helper) {
        BlockPos brewerPos = new BlockPos(1, 1, 1);
        helper.setBlock(brewerPos, TecBlocks.AUTO_BREWER.get());
        AutoBrewerBlockEntity brewer = helper.getBlockEntity(brewerPos, AutoBrewerBlockEntity.class);
        brewer.setItem(1, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        AutoBrewerBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(brewerPos), helper.getBlockState(brewerPos), brewer);
        BlockState brewing = helper.getBlockState(brewerPos);
        check(helper, !brewing.getValue(AutoBrewerBlock.HAS_BOTTLE[0]) && brewing.getValue(AutoBrewerBlock.HAS_BOTTLE[1])
                && !brewing.getValue(AutoBrewerBlock.HAS_BOTTLE[2]), "only the second place shows a bottle: " + brewing);
        BlockPos sifterPos = new BlockPos(5, 1, 1);
        helper.setBlock(sifterPos, TecBlocks.ELECTRIC_SIFTER.get());
        ElectricSifterBlockEntity sifter = helper.getBlockEntity(sifterPos, ElectricSifterBlockEntity.class);
        ElectricSifterBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(sifterPos), helper.getBlockState(sifterPos), sifter);
        check(helper, helper.getBlockState(sifterPos).getValue(ElectricSifterBlock.HEAP) == ElectricSifterBlock.Heap.NONE,
                "an empty sifter's tray is bare");
        sifter.setItem(ElectricSifterBlockEntity.INPUT, new ItemStack(Items.GRAVEL, 4));
        ElectricSifterBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(sifterPos), helper.getBlockState(sifterPos), sifter);
        check(helper, helper.getBlockState(sifterPos).getValue(ElectricSifterBlock.HEAP) == ElectricSifterBlock.Heap.GRAVEL,
                "gravel in, its tray shows it heaped");
        helper.succeed();
    }

    private static boolean inside(VoxelShape shape, double x, double y, double z) {
        return shape.toAabbs().stream().anyMatch(box -> box.contains(x / 16, y / 16, z / 16));
    }

    private FeederTests() {}
}
