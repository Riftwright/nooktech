package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.tank.LargeExperienceTankBlock;
import dev.nooktech.tank.LargeExperienceTankBlockEntity;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import dev.nookworks.recycling.RecyclingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Large Experience Tank (tank.LargeExperienceTankBlockEntity): 256,000 mB of liquid experience, sixteen of Nookworks'
 * tanks, and nothing else in it; tanks stacked are one tank to a pipe at any of them - filled from the bottom up, drawn
 * from the top down - read whole by Jade and a comparator, their rims dropped where they meet; a bucket fills and draws
 * the column as at Nookworks' tank; its pipe side trades liquid with Nookworks' Experience Tank's; broken, a tank keeps
 * what it holds in its item and pours it back set down; and it is made of steel, glass and Nookworks' Experience Tank.
 */
final class LargeExperienceTankTests {
    /** Nookworks' liquid experience, asked for once the fluids are registered (not as the tests are). */
    private static FluidResource experience() {
        return FluidResource.of(ExperienceFluids.SOURCE.get());
    }

    static void register() {
        test("large_experience_tank_holds_256000_mb_of_experience_only", LargeExperienceTankTests::capacity);
        test("large_experience_tanks_stacked_are_one_tank", LargeExperienceTankTests::column);
        test("a_large_experience_tank_set_down_on_another_earns_the_quest_books_stack", LargeExperienceTankTests::stackedByHand);
        test("large_experience_tanks_stacked_read_whole_and_drop_their_rims", LargeExperienceTankTests::readout);
        test("a_comparator_at_stacked_large_experience_tanks_hears_a_tank_set_on_or_taken_off", 40, LargeExperienceTankTests::comparatorHears);
        test("a_bucket_and_a_bottle_fill_and_draw_a_large_experience_tank", LargeExperienceTankTests::buckets);
        test("a_large_experience_tank_trades_liquid_with_nookworks_experience_tank_through_their_pipe_sides", LargeExperienceTankTests::piped);
        test("a_large_experience_tank_broken_keeps_what_it_holds", 60, LargeExperienceTankTests::keeps);
        test("a_large_experience_tank_is_made_of_steel_glass_and_an_experience_tank", LargeExperienceTankTests::recipe);
        test("a_large_experience_tank_is_not_recycled", LargeExperienceTankTests::notRecycled);
    }

    private static List<LargeExperienceTankBlockEntity> stack(GameTestHelper helper, int x, int z, int count) {
        List<LargeExperienceTankBlockEntity> tanks = new ArrayList<>();
        for (int y = 1; y <= count; y++) {
            helper.setBlock(new BlockPos(x, y, z), TecBlocks.LARGE_EXPERIENCE_TANK.get());
        }
        for (int y = 1; y <= count; y++) {
            tanks.add(helper.getBlockEntity(new BlockPos(x, y, z), LargeExperienceTankBlockEntity.class));
        }
        return tanks;
    }

