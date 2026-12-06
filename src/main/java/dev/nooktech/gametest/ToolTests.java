package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.List;

import com.google.gson.JsonObject;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.glass.ReinforcedMobBottle;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nooktech.tool.HeavyHammer;
import dev.nookworks.item.Hammers;
import dev.nookworks.mobcapture.MobBottleItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Fine Glass, the Reinforced Mob Bottle made of it, and the Heavy Hammer (the user, 2026-11-05). */
final class ToolTests {
    static void register() {
        test("fine_glass_is_melted_from_quartz_in_the_sealed_retort", ToolTests::fineGlass);
        test("a_reinforced_mob_bottle_takes_a_mob_at_full_health", ToolTests::reinforced);
        test("a_reinforced_mob_bottle_catch_at_full_health_is_the_quest_books", ToolTests::reinforcedCatch);
        test("a_reinforced_mob_bottle_is_crafted_of_an_empty_plain_bottle_only", ToolTests::reinforcedCraft);
        test("a_heavy_hammer_digs_seven_by_seven_three_deep", ToolTests::heavyHammer);
        test("fine_glass_is_a_block_and_has_a_pane", ToolTests::glassBlocks);
        test("a_heavy_hammer_with_earthmover_digs_dirt_at_its_speed", ToolTests::earthmover);
    }

    /**
     * Quartz in Nookworks' Sealed Retort with caustic soda and limestone powder: two Fine Glass. The Reinforced Mob
     * Bottle's recipe makes Nookworks' Mob Bottle with the add-on's mark and look, of four Fine Glass round a Mob Bottle.
     */
    static void fineGlass(GameTestHelper helper) {
        JsonObject retort = DataTests.read("/data/nookworks/data_maps/item/retorting.json");
        JsonObject quartz = retort == null ? null : retort.getAsJsonObject("values").getAsJsonObject("minecraft:quartz");
        check(helper, quartz != null && quartz.get("byproduct").getAsString().equals(NookTech.MODID + ":fine_glass")
                && quartz.get("count").getAsInt() == 2 && quartz.getAsJsonArray("reagents").size() == 2, "quartz melts to fine glass: " + quartz);
        JsonObject recipe = DataTests.read("/data/nooktech/recipe/reinforced_mob_bottle.json");
        JsonObject result = recipe == null ? null : recipe.getAsJsonObject("result");
        check(helper, result != null && result.get("id").getAsString().equals("nookworks:mob_bottle")
                && result.getAsJsonObject("components").has(NookTech.MODID + ":reinforced"), "the bottle's recipe makes a marked Mob Bottle: " + result);
        helper.succeed();
    }