    /**
     * Two full tanks, a comparator at the lower: an empty tank set on top makes the column a third emptier, and taken off
     * again full, though no liquid moved - the comparator hears both (the self-review of 2026-12-27, as the Lava Tank's:
     * it kept its old reading until liquid next moved).
     */
    static void comparatorHears(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 1, 3);
        helper.setBlock(at.below(), net.minecraft.world.level.block.Blocks.STONE);
        helper.setBlock(at, net.minecraft.world.level.block.Blocks.COMPARATOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, Direction.WEST));
        stack(helper, 3, 3, 2);
        check(helper, insert(pipeAt(helper, new BlockPos(3, 1, 3)), experience(), 2 * LargeExperienceTankBlockEntity.CAPACITY)
                == 2 * LargeExperienceTankBlockEntity.CAPACITY, "the two tanks filled by a pipe");
        BlockPos top = new BlockPos(3, 3, 3);
        int third = 1 + (int) (2L * LargeExperienceTankBlockEntity.CAPACITY * 14 / (3L * LargeExperienceTankBlockEntity.CAPACITY));
        java.util.function.IntSupplier signal = () -> helper.getBlockEntity(at, net.minecraft.world.level.block.entity.ComparatorBlockEntity.class).getOutputSignal();
        helper.startSequence()
                .thenExecuteAfter(4, () -> check(helper, signal.getAsInt() == 15, "two full tanks read 15: " + signal.getAsInt()))
                .thenExecute(() -> helper.setBlock(top, TecBlocks.LARGE_EXPERIENCE_TANK.get()))
                .thenExecuteAfter(4, () -> check(helper, signal.getAsInt() == third,
                        "an empty tank set on top: the comparator reads " + third + ", not " + signal.getAsInt()))
                .thenExecute(() -> helper.setBlock(top, net.minecraft.world.level.block.Blocks.AIR))
                .thenExecuteAfter(4, () -> check(helper, signal.getAsInt() == 15,
                        "the empty tank taken off: 15 again, not " + signal.getAsInt()))
                .thenSucceed();
    }

    /** What a pipe on the north of the tank at {@code pos} sees. */
    private static ResourceHandler<FluidResource> pipeAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.NORTH);
    }

    private static int insert(ResourceHandler<FluidResource> handler, FluidResource fluid, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int taken = handler.insert(0, fluid, amount, transaction);
            transaction.commit();
            return taken;
        }
    }

    private static int extract(ResourceHandler<FluidResource> handler, FluidResource fluid, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            int given = handler.extract(0, fluid, amount, transaction);
            transaction.commit();
            return given;
        }
    }

    private static String amounts(List<LargeExperienceTankBlockEntity> tanks) {
        return tanks.stream().map(tank -> String.valueOf(tank.amount())).toList().toString();
    }

    /** One tank: 300,000 mB poured in, 256,000 taken - sixteen Experience Tanks' worth; no water at all. */
    static void capacity(GameTestHelper helper) {
        LargeExperienceTankBlockEntity tank = stack(helper, 3, 3, 1).getFirst();
        check(helper, LargeExperienceTankBlockEntity.CAPACITY == 16 * dev.nookworks.experience.ExperienceTankBlockEntity.CAPACITY,
                "sixteen Experience Tanks' worth");
        check(helper, insert(pipeAt(helper, new BlockPos(3, 1, 3)), FluidResource.of(Fluids.WATER), 1_000) == 0, "it takes no water");
        int taken = insert(pipeAt(helper, new BlockPos(3, 1, 3)), experience(), 300_000);
        check(helper, taken == 256_000 && tank.amount() == 256_000, "it takes 256,000 mB and no more: " + taken);
        BlockState state = helper.getBlockState(new BlockPos(3, 1, 3));
        check(helper, state.getValue(LargeExperienceTankBlock.LEVEL) == LargeExperienceTankBlock.STEPS, "full, its windows show it full");
        helper.succeed();
    }

    /**
     * Three tanks: 600,000 mB poured in at the top fill the bottom two and part of the top; 300,000 drawn at the bottom
     * empty the top first; the middle's windows show it a little over half full.
     */
    static void column(GameTestHelper helper) {
        List<LargeExperienceTankBlockEntity> tanks = stack(helper, 3, 3, 3);
        check(helper, insert(pipeAt(helper, new BlockPos(3, 3, 3)), experience(), 600_000) == 600_000, "the column takes 600,000 mB at its top");
        check(helper, tanks.get(0).amount() == 256_000 && tanks.get(1).amount() == 256_000 && tanks.get(2).amount() == 88_000,
                "filled from the bottom up: " + amounts(tanks));
        check(helper, extract(pipeAt(helper, new BlockPos(3, 1, 3)), experience(), 300_000) == 300_000, "and gives 300,000 at its bottom");
        check(helper, tanks.get(0).amount() == 256_000 && tanks.get(1).amount() == 44_000 && tanks.get(2).amount() == 0,
                "drawn from the top down: " + amounts(tanks));
        int middle = helper.getBlockState(new BlockPos(3, 2, 3)).getValue(LargeExperienceTankBlock.LEVEL);
        int top = helper.getBlockState(new BlockPos(3, 3, 3)).getValue(LargeExperienceTankBlock.LEVEL);
        check(helper, middle == 2 && top == 0, "the windows show each tank's own: " + middle + ", " + top);
        helper.succeed();
    }

    /**
     * Set down by a player on its own, a tank earns nothing; set down on another, the two one tank, it earns them the
     * quest book's stack.
     */
    static void stackedByHand(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        setDown(helper, player, new BlockPos(1, 1, 1));
        check(helper, !TecGameTests.earned(helper, player, TecTriggers.XP_TANK_STACKED), "a tank alone is no stack");
        helper.setBlock(new BlockPos(4, 1, 4), TecBlocks.LARGE_EXPERIENCE_TANK.get());
        setDown(helper, player, new BlockPos(4, 2, 4));
        check(helper, TecGameTests.earned(helper, player, TecTriggers.XP_TANK_STACKED), "one set down on another is the quest book's stack");
        helper.succeed();
    }

    /** A Large Experience Tank set at {@code pos}, then told {@code player} set it down, as a placing by hand does. */
    private static void setDown(GameTestHelper helper, Player player, BlockPos pos) {
        helper.setBlock(pos, TecBlocks.LARGE_EXPERIENCE_TANK.get());
        BlockPos at = helper.absolutePos(pos);
        BlockState state = helper.getLevel().getBlockState(at);
        state.getBlock().setPlacedBy(helper.getLevel(), at, state, player, new ItemStack(TecItems.LARGE_EXPERIENCE_TANK.get()));
    }

    /**
     * Four tanks, the lowest two full: Jade says the four's whole and its points, and the top tank's comparator reads half;
     * the middle tanks drop both rims, the ends one each; the top taken off, the one under it shows its rim again.
     */
    static void readout(GameTestHelper helper) {
        List<LargeExperienceTankBlockEntity> tanks = stack(helper, 3, 3, 4);
        Tanks.set((dev.nookworks.fluid.OneTank) tanks.get(0).fluidHandler(), ExperienceFluids.SOURCE.get(), LargeExperienceTankBlockEntity.CAPACITY);
        Tanks.set((dev.nookworks.fluid.OneTank) tanks.get(1).fluidHandler(), ExperienceFluids.SOURCE.get(), LargeExperienceTankBlockEntity.CAPACITY);
        List<Object> args = new ArrayList<>();
        String[] key = new String[1];
        tanks.get(3).readout(line -> {
            if (line.getContents() instanceof TranslatableContents translatable) {
                key[0] = translatable.getKey();
                args.addAll(List.of(translatable.getArgs()));
            }
        });
        check(helper, "gui.nooktech.large_experience_tank.column".equals(key[0]) && args.get(0).equals(4)
                && args.subList(1, 4).equals(List.of(TecText.number(512_000), TecText.number(1_024_000), TecText.number(ExperienceFluids.points(512_000)))), "Jade reads the column: " + key[0] + " " + args);
        int signal = tanks.get(3).comparatorSignal();
        check(helper, signal == 1 + 512_000 * 14 / 1_024_000, "the empty top tank's comparator reads the column half full: " + signal);
        BlockState bottom = helper.getBlockState(new BlockPos(3, 1, 3));
        BlockState middle = helper.getBlockState(new BlockPos(3, 2, 3));
        BlockState top = helper.getBlockState(new BlockPos(3, 4, 3));
        check(helper, bottom.getValue(LargeExperienceTankBlock.UP) && !bottom.getValue(LargeExperienceTankBlock.DOWN)
                && middle.getValue(LargeExperienceTankBlock.UP) && middle.getValue(LargeExperienceTankBlock.DOWN)
                && !top.getValue(LargeExperienceTankBlock.UP) && top.getValue(LargeExperienceTankBlock.DOWN), "joined where they meet");
        helper.setBlock(new BlockPos(3, 4, 3), net.minecraft.world.level.block.Blocks.AIR);
        check(helper, !helper.getBlockState(new BlockPos(3, 3, 3)).getValue(LargeExperienceTankBlock.UP), "the top taken off, its rim shows again");
        helper.succeed();
    }

    /**
     * Two tanks, the lower full: a Liquid Experience Bucket used on the lower pours into the upper; an empty bucket draws
     * it back from the top; a glass bottle a bottle's worth; an empty column refuses an empty bucket, which stays as it was.
     */
    static void buckets(GameTestHelper helper) {
        List<LargeExperienceTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        Tanks.set((dev.nookworks.fluid.OneTank) tanks.get(0).fluidHandler(), ExperienceFluids.SOURCE.get(), LargeExperienceTankBlockEntity.CAPACITY);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        use(helper, player, new ItemStack(ModItems.EXPERIENCE_BUCKET.get()), new BlockPos(3, 1, 3));
        check(helper, player.getMainHandItem().is(Items.BUCKET) && tanks.get(1).amount() == 1_000, "poured into the upper: " + amounts(tanks));
        use(helper, player, player.getMainHandItem(), new BlockPos(3, 1, 3));
        check(helper, player.getMainHandItem().is(ModItems.EXPERIENCE_BUCKET.get()) && tanks.get(1).amount() == 0
                && tanks.get(0).amount() == LargeExperienceTankBlockEntity.CAPACITY, "drawn back from the top: " + amounts(tanks));
        use(helper, player, new ItemStack(Items.GLASS_BOTTLE), new BlockPos(3, 2, 3));
        check(helper, player.getMainHandItem().is(ModItems.LIQUID_EXPERIENCE_BOTTLE.get())
                && tanks.get(0).amount() == LargeExperienceTankBlockEntity.CAPACITY - dev.nookworks.experience.ExperienceBottling.BOTTLE,
                "a bottle draws a bottle's worth: " + amounts(tanks));
        helper.setBlock(new BlockPos(5, 1, 3), TecBlocks.LARGE_EXPERIENCE_TANK.get());
        use(helper, player, new ItemStack(Items.BUCKET), new BlockPos(5, 1, 3));
        check(helper, player.getMainHandItem().is(Items.BUCKET), "an empty tank leaves an empty bucket as it was");
        helper.succeed();
    }

    private static void use(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        helper.getBlockState(pos).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    /**
     * A Large Experience Tank holding 100,000 mB beside Nookworks' Experience Tank, liquid moved between their pipe sides
     * as a pipe moves it (each one's fluid capability): 16,000 mB out of the large tank fill Nookworks' tank and leave the
     * large one that much down; 6,000 poured back go in.
     */
    static void piped(GameTestHelper helper) {
        LargeExperienceTankBlockEntity tank = stack(helper, 2, 3, 1).getFirst();
        Tanks.set((dev.nookworks.fluid.OneTank) tank.fluidHandler(), ExperienceFluids.SOURCE.get(), 100_000);
        helper.setBlock(new BlockPos(4, 1, 3), ModBlocks.EXPERIENCE_TANK.get());
        ResourceHandler<FluidResource> small = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(new BlockPos(4, 1, 3)), Direction.WEST);
        ResourceHandler<FluidResource> large = pipeAt(helper, new BlockPos(2, 1, 3));
        check(helper, small != null && large != null, "both offer their liquid to a pipe");
        int moved = dev.nookworks.experience.Move.transfer(large, small, experience(), 20_000);
        check(helper, moved == 16_000 && tank.amount() == 84_000, "the Experience Tank filled from it: " + moved + ", " + tank.amount());
        int back = dev.nookworks.experience.Move.transfer(small, large, experience(), 6_000);
        check(helper, back == 6_000 && tank.amount() == 90_000, "and some poured back: " + back + ", " + tank.amount());
        helper.succeed();
    }

    /**
     * Two tanks, 300,000 mB in them: the lower broken drops its item holding its own 256,000 mB, one to a stack, saying so;
     * set down again, it holds them; an empty one broken drops a plain item.
     */
    static void keeps(GameTestHelper helper) {
        List<LargeExperienceTankBlockEntity> tanks = stack(helper, 3, 3, 2);
        insert(pipeAt(helper, new BlockPos(3, 2, 3)), experience(), 300_000);
        helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)), true);
        helper.runAfterDelay(2, () -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                    item -> item.getItem().is(TecItems.LARGE_EXPERIENCE_TANK.get()));
            check(helper, drops.size() == 1, "it drops itself: " + drops.size());
            ItemStack dropped = drops.getFirst().getItem();
            SimpleFluidContent held = dropped.getOrDefault(ModDataComponents.FLUID_CONTENTS.get(), SimpleFluidContent.EMPTY);
            check(helper, held.getAmount() == 256_000 && dropped.getMaxStackSize() == 1, "its item holds its 256,000 mB, one to a stack: " + held.getAmount());
            check(helper, tanks.get(1).amount() == 44_000, "the tank over it keeps its own: " + tanks.get(1).amount());
            List<String> lines = new ArrayList<>();
            dropped.getItem().appendHoverText(dropped, net.minecraft.world.item.Item.TooltipContext.EMPTY,
                    net.minecraft.world.item.component.TooltipDisplay.DEFAULT, line -> lines.add(line.getContents() instanceof TranslatableContents t ? t.getKey() : ""),
                    net.minecraft.world.item.TooltipFlag.NORMAL);
            check(helper, lines.contains("tooltip.nooktech.large_experience_tank.holds") && lines.contains("tooltip.nooktech.large_experience_tank.keeps"),
                    "its tooltip says what it holds and that it keeps it: " + lines);
            drops.getFirst().discard();
            // set down again from that item: what it held poured back
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(new BlockPos(5, 1, 3));
            level.setBlockAndUpdate(at, TecBlocks.LARGE_EXPERIENCE_TANK.get().defaultBlockState());
            LargeExperienceTankBlockEntity placed = (LargeExperienceTankBlockEntity) level.getBlockEntity(at);
            placed.applyComponentsFromItemStack(dropped);
            check(helper, placed.amount() == 256_000, "set down again, it holds them: " + placed.amount());
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(3, 2, 3)), true);
            helper.setBlock(new BlockPos(1, 1, 1), TecBlocks.LARGE_EXPERIENCE_TANK.get());
            helper.getLevel().destroyBlock(helper.absolutePos(new BlockPos(1, 1, 1)), true);
            helper.runAfterDelay(2, () -> {
                long plain = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                        item -> item.getItem().is(TecItems.LARGE_EXPERIENCE_TANK.get()) && !item.getItem().has(ModDataComponents.FLUID_CONTENTS.get())).size();
                check(helper, plain == 1, "an empty one drops a plain item: " + plain);
                helper.succeed();
            });
        });
    }

    /** Four steel ingots and two glass round Nookworks' Experience Tank: a Large Experience Tank. */
    static void recipe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var s = TecItems.STEEL_INGOT.get();
        var g = Items.GLASS;
        var t = ModItems.EXPERIENCE_TANK.get();
        List<ItemStack> grid = new ArrayList<>();
        for (var item : List.of(s, g, s, s, t, s, s, g, s)) {
            grid.add(new ItemStack(item));
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        ItemStack made = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        check(helper, made.is(TecItems.LARGE_EXPERIENCE_TANK.get()), "steel, glass and an Experience Tank make one: " + made);
        helper.succeed();
    }

    /**
     * Nookworks' Recycler takes no Large Experience Tank, as it takes none of Nookworks' own tanks: recycled full, the
     * experience it held was lost with it.
     */
    static void notRecycled(GameTestHelper helper) {
        ItemStack full = new ItemStack(TecItems.LARGE_EXPERIENCE_TANK.get());
        check(helper, RecyclingRecipe.of(full) == null, "no Recycler's entry");
        check(helper, !full.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("nookworks", "recyclable"))), "not in #nookworks:recyclable");
        check(helper, RecyclingRecipe.of(new ItemStack(ModItems.EXPERIENCE_TANK.get())) == null, "as Nookworks' own Experience Tank");
        helper.succeed();
    }
}