    /**
     * The Reinforced Mob Bottle's recipe, four Fine Glass round a Mob Bottle, takes an empty plain bottle only: a bottle
     * with a mob in it (it went in with its mob and came out empty: r21 review, T05-1) or one reinforced already matches
     * nothing.
     */
    static void reinforcedCraft(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        java.util.function.Function<ItemStack, Boolean> crafts = bottle -> {
            ItemStack glass = new ItemStack(TecItems.FINE_GLASS.get());
            CraftingInput input = CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, glass.copy(), ItemStack.EMPTY,
                    glass.copy(), bottle, glass.copy(), ItemStack.EMPTY, glass.copy(), ItemStack.EMPTY));
            return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .map(recipe -> ReinforcedMobBottle.is(recipe.value().assemble(input))).orElse(false);
        };
        check(helper, crafts.apply(new ItemStack(dev.nookworks.registry.ModItems.MOB_BOTTLE.get())), "an empty plain bottle is reinforced");
        ItemStack filled = new ItemStack(dev.nookworks.registry.ModItems.MOB_BOTTLE.get());
        filled.set(dev.nookworks.registry.ModDataComponents.CAPTURED_ENTITY.get(), EntityTypes.VILLAGER);
        check(helper, !crafts.apply(filled), "a bottle with a mob in it matches nothing");
        check(helper, !crafts.apply(ReinforcedMobBottle.make()), "nor one reinforced already");
        helper.succeed();
    }

    /**
     * A zombie at full health: Nookworks' plain bottle refuses it, the reinforced one takes it; the filled bottle is still
     * reinforced, and so is the empty one it leaves when its mob is let out.
     */
    static void reinforced(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(3, 1, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.nookworks.registry.ModItems.MOB_BOTTLE.get()));
        check(helper, MobBottleItem.tryCapture(player, InteractionHand.MAIN_HAND, zombie) == InteractionResult.FAIL && zombie.isAlive(),
                "the plain bottle refuses a mob at full health");
        player.setItemInHand(InteractionHand.MAIN_HAND, ReinforcedMobBottle.make());
        check(helper, ReinforcedMobBottle.capture(player, InteractionHand.MAIN_HAND, zombie) == InteractionResult.SUCCESS && !zombie.isAlive(),
                "the reinforced one takes it");
        ItemStack filled = player.getMainHandItem();
        check(helper, MobBottleItem.captured(filled) == EntityTypes.ZOMBIE && ReinforcedMobBottle.is(filled), "filled, and still reinforced: " + filled);
        check(helper, MobBottleItem.emptied(filled).has(TecComponents.REINFORCED.get()), "let out, its empty bottle is still reinforced");
        helper.succeed();
    }

    /**
     * A click of an empty Reinforced Mob Bottle on a mob, as the game posts it (Nookworks' own handler catching it): a
     * hurt zombie caught is not the quest book's catch; a zombie at full health caught, seen in the bottle as the player's
     * tick ends, is.
     */
    static void reinforcedCatch(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        Zombie hurt = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 1, 3));
        hurt.setHealth(hurt.getMaxHealth() - 1.0F);
        click(player, hurt);
        check(helper, hurt.isRemoved() && MobBottleItem.captured(player.getMainHandItem()) == EntityTypes.ZOMBIE
                && ReinforcedMobBottle.is(player.getMainHandItem()), "the click caught the hurt zombie: " + player.getMainHandItem());
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.REINFORCED_CATCH), "a hurt mob is no catch at full health");
        Zombie whole = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(5, 1, 3));
        check(helper, whole.getHealth() >= whole.getMaxHealth(), "the second at full health");
        click(player, whole);
        check(helper, whole.isRemoved() && MobBottleItem.captured(player.getMainHandItem()) == EntityTypes.ZOMBIE,
                "the click caught the zombie at full health: " + player.getMainHandItem());
        check(helper, TecGameTests.earned(helper, player, TecTriggers.REINFORCED_CATCH), "caught at full health: the quest book's catch");
        helper.succeed();
    }

    /** {@code player} clicks {@code target} with a new empty Reinforced Mob Bottle, as the game posts the click, and their tick ends. */
    private static void click(ServerPlayer player, Entity target) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ReinforcedMobBottle.make());
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, target, target.position()));
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    /**
     * Hit on its north face in a block of stone 7 wide, 7 high and 3 deep, it takes the other 146; a chest in the way is
     * left; it is not one of Nookworks' hammers, so their 3x3 does not take it too. Swung by a player's hand: a 3 by 3 of
     * stone, nine at a blow, earns nothing; the whole block at a blow earns the quest book's twenty and more.
     */
    static void heavyHammer(GameTestHelper helper) {
        for (int x = 0; x < 7; x++) {
            for (int y = 1; y < 8; y++) {
                for (int z = 1; z < 4; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        helper.setBlock(new BlockPos(0, 1, 3), Blocks.CHEST);
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        ItemStack hammer = new ItemStack(TecItems.HEAVY_HAMMER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
        BlockPos origin = helper.absolutePos(new BlockPos(3, 4, 1));
        List<BlockPos> targets = HeavyHammer.targets(helper.getLevel(), player, hammer, origin, Blocks.STONE.defaultBlockState(), Direction.NORTH);
        check(helper, targets.size() == 7 * 7 * 3 - 2, "all but the block hit and the chest: " + targets.size());
        check(helper, !hammer.is(Hammers.TAG), "not one of Nookworks' hammers");
        check(helper, hammer.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "velarium's reach: it mines obsidian");
        // swung: a survival player north of the block, looking south at the face hit, as Nookworks' hammer tests stand theirs
        ServerPlayer miner = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TecItems.HEAVY_HAMMER.get()));
        net.minecraft.world.phys.Vec3 feet = helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 4.5 - miner.getEyeHeight(), -0.5));
        miner.snapTo(feet.x, feet.y, feet.z, 0.0F, 0.0F); // yaw 0 = looking towards +Z
        miner.setYHeadRot(0.0F);
        for (int x = 2; x <= 4; x++) {
            for (int y = 7; y <= 9; y++) {
                helper.setBlock(new BlockPos(x, y, 5), Blocks.STONE); // a 3 by 3 apart, up out of the block's reach
            }
        }
        miner.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 8, 5)));
        check(helper, helper.getBlockState(new BlockPos(3, 8, 5)).isAir() && helper.getBlockState(new BlockPos(2, 7, 5)).isAir()
                && helper.getBlockState(new BlockPos(4, 9, 5)).isAir(), "a blow on the 3 by 3 takes its nine");
        check(helper, !TecGameTests.earned(helper, miner, TecTriggers.HAMMER_SWING), "nine at a blow is short of twenty");
        miner.gameMode.destroyBlock(origin);
        check(helper, helper.getBlockState(new BlockPos(3, 4, 1)).isAir() && helper.getBlockState(new BlockPos(0, 7, 1)).isAir()
                && helper.getBlockState(new BlockPos(6, 1, 3)).isAir() && helper.getBlockState(new BlockPos(0, 1, 3)).is(Blocks.CHEST),
                "a blow on the block takes the whole of it, the chest left");
        check(helper, TecGameTests.earned(helper, miner, TecTriggers.HAMMER_SWING),
                "146 at a blow earns the quest book's swing of twenty and more");
        helper.succeed();
    }

    /**
     * Fine Glass sets down as glass - light passes, a pane set beside it joins it - and gives itself back broken, as its
     * pane does; six make sixteen panes.
     */
    static void glassBlocks(GameTestHelper helper) {
        BlockPos glass = new BlockPos(2, 1, 2);
        helper.setBlock(glass.east(), TecBlocks.FINE_GLASS_PANE.get());
        helper.setBlock(glass, TecBlocks.FINE_GLASS.get());
        var placed = helper.getBlockState(glass);
        check(helper, placed.propagatesSkylightDown(), "light passes through it");
        var pane = helper.getBlockState(glass.east());
        check(helper, pane.getValue(net.minecraft.world.level.block.IronBarsBlock.WEST), "a pane beside it joins it: " + pane);
        for (String name : List.of("fine_glass", "fine_glass_pane")) {
            JsonObject loot = DataTests.read("/data/nooktech/loot_table/blocks/" + name + ".json");
            check(helper, loot != null && loot.toString().contains(NookTech.MODID + ":" + name), name + " gives itself back");
        }
        JsonObject panes = DataTests.read("/data/nooktech/recipe/fine_glass_pane.json");
        check(helper, panes != null && panes.getAsJsonObject("result").get("count").getAsInt() == 16, "six make sixteen panes");
        helper.succeed();
    }

    /** With Nookworks' Earthmover the Heavy Hammer digs dirt at its own speed, not a bare hand's; without it, as a hand. */
    static void earthmover(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        ItemStack hammer = new ItemStack(TecItems.HEAVY_HAMMER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
        var dirt = Blocks.DIRT.defaultBlockState();
        var plain = new net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed(player, dirt, 1.0F, helper.absolutePos(new BlockPos(1, 1, 1)));
        HeavyHammer.onBreakSpeed(plain);
        check(helper, plain.getNewSpeed() == 1.0F, "without Earthmover, a hand's pace: " + plain.getNewSpeed());
        hammer.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(dev.nookworks.feature.Earthmover.KEY), 1);
        var moved = new net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed(player, dirt, 1.0F, helper.absolutePos(new BlockPos(1, 1, 1)));
        HeavyHammer.onBreakSpeed(moved);
        check(helper, moved.getNewSpeed() > 2.0F, "with it, the hammer's speed: " + moved.getNewSpeed());
        check(helper, helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(dev.nookworks.feature.Earthmover.KEY).value().canEnchant(new ItemStack(TecItems.HEAVY_HAMMER.get())),
                "and it takes Earthmover in survival (#nookworks:earthmover_tools)");
        helper.succeed();
    }

    private ToolTests() {}
}
