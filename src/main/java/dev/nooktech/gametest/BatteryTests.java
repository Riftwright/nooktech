package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import io.netty.buffer.Unpooled;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.power.BatteryFaceMap;
import dev.nooktech.power.BatteryItem;
import dev.nooktech.power.FaceMode;
import dev.nooktech.power.KeepChargeRecipe;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nookworks.machine.CrusherBlockEntity;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * The batteries as a player meets them: faces kept as the battery's own (so they turn and mirror with it, and few block
 * states), Nookworks' Wrench idiom (a click turns, a sneak-click sets the face), a comparator reading the charge, two
 * Batteries crafted into a Large one keeping their charge, keepers (a bare hand takes them, no blast breaks them), a
 * signal at either half of a Large Battery, claims asked of what it gives, batteries on one line - a cable's or a Utility
 * Pole line - evening out rather than passing power back and forth, none fed its own push, a full one passing power
 * through, the charge said once in its tooltip, and one carried full earning the quest book's judge.
 */
final class BatteryTests {
    static void register() {
        test("battery_faces_turn_and_mirror_with_it", BatteryTests::turnsAndMirrors);
        test("battery_block_states_are_few_and_the_gauge_never_a_terminal", BatteryTests::fewStates);
        test("battery_the_wrench_turns_it_and_a_sneak_click_sets_a_face", BatteryTests::wrench);
        test("battery_a_comparator_reads_its_charge", 60, BatteryTests::comparator);
        test("battery_two_batteries_crafted_into_a_large_one_keep_their_charge", BatteryTests::crafted);
        test("battery_keepers_come_back_to_a_bare_hand_and_stand_a_blast", BatteryTests::keepers);
        test("battery_a_large_ones_upper_half_takes_a_signal", 60, BatteryTests::upperSignal);
        test("battery_a_large_ones_halves_set_a_side_apart", 40, BatteryTests::halvesApart);
        test("battery_gives_nothing_a_claim_keeps_from_its_power", BatteryTests::claims);
        test("battery_two_on_one_line_do_not_pass_power_back_and_forth", 60, BatteryTests::noPingPong);
        test("battery_a_fuller_one_evens_out_an_emptier_one_on_a_line", 60, BatteryTests::evensOut);
        test("battery_a_generator_charges_both_on_one_line", 80, BatteryTests::generatorCharges);
        test("battery_a_large_one_does_not_feed_itself_round_a_cable", 60, BatteryTests::noSelfFeed);
        test("battery_on_a_pole_line_is_not_handed_its_own_push_back", 80, BatteryTests::poleNoSelfFeed);
        test("battery_two_on_a_pole_line_even_out", 60, BatteryTests::poleEvensOut);
        test("battery_a_generator_charges_both_on_a_pole_line", 80, BatteryTests::poleGeneratorCharges);
        test("battery_a_full_one_passes_power_through", 60, BatteryTests::passing);
        test("battery_its_charge_is_said_once_under_its_name", BatteryTests::tooltipOnce);
        test("battery_its_screen_writes_short_figures_as_they_round", BatteryTests::shortFigures);
        test("battery_says_empty_and_then_holding_once_charged", 20, BatteryTests::emptyThenHolding);
        test("battery_its_screen_shows_its_faces_as_the_block_has_them", BatteryTests::screenFaces);
        test("battery_its_item_shows_its_charge_on_its_gauge", 20, BatteryTests::itemGauge);
        test("battery_its_models_wear_one_terminal_a_face", BatteryTests::models);
        test("battery_jade_says_how_long_until_it_is_full_or_empty", 20, BatteryTests::timeLeft);
        test("battery_carried_full_earns_the_quest_books_judge", 80, BatteryTests::carriedFull);
    }

    private static BatteryBlockEntity battery(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, TecBlocks.BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, facing));
        return helper.getBlockEntity(pos, BatteryBlockEntity.class);
    }

    private static BatteryBlockEntity large(GameTestHelper helper, BlockPos lower, Direction facing) {
        BlockState state = TecBlocks.LARGE_BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, facing);
        helper.setBlock(lower, state);
        helper.setBlock(lower.above(), state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        return helper.getBlockEntity(lower, BatteryBlockEntity.class);
    }

    private static void setFace(GameTestHelper helper, BlockPos pos, Direction face, FaceMode mode) {
        helper.setBlock(pos, BatteryBlock.withMode(helper.getBlockState(pos), face, mode));
    }

    private static long stored(BatteryBlockEntity battery) {
        return battery.energy().getAmountAsLong();
    }

    /**
     * Its faces are its own - back, left, right, top, bottom - so a battery turned (a structure set down turned, the
     * Wrench) or mirrored keeps each setting on the face it was set on, and its gauge stays the gauge.
     */
    static void turnsAndMirrors(GameTestHelper helper) {
        BlockState north = TecBlocks.BATTERY.get().defaultBlockState();
        check(helper, BatteryBlock.mode(north, Direction.NORTH) == FaceMode.OFF && BatteryBlock.mode(north, Direction.SOUTH) == FaceMode.OUTPUT
                && BatteryBlock.mode(north, Direction.EAST) == FaceMode.INPUT, "set down: the gauge off, the back out, the rest in");
        // every face different where it can be: left off, right out, top off, bottom in, back out
        BlockState set = BatteryBlock.withMode(BatteryBlock.withMode(BatteryBlock.withMode(north, Direction.EAST, FaceMode.OFF), Direction.WEST,
                FaceMode.OUTPUT), Direction.UP, FaceMode.OFF);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState state = set.setValue(TecMachineBlock.FACING, facing);
            for (Rotation rotation : Rotation.values()) {
                BlockState turned = state.rotate(rotation);
                for (Direction face : Direction.values()) {
                    check(helper, BatteryBlock.mode(turned, rotation.rotate(face)) == BatteryBlock.mode(state, face),
                            "facing " + facing + " turned " + rotation + ", the face " + face + " went to " + rotation.rotate(face) + " with its setting");
                }
            }
            for (Mirror mirror : Mirror.values()) {
                BlockState mirrored = state.mirror(mirror);
                check(helper, mirrored.getValue(TecMachineBlock.FACING) == mirror.mirror(facing), "its front mirrors " + mirror);
                for (Direction face : Direction.values()) {
                    check(helper, BatteryBlock.mode(mirrored, mirror.mirror(face)) == BatteryBlock.mode(state, face),
                            "facing " + facing + " mirrored " + mirror + ", the face " + face + " keeps its setting at " + mirror.mirror(face));
                }
            }
        }
        helper.succeed();
    }

    /**
     * A battery has no lamp property and five face settings of its own, not six by the compass: 4 x 7 x 3^5 states, a
     * Large one twice that. Set down with nothing but its facing (/setblock, a structure), its gauge is no terminal.
     */
    static void fewStates(GameTestHelper helper) {
        int battery = TecBlocks.BATTERY.get().getStateDefinition().getPossibleStates().size();
        int large = TecBlocks.LARGE_BATTERY.get().getStateDefinition().getPossibleStates().size();
        check(helper, battery == 4 * 7 * 243 && large == 2 * battery, "a battery has 6,804 states and a large one 13,608: " + battery + ", " + large);
        check(helper, !TecBlocks.BATTERY.get().defaultBlockState().hasProperty(MachineBlockEntity.RUNNING), "no lamp property");
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, TecBlocks.BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.SOUTH));
        BlockPos at = helper.absolutePos(pos);
        check(helper, helper.getLevel().getCapability(Capabilities.Energy.BLOCK, at, Direction.SOUTH) == null, "its gauge takes nothing in");
        check(helper, BatteryBlock.mode(helper.getBlockState(pos), Direction.NORTH) == FaceMode.OUTPUT, "its back, north, gives out");
        helper.succeed();
    }

    private static UseOnContext click(Player player, GameTestHelper helper, BlockPos pos, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false));
    }

    /**
     * Nookworks' Wrench, as on its pipes: a click turns the battery clockwise, its settings going round with it; a
     * sneak-click goes through the clicked face's three (in, out, off), each wearing the Wrench a point; on the gauge it
     * only says it is the gauge. A Large Battery, which Nookworks' Wrench leaves alone (two-high), turns itself, both
     * halves; a sneak-click sets its face on both.
     */
    static void wrench(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos pos = new BlockPos(1, 1, 1);
        battery(helper, pos, Direction.NORTH);

        player.setShiftKeyDown(false);
        UseOnContext up = click(player, helper, pos, Direction.UP);
        InteractionResult own = helper.getBlockState(pos).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(up.getClickLocation(), Direction.UP, up.getClickedPos(), false));
        check(helper, own == InteractionResult.PASS, "a click is let by for the Wrench to turn it: " + own);
        check(helper, wrench.getItem().useOn(up).consumesAction(), "the Wrench turns it");
        BlockState turned = helper.getBlockState(pos);
        check(helper, turned.getValue(TecMachineBlock.FACING) == Direction.EAST && BatteryBlock.mode(turned, Direction.WEST) == FaceMode.OUTPUT,
                "turned clockwise to face east, its back (out) to the west");
        check(helper, wrench.getDamageValue() == 1, "a turn wears the Wrench a point");

        player.setShiftKeyDown(true);
        // facing east, its left is south
        InteractionResult set = wrench.getItem().onItemUseFirst(wrench, click(player, helper, pos, Direction.SOUTH));
        BlockState now = helper.getBlockState(pos);
        check(helper, set.consumesAction() && now.getValue(TecMachineBlock.FACING) == Direction.EAST
                && now.getValue(BatteryBlock.FACES.get(BatteryBlock.Side.LEFT)) == FaceMode.OUTPUT,
                "a sneak-click sets the face clicked on to its next, in to out, and does not turn it: " + now);
        wrench.getItem().onItemUseFirst(wrench, click(player, helper, pos, Direction.SOUTH));
        check(helper, BatteryBlock.mode(helper.getBlockState(pos), Direction.SOUTH) == FaceMode.OFF, "then off");
        wrench.getItem().onItemUseFirst(wrench, click(player, helper, pos, Direction.SOUTH));
        check(helper, BatteryBlock.mode(helper.getBlockState(pos), Direction.SOUTH) == FaceMode.INPUT, "then in again");
        check(helper, wrench.getDamageValue() == 4, "each wearing the Wrench a point: " + wrench.getDamageValue());
        BlockState before = helper.getBlockState(pos);
        InteractionResult gauge = wrench.getItem().onItemUseFirst(wrench, click(player, helper, pos, Direction.EAST));
        check(helper, gauge.consumesAction() && helper.getBlockState(pos) == before, "the gauge stays the gauge, and it is not turned back");

        BlockPos lower = new BlockPos(4, 1, 1);
        large(helper, lower, Direction.NORTH);
        player.setShiftKeyDown(false);
        UseOnContext top = click(player, helper, lower.above(), Direction.NORTH);
        InteractionResult whole = helper.getBlockState(lower.above()).useItemOn(wrench, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(top.getClickLocation(), Direction.NORTH, top.getClickedPos(), false));
        check(helper, whole.consumesAction() && helper.getBlockState(lower).getValue(TecMachineBlock.FACING) == Direction.EAST
                && helper.getBlockState(lower.above()).getValue(TecMachineBlock.FACING) == Direction.EAST, "a Large Battery turns whole");
        player.setShiftKeyDown(true);
        wrench.getItem().onItemUseFirst(wrench, click(player, helper, lower, Direction.WEST));
        check(helper, BatteryBlock.mode(helper.getBlockState(lower), Direction.WEST) == FaceMode.OFF
                && BatteryBlock.mode(helper.getBlockState(lower.above()), Direction.WEST) == FaceMode.OUTPUT,
                "its back, clicked on the lower half, goes from out to off there alone: each half's terminal its own");
        wrench.getItem().onItemUseFirst(wrench, click(player, helper, lower.above(), Direction.UP));
        check(helper, BatteryBlock.mode(helper.getBlockState(lower.above()), Direction.UP) == FaceMode.OUTPUT
                && BatteryBlock.mode(helper.getBlockState(lower), Direction.UP) == FaceMode.OUTPUT,
                "its top, one face, goes from in to out, kept alike on both halves");
        helper.succeed();
    }

    /** A comparator reads the charge, from either half of a Large Battery: none empty, eight half full, fifteen full. */
    static void comparator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 3);
        BlockPos reader = pos.east();
        BatteryBlockEntity battery = battery(helper, pos, Direction.NORTH);
        setFace(helper, pos, Direction.SOUTH, FaceMode.OFF);
        helper.setBlock(reader, Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        BlockPos lower = new BlockPos(4, 1, 3);
        BlockPos upperReader = lower.above().east();
        BatteryBlockEntity big = large(helper, lower, Direction.NORTH);
        helper.setBlock(lower.east(), Blocks.STONE);
        helper.setBlock(upperReader, Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        battery.energy().set(BatteryBlockEntity.CAPACITY / 2);
        big.energy().set(BatteryBlockEntity.LARGE_CAPACITY / 2);
        helper.runAfterDelay(10, () -> {
            check(helper, battery.comparatorSignal() == 8, "half a billion of a billion reads 8: " + battery.comparatorSignal());
            check(helper, helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal() == 8, "the comparator beside it reads 8");
            check(helper, helper.getBlockEntity(upperReader, ComparatorBlockEntity.class).getOutputSignal() == 8,
                    "a comparator at a Large Battery's upper half reads its store");
            battery.energy().set(BatteryBlockEntity.CAPACITY);
            big.energy().set(1);
        });
        helper.runAfterDelay(20, () -> {
            check(helper, helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal() == 15, "full reads 15");
            check(helper, helper.getBlockEntity(upperReader, ComparatorBlockEntity.class).getOutputSignal() == 1, "any charge at all reads 1");
            battery.energy().set(0);
        });
        helper.runAfterDelay(30, () -> {
            check(helper, helper.getBlockEntity(reader, ComparatorBlockEntity.class).getOutputSignal() == 0, "empty reads nothing");
            helper.succeed();
        });
    }

    private static ItemStack charged(int charge) {
        ItemStack stack = new ItemStack(TecItems.BATTERY.get());
        if (charge > 0) {
            stack.set(ModDataComponents.HELD_ENERGY.get(), charge);
        }
        return stack;
    }

    /**
     * Two Batteries crafted into a Large Battery bring their charge with them, added up (two full ones are exactly a full
     * Large Battery); empty ones make an empty one, as a vanilla shaped recipe would.
     */
    static void crafted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var recipe = level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, NookTech.id("large_battery")));
        check(helper, recipe.isPresent() && recipe.get().value() instanceof KeepChargeRecipe, "the Large Battery's recipe keeps charge");
        CraftingInput input = CraftingInput.of(1, 3, List.of(charged(300_000_000), new ItemStack(Items.REDSTONE_BLOCK), charged(500_000_000)));
        var found = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        check(helper, found.isPresent() && found.get().value() instanceof KeepChargeRecipe, "charged Batteries make it");
        ItemStack made = found.get().value().assemble(input);
        check(helper, made.is(TecItems.LARGE_BATTERY.get()) && BatteryItem.charge(made) == 800_000_000,
                "it holds the 300 and 500 million they held: " + BatteryItem.charge(made));
        CraftingInput full = CraftingInput.of(1, 3, List.of(charged(BatteryBlockEntity.CAPACITY), new ItemStack(Items.REDSTONE_BLOCK),
                charged(BatteryBlockEntity.CAPACITY)));
        check(helper, BatteryItem.charge(found.get().value().assemble(full)) == BatteryBlockEntity.LARGE_CAPACITY, "two full ones fill it");
        CraftingInput empty = CraftingInput.of(1, 3, List.of(charged(0), new ItemStack(Items.REDSTONE_BLOCK), charged(0)));
        ItemStack bare = found.get().value().assemble(empty);
        check(helper, bare.is(TecItems.LARGE_BATTERY.get()) && !bare.has(ModDataComponents.HELD_ENERGY.get()), "empty ones make an empty one");
        // sent to a client (JEI, the recipe book) and read back, it is still the same recipe
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        KeepChargeRecipe.SERIALIZER.get().streamCodec().encode(buf, (ShapedRecipe) found.get().value());
        ShapedRecipe back = KeepChargeRecipe.SERIALIZER.get().streamCodec().decode(buf);
        check(helper, back instanceof KeepChargeRecipe && back.getWidth() == 1 && back.getHeight() == 3 && BatteryItem.charge(back.assemble(input)) == 800_000_000,
                "and it goes over the network as itself, a shaped recipe one wide and three high");
        helper.succeed();
    }

    private static void breakByHand(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.destroyBlock(helper.absolutePos(pos));
    }

    private static int droppedWith(GameTestHelper helper, BlockPos pos, int charge) {
        return (int) helper.getEntities(EntityTypes.ITEM, pos, 2.5).stream()
                .filter(item -> Integer.valueOf(charge).equals(item.getItem().get(ModDataComponents.HELD_ENERGY.get()))).count();
    }

    /**
     * Keepers, as Nookworks' tanks are: a bare hand takes a Battery and a Large Battery (by either half) up with their
     * charge, no explosion breaks them, and their loot has no explosion's chance in it.
     */
    static void keepers(GameTestHelper helper) {
        BlockPos single = new BlockPos(1, 1, 1);
        battery(helper, single, Direction.NORTH).energy().set(500_000_000);
        BlockPos fromTop = new BlockPos(5, 1, 1);
        large(helper, fromTop, Direction.NORTH).energy().set(700_000_000);
        BlockPos fromFoot = new BlockPos(1, 1, 5);
        large(helper, fromFoot, Direction.NORTH).energy().set(900_000_000);
        for (BlockState state : List.of(TecBlocks.BATTERY.get().defaultBlockState(), TecBlocks.LARGE_BATTERY.get().defaultBlockState())) {
            check(helper, state.getBlock().getExplosionResistance() >= ModBlocks.KEEPER_BLAST_RESISTANCE, state.getBlock() + " stands any explosion");
        }
        // what a creeper's blast would roll for its drop, many times over: it always drops, with its charge
        BlockPos blasted = new BlockPos(5, 1, 5);
        large(helper, blasted, Direction.NORTH).energy().set(300_000_000);
        BlockPos at = helper.absolutePos(blasted);
        for (int i = 0; i < 30; i++) {
            LootParams.Builder params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at))
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY).withParameter(LootContextParams.EXPLOSION_RADIUS, 3.0F)
                    .withOptionalParameter(LootContextParams.BLOCK_ENTITY, helper.getLevel().getBlockEntity(at));
            List<ItemStack> drops = helper.getBlockState(blasted).getDrops(params);
            check(helper, drops.size() == 1 && BatteryItem.charge(drops.get(0)) == 300_000_000, "a blast's roll keeps it: " + drops);
        }
        helper.getLevel().explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 0.5, 3.0F, Level.ExplosionInteraction.MOB);
        check(helper, helper.getBlockState(blasted).is(TecBlocks.LARGE_BATTERY.get()) && helper.getBlockState(blasted.above()).is(TecBlocks.LARGE_BATTERY.get()),
                "a creeper's blast beside it leaves it standing");

        breakByHand(helper, single);
        breakByHand(helper, fromTop.above());
        breakByHand(helper, fromFoot);
        check(helper, helper.getBlockState(single).isAir() && helper.getBlockState(fromTop).isAir() && helper.getBlockState(fromFoot.above()).isAir(),
                "all three broken");
        check(helper, droppedWith(helper, single, 500_000_000) == 1, "a Battery broken by hand comes back with its charge");
        check(helper, droppedWith(helper, fromTop, 700_000_000) == 1, "a Large Battery broken by hand at its top comes back with its charge");
        check(helper, droppedWith(helper, fromFoot, 900_000_000) == 1, "and broken at its foot, the same");
        helper.succeed();
    }

    /**
     * A Large Battery is one machine two blocks high: a signal beside its upper half alone (a redstone block, which powers
     * no block it touches through) stops it as well as one beside its lower half.
     */
    static void upperSignal(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 1, 2);
        BatteryBlockEntity battery = large(helper, lower, Direction.NORTH);
        battery.energy().set(500_000_000);
        battery.setRedstoneMode(RedstoneMode.WITHOUT_SIGNAL);
        BlockPos crusher = lower.south();
        helper.setBlock(crusher, ModBlocks.CRUSHER.get());
        helper.setBlock(lower.above().west(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            check(helper, battery.machineStatus() == TecStatus.REDSTONE, "the signal at its top stops it: " + battery.machineStatus());
            check(helper, helper.getBlockEntity(crusher, CrusherBlockEntity.class).energyStored() == 0, "and it gives nothing out");
            helper.setBlock(lower.above().west(), Blocks.AIR);
        });
        helper.succeedWhen(() -> check(helper, helper.getBlockEntity(crusher, CrusherBlockEntity.class).energyStored() > 0,
                "with the signal gone it gives out again"));
    }

    /**
     * What a battery gives is asked of claims as Nookworks' Generator asks, the battery giving it: a stranger's machine set
     * against its output face, or reached by a cable a stranger laid against it, gets nothing where the battery's owner
     * has a claim the stranger could not break into; its owner's own machine gets its power. (A stand-in claim mod for the
     * asking: it refuses the battery's cells to all but the battery's owner.)
     */
    static void claims(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        BlockPos direct = new BlockPos(1, 1, 2);
        BlockPos cabled = new BlockPos(4, 1, 2);
        List<BlockPos> claimed = List.of(helper.absolutePos(direct), helper.absolutePos(cabled));
        Consumer<BreakBlockEvent> claim = event -> {
            if (claimed.contains(event.getPos()) && (event.getPlayer() == null || !owner.equals(event.getPlayer().getUUID()))) {
                event.setCanceled(true);
            }
        };
        // facing north, each gives out at its back (south): straight into a crusher, and along a cable into one
        List<BatteryBlockEntity> batteries = new ArrayList<>();
        for (BlockPos pos : List.of(direct, cabled)) {
            BatteryBlockEntity battery = battery(helper, pos, Direction.NORTH);
            battery.energy().set(500_000_000);
            battery.setOwner(owner);
            batteries.add(battery);
        }
        helper.setBlock(direct.south(), ModBlocks.CRUSHER.get());
        helper.setBlock(cabled.south(2), ModBlocks.CRUSHER.get());
        place(helper, cabled.south(), ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        List<CrusherBlockEntity> crushers = List.of(helper.getBlockEntity(direct.south(), CrusherBlockEntity.class),
                helper.getBlockEntity(cabled.south(2), CrusherBlockEntity.class));
        crushers.forEach(crusher -> crusher.setOwner(stranger));
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, claim);
        try {
            for (int i = 0; i < 2; i++) {
                BlockPos pos = i == 0 ? direct : cabled;
                BatteryBlockEntity.serverTick(level, helper.absolutePos(pos), helper.getBlockState(pos), batteries.get(i));
                check(helper, crushers.get(i).energyStored() == 0, (i == 0 ? "a stranger's machine against it" : "a stranger's machine down a cable")
                        + " gets nothing across its owner's claim");
                crushers.get(i).setOwner(owner);
                BatteryBlockEntity.serverTick(level, helper.absolutePos(pos), helper.getBlockState(pos), batteries.get(i));
                check(helper, crushers.get(i).energyStored() > 0, "its owner's gets its power");
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.succeed();
    }

    /**
     * The usual bank: two batteries, each with an input and an output face on one cable line (A at x 2, B at x 4, both
     * facing north: backs out into the line at z 2, sides in from cables at z 1). Returns their block entities.
     */
    private static List<BatteryBlockEntity> bank(GameTestHelper helper, int a, int b) {
        BatteryBlockEntity first = battery(helper, new BlockPos(2, 1, 1), Direction.NORTH);
        BatteryBlockEntity second = battery(helper, new BlockPos(4, 1, 1), Direction.NORTH);
        first.energy().set(a);
        second.energy().set(b);
        for (BlockPos cable : List.of(new BlockPos(1, 1, 1), new BlockPos(1, 1, 2), new BlockPos(2, 1, 2), new BlockPos(3, 1, 2),
                new BlockPos(3, 1, 1), new BlockPos(4, 1, 2), new BlockPos(5, 1, 2))) {
            place(helper, cable, ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        }
        return List.of(first, second);
    }

    /** Two as full as each other on one line, with nothing else on it, hand each other nothing (they once swapped 4,000 FE/t). */
    static void noPingPong(GameTestHelper helper) {
        List<BatteryBlockEntity> bank = bank(helper, 500_000_000, 500_000_000);
        helper.runAfterDelay(20, () -> {
            for (BatteryBlockEntity battery : bank) {
                check(helper, battery.lastIn() == 0 && battery.lastOut() == 0 && stored(battery) == 500_000_000,
                        "neither takes from the other: in " + battery.lastIn() + ", out " + battery.lastOut() + ", " + stored(battery));
            }
            helper.succeed();
        });
    }

    /** A fuller one tops an emptier one up, losing what that one gains; the emptier gives the fuller nothing. */
    static void evensOut(GameTestHelper helper) {
        List<BatteryBlockEntity> bank = bank(helper, 600_000_000, 200_000_000);
        helper.runAfterDelay(20, () -> {
            BatteryBlockEntity full = bank.get(0);
            BatteryBlockEntity low = bank.get(1);
            check(helper, stored(low) > 200_000_000 && stored(full) + stored(low) == 800_000_000,
                    "the emptier takes from the fuller, nothing lost: " + stored(full) + ", " + stored(low));
            check(helper, full.lastIn() == 0 && low.lastOut() == 0, "and nothing goes back");
            helper.succeed();
        });
    }

    /**
     * A generator on the line, set down after the batteries (so it is ticked after them, as the bank's own pushes once
     * filled both batteries' allowance first and the generator's was refused), charges them both.
     */
    static void generatorCharges(GameTestHelper helper) {
        List<BatteryBlockEntity> bank = bank(helper, 500_000_000, 500_000_000);
        helper.setBlock(new BlockPos(1, 1, 3), ModBlocks.CREATIVE_GENERATOR.get());
        helper.runAfterDelay(40, () -> {
            for (BatteryBlockEntity battery : bank) {
                check(helper, stored(battery) > 500_000_000 + 40 * 3_000, "the generator charges each: " + stored(battery));
            }
            helper.succeed();
        });
    }

    /**
     * A Large Battery giving out at its top into a cable that runs round to its own input side takes none of it back:
     * nothing moves.
     */
    static void noSelfFeed(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 1, 3);
        BatteryBlockEntity battery = large(helper, lower, Direction.NORTH);
        setFace(helper, lower, Direction.UP, FaceMode.OUTPUT);
        setFace(helper, lower.above(), Direction.UP, FaceMode.OUTPUT);
        setFace(helper, lower, Direction.SOUTH, FaceMode.OFF);
        setFace(helper, lower.above(), Direction.SOUTH, FaceMode.OFF);
        battery.energy().set(500_000_000);
        // over its top and down its east side - its left, taking in
        for (BlockPos cable : List.of(lower.above(2), lower.above(2).east(), lower.above().east(), lower.east())) {
            place(helper, cable, ModBlocks.ENERGY_CABLE.get().defaultBlockState());
        }
        helper.runAfterDelay(20, () -> {
            check(helper, battery.lastIn() == 0 && battery.lastOut() == 0 && stored(battery) == 500_000_000,
                    "it feeds nothing to itself: in " + battery.lastIn() + ", out " + battery.lastOut() + ", " + stored(battery));
            helper.succeed();
        });
    }

    private static UtilityPoleBlockEntity pole(GameTestHelper helper, BlockPos pos) {
        place(helper, pos, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        return helper.getBlockEntity(pos, UtilityPoleBlockEntity.class);
    }

    private static void wire(GameTestHelper helper, BlockPos a, BlockPos b) {
        check(helper, helper.getBlockEntity(a, UtilityPoleBlockEntity.class).connect(helper.getBlockEntity(b, UtilityPoleBlockEntity.class))
                == UtilityPoleBlockEntity.Tie.TIED, "a wire should be tied from " + a + " to " + b);
    }

    /**
     * A battery buffering a Utility Pole line as one is set down - a pole on its top (taking in), a pole against its back
     * (giving out) - with a Creative Generator's pole further along: it charges at the line's rate and says so. Its push
     * was kept in the pole at its back for the line's next turn and given back down the pole on its top - the line
     * walked from the pole at its back, so its store came first - and it passed its own 2,000 FE round for good, said it
     * passed power through, and the generator's pole stayed full.
     */
    static void poleNoSelfFeed(GameTestHelper helper) {
        BatteryBlockEntity battery = battery(helper, new BlockPos(2, 1, 2), Direction.NORTH);
        battery.energy().set(500_000_000);
        BlockPos back = new BlockPos(2, 1, 3);
        BlockPos top = new BlockPos(2, 2, 2);
        BlockPos far = new BlockPos(5, 1, 5);
        pole(helper, back); // the first pole set down ticks first: the line is walked from it
        pole(helper, top);
        pole(helper, far);
        wire(helper, back, top);
        wire(helper, top, far);
        helper.setBlock(far.east(), ModBlocks.CREATIVE_GENERATOR.get());
        long[] at = new long[1];
        helper.runAfterDelay(30, () -> at[0] = stored(battery));
        helper.runAfterDelay(50, () -> {
            long per = (stored(battery) - at[0]) / 20;
            check(helper, per >= UtilityPoleBlockEntity.RATE - 100, "it takes the generator's power at the line's rate: " + per + " FE/t");
            check(helper, battery.lastOut() == 0 && battery.machineStatus() == TecStatus.CHARGING,
                    "and gives none round to itself: out " + battery.lastOut() + ", " + battery.machineStatus());
            check(helper, helper.getBlockEntity(back, UtilityPoleBlockEntity.class).lastIn() == 0, "the pole at its back takes none of its push");
            helper.succeed();
        });
    }

    /**
     * Two batteries, each with a pole on its top and one against its back, on one pole line: the fuller tops the emptier
     * up, losing what that one gains, and the emptier gives the fuller nothing (kept for the line's next turn, their
     * pushes went into each other's tops, or each its own, at the full rate, and nothing evened out).
     */
    static void poleEvensOut(GameTestHelper helper) {
        List<BatteryBlockEntity> bank = poleBank(helper, 600_000_000, 200_000_000);
        helper.runAfterDelay(20, () -> {
            BatteryBlockEntity full = bank.get(0);
            BatteryBlockEntity low = bank.get(1);
            check(helper, stored(low) > 200_000_000 + 10 * UtilityPoleBlockEntity.RATE && stored(full) + stored(low) == 800_000_000,
                    "the emptier takes from the fuller, nothing lost: " + stored(full) + ", " + stored(low));
            check(helper, full.lastIn() == 0 && low.lastOut() == 0, "and nothing goes back: in " + full.lastIn() + ", out " + low.lastOut());
            helper.succeed();
        });
    }

    /**
     * Two batteries as full as each other on one pole line, and a Creative Generator's pole on it walked after theirs:
     * the generator charges both, and they stay as full as each other (their pushes, kept in their poles, filled the
     * line's room first and the generator's pole stayed full).
     */
    static void poleGeneratorCharges(GameTestHelper helper) {
        List<BatteryBlockEntity> bank = poleBank(helper, 500_000_000, 500_000_000);
        BlockPos generatorPole = new BlockPos(5, 1, 5);
        pole(helper, generatorPole);
        wire(helper, new BlockPos(5, 1, 2), generatorPole);
        helper.setBlock(generatorPole.west(), ModBlocks.CREATIVE_GENERATOR.get());
        helper.runAfterDelay(40, () -> {
            BatteryBlockEntity a = bank.get(0);
            BatteryBlockEntity b = bank.get(1);
            long gained = stored(a) + stored(b) - 1_000_000_000L;
            check(helper, gained >= 30L * UtilityPoleBlockEntity.RATE, "the generator's power gets in: " + gained + " FE in 40 ticks");
            check(helper, stored(a) > 500_000_000 + 10 * UtilityPoleBlockEntity.RATE && stored(b) > 500_000_000 + 10 * UtilityPoleBlockEntity.RATE,
                    "it charges each: " + stored(a) + ", " + stored(b));
            check(helper, Math.abs(stored(a) - stored(b)) <= 2 * UtilityPoleBlockEntity.RATE, "and they stay even: " + stored(a) + ", " + stored(b));
            helper.succeed();
        });
    }

    /**
     * Two batteries on a pole line, each as one is set down with a pole on its top and one against its back (A at x 1, B
     * at x 5, both facing north), the poles wired back, top, top, back - the line walked from A's back pole, set down
     * first. Returns their block entities.
     */
    private static List<BatteryBlockEntity> poleBank(GameTestHelper helper, int a, int b) {
        BatteryBlockEntity first = battery(helper, new BlockPos(1, 1, 1), Direction.NORTH);
        BatteryBlockEntity second = battery(helper, new BlockPos(5, 1, 1), Direction.NORTH);
        first.energy().set(a);
        second.energy().set(b);
        List<BlockPos> poles = List.of(new BlockPos(1, 1, 2), new BlockPos(1, 2, 1), new BlockPos(5, 2, 1), new BlockPos(5, 1, 2));
        for (BlockPos pos : poles) {
            pole(helper, pos);
        }
        for (int i = 0; i + 1 < poles.size(); i++) {
            wire(helper, poles.get(i), poles.get(i + 1));
        }
        return List.of(first, second);
    }

    /**
     * A full battery between a generator and what draws on it takes in as much as it gives out: it says it is passing
     * power through (not that nothing moves), and its screen gets both figures.
     */
    static void passing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 3);
        BatteryBlockEntity battery = battery(helper, pos, Direction.NORTH);
        battery.energy().set(BatteryBlockEntity.CAPACITY);
        // an empty battery against its back, its right side to it, taking in (a battery set face to face is charged outright)
        BatteryBlockEntity sink = battery(helper, pos.south(), Direction.EAST);
        helper.setBlock(pos.west(), ModBlocks.CREATIVE_GENERATOR.get());
        helper.runAfterDelay(10, () -> {
            check(helper, battery.machineStatus() == TecStatus.PASSING, "it says it passes power through: " + battery.machineStatus());
            check(helper, battery.lastIn() == BatteryBlockEntity.RATE && battery.lastOut() == BatteryBlockEntity.RATE
                    && battery.guiEnergyRate() == 0 && battery.guiExtra() == BatteryBlockEntity.RATE,
                    "4,000 in and 4,000 out, both told to its screen: " + battery.lastIn() + ", " + battery.lastOut());
            check(helper, sink.machineStatus() == TecStatus.CHARGING, "what it gives charges the one behind it outright");
            helper.succeed();
        });
    }

    /**
     * Jade says how long a battery takes to fill or to run down at the rate it moves now: one charging from a Creative
     * Generator beside it, full in so long; a full one giving to another behind it, empty in so long; one standing idle,
     * neither.
     */
    static void timeLeft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        BatteryBlockEntity filling = battery(helper, pos, Direction.NORTH);
        helper.setBlock(pos.west(), ModBlocks.CREATIVE_GENERATOR.get());
        BlockPos at = new BlockPos(4, 1, 1);
        BatteryBlockEntity emptying = battery(helper, at, Direction.NORTH);
        emptying.energy().set(BatteryBlockEntity.CAPACITY);
        battery(helper, at.south(), Direction.EAST); // its right side to the full one's back, taking in
        BatteryBlockEntity idle = battery(helper, new BlockPos(1, 1, 5), Direction.NORTH);
        idle.energy().set(BatteryBlockEntity.CAPACITY / 2);
        helper.runAfterDelay(10, () -> {
            long room = BatteryBlockEntity.CAPACITY - filling.energy().getAmountAsLong();
            check(helper, TecText.duration(Math.ceilDiv(room, filling.lastIn() - filling.lastOut())).equals(said(filling, "gui.nooktech.battery.full_in")),
                    "a charging battery says when it is full: " + said(filling, "gui.nooktech.battery.full_in"));
            long left = emptying.energy().getAmountAsLong();
            check(helper, TecText.duration(Math.ceilDiv(left, emptying.lastOut() - emptying.lastIn())).equals(said(emptying, "gui.nooktech.battery.empty_in")),
                    "a discharging one when it is empty: " + said(emptying, "gui.nooktech.battery.empty_in"));
            check(helper, said(idle, "gui.nooktech.battery.full_in") == null && said(idle, "gui.nooktech.battery.empty_in") == null,
                    "an idle one neither");
            helper.succeed();
        });
    }

    /** The time Jade's line {@code key} says of {@code battery} (TecText#duration's), or null for no such line. */
    private static @Nullable Object said(BatteryBlockEntity battery, String key) {
        List<Component> lines = new ArrayList<>();
        battery.readout(lines::add);
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents t && t.getKey().equals(key)) {
                return t.getArgs()[0];
            }
        }
        return null;
    }

    private static Component line(String key) {
        return Component.translatable(key);
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(l -> l.getContents() instanceof TranslatableContents t ? t.getKey() : l.getString()).toList();
    }

    /**
     * A charged battery's tooltip says its charge once - its own line, of its capacity, in place of Nookworks' line for
     * any machine's item - under its hint, whichever order the two mods' lines came in; an empty one says it too.
     */
    static void tooltipOnce(GameTestHelper helper) {
        ItemStack stack = charged(500_000_000);
        String name = "item.nooktech.battery";
        String held = "tooltip.nookworks.held_energy";
        String hint = "tooltip.nooktech.hint.battery";
        String charge = "tooltip.nooktech.battery.charge";
        List<Component> lines = new ArrayList<>(List.of(line(name), line(hint), line(held)));
        BatteryItem.chargeLine(lines, stack);
        check(helper, keys(lines).equals(List.of(name, hint, charge)), "said once, under the hint: " + keys(lines));
        lines = new ArrayList<>(List.of(line(name), line(held), line(hint)));
        BatteryItem.chargeLine(lines, stack);
        check(helper, keys(lines).equals(List.of(name, hint, charge)), "whichever order the lines came in: " + keys(lines));
        lines = new ArrayList<>(List.of(line(name), line(hint)));
        BatteryItem.chargeLine(lines, charged(0));
        check(helper, keys(lines).equals(List.of(name, hint, charge)), "empty too: " + keys(lines));
        helper.succeed();
    }

    /**
     * A figure too long for the battery's screen is written short as it rounds: just short of a billion is 1.00G (it
     * read "1000M" while the battery passed power through), two billion 2.00G.
     */
    static void shortFigures(GameTestHelper helper) {
        String[][] cases = {{"9999", "9,999"}, {"10000", "10.0k"}, {"99960", "100k"}, {"999999", "1.00M"}, {"10400000", "10.4M"},
                {"999996000", "1.00G"}, {"2000000000", "2.00G"}};
        for (String[] c : cases) {
            String got = TecText.shortNumber(Long.parseLong(c[0])).getString();
            check(helper, got.equals(c[1]), c[0] + " should read " + c[1] + ", not " + got);
        }
        helper.succeed();
    }

    /**
     * An empty battery says it is empty, not that it holds its charge; charged and idle, it holds its charge (it said so
     * at nought FE).
     */
    static void emptyThenHolding(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        BatteryBlockEntity battery = battery(helper, pos, Direction.NORTH);
        helper.runAfterDelay(3, () -> {
            check(helper, battery.machineStatus() == TecStatus.EMPTY, "a fresh battery says it is empty: " + battery.machineStatus());
            battery.energy().set(BatteryBlockEntity.CAPACITY / 4);
        });
        helper.runAfterDelay(8, () -> {
            check(helper, battery.machineStatus() == TecStatus.HOLDING, "charged and idle, it holds its charge: " + battery.machineStatus());
            helper.succeed();
        });
    }

    private static BatteryFaceMap.Cell cell(BatteryBlock.Side side) {
        return BatteryFaceMap.CELLS.stream().filter(c -> c.side() == side).findFirst().orElseThrow();
    }

    /**
     * Its screen shows its faces beside its gauge (BatteryFaceMap): the box unfolded round the front as one standing at
     * the gauge sees it, every cell inside the bay and clear of the others, of the bar and of the figures left of them.
     * The client is told where the battery stands with the screen, so the cells read its faces off the block: each the
     * face that looks the way its cell says, taking in, giving out or off as the block does - a Large Battery's from the
     * half each cell is on, a side for each half, its top and bottom one each.
     */
    static void screenFaces(GameTestHelper helper) {
        TecLayout layout = TecLayout.BATTERY;
        int barEnd = layout.gaugeX() + BatteryFaceMap.room(layout.gaugeX());
        int[] bar = {layout.gaugeX() - 12, layout.gaugeY(), barEnd, layout.gaugeY() + 16};
        List<String> wrong = new ArrayList<>();
        List<int[]> boxes = new ArrayList<>();
        for (BatteryFaceMap.Cell c : BatteryFaceMap.CELLS) {
            int[] box = {c.x(), c.y(), c.x() + BatteryFaceMap.CELL, c.y() + BatteryFaceMap.CELL};
            if (box[0] < 6 || box[2] > TecLayout.WIDTH - 6 || box[1] < TecLayout.BAY_TOP + 1 || box[3] > TecLayout.BAY_BOTTOM - 1) {
                wrong.add(c + " out of the bay");
            }
            if (box[0] < barEnd + BatteryFaceMap.GAP || overlaps(box, bar)) {
                wrong.add(c + " on the bar or the figures");
            }
            for (int[] other : boxes) {
                if (overlaps(box, other)) {
                    wrong.add(c + " on another cell");
                }
            }
            boxes.add(box);
        }
        // a Large Battery's: four rows, each side a cell for each half, in the bay and clear as well
        List<int[]> tallBoxes = new ArrayList<>();
        for (BatteryFaceMap.Cell c : BatteryFaceMap.TALL_CELLS) {
            int[] box = {c.x(), c.y(), c.x() + BatteryFaceMap.CELL, c.y() + BatteryFaceMap.CELL};
            if (box[0] < 6 || box[2] > TecLayout.WIDTH - 6 || box[1] < TecLayout.BAY_TOP + 1 || box[3] > TecLayout.BAY_BOTTOM - 1) {
                wrong.add("tall " + c + " out of the bay");
            }
            if (box[0] < barEnd + BatteryFaceMap.GAP || overlaps(box, bar)) {
                wrong.add("tall " + c + " on the bar or the figures");
            }
            for (int[] other : tallBoxes) {
                if (overlaps(box, other)) {
                    wrong.add("tall " + c + " on another cell");
                }
            }
            tallBoxes.add(box);
        }
        check(helper, wrong.isEmpty(), "the faces laid out wrong: " + wrong);
        check(helper, BatteryFaceMap.TALL_CELLS.size() == 10 && BatteryFaceMap.TALL_CELLS.stream().filter(c -> c.side() == BatteryBlock.Side.BACK).count() == 2,
                "a Large Battery's: its top and bottom, and each side and the front for each half");
        check(helper, BatteryFaceMap.CELLS.size() == 6 && BatteryFaceMap.CELLS.stream().filter(c -> c.side() == null).count() == 1,
                "a cell for each of its five faces and one for its gauge");
        BatteryFaceMap.Cell front = cell(null);
        BatteryFaceMap.Cell left = cell(BatteryBlock.Side.LEFT);
        BatteryFaceMap.Cell right = cell(BatteryBlock.Side.RIGHT);
        BatteryFaceMap.Cell back = cell(BatteryBlock.Side.BACK);
        BatteryFaceMap.Cell top = cell(BatteryBlock.Side.TOP);
        BatteryFaceMap.Cell bottom = cell(BatteryBlock.Side.BOTTOM);
        check(helper, left.x() < front.x() && front.x() < right.x() && right.x() < back.x() && left.y() == front.y() && right.y() == front.y()
                && back.y() == front.y() && top.x() == front.x() && top.y() < front.y() && bottom.x() == front.x() && bottom.y() > front.y(),
                "unfolded round the front: left, front, right and back in a row, the top over the front, the bottom under it");

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = new BlockPos(2, 1, 2);
        battery(helper, pos, Direction.EAST);
        setFace(helper, pos, BatteryBlock.Side.BACK.toward(Direction.EAST), FaceMode.OFF);
        setFace(helper, pos, BatteryBlock.Side.LEFT.toward(Direction.EAST), FaceMode.OUTPUT);
        setFace(helper, pos, Direction.UP, FaceMode.OFF);
        setFace(helper, pos, Direction.DOWN, FaceMode.OUTPUT);
        BlockPos lower = new BlockPos(5, 1, 2);
        large(helper, lower, Direction.WEST);
        for (BlockPos half : List.of(lower, lower.above())) {
            setFace(helper, half, Direction.UP, FaceMode.OUTPUT);
        }
        // its back set apart: off on the upper half, giving out (as set down) on the lower
        setFace(helper, lower.above(), BatteryBlock.Side.BACK.toward(Direction.WEST), FaceMode.OFF);
        for (BlockPos at : List.of(pos, lower)) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            TecMachineMenu.write(buf, layout, helper.absolutePos(at));
            TecMachineMenu menu = TecMachineMenu.client(0, player.getInventory(), buf);
            check(helper, menu.layout() == layout && helper.absolutePos(at).equals(menu.pos()), "the client knows where the battery stands");
            BlockState state = helper.getLevel().getBlockState(menu.pos());
            Direction facing = state.getValue(TecMachineBlock.FACING);
            boolean tall = state.getBlock() instanceof LargeBatteryBlock;
            for (BatteryFaceMap.Cell c : BatteryFaceMap.cells(tall)) {
                BlockPos block = c.half() == DoubleBlockHalf.UPPER ? menu.pos().above() : menu.pos();
                BlockState shownOn = helper.getLevel().getBlockState(block);
                Direction toward = c.toward(facing);
                FaceMode shown = BatteryBlock.mode(shownOn, c.side());
                FaceMode works = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, block, toward) == null ? FaceMode.OFF
                        : BatteryBlock.mode(shownOn, toward);
                check(helper, shown == works, at + ": the cell of " + c.side() + " (" + c.half() + ") shows " + shown + ", the face to the "
                        + toward + " works " + works);
            }
        }
        check(helper, BatteryBlock.mode(helper.getBlockState(lower), BatteryBlock.Side.TOP) == FaceMode.OUTPUT
                && BatteryBlock.mode(helper.getBlockState(lower.above()), Direction.UP) == FaceMode.OUTPUT,
                "a Large Battery's lower half carries its top's setting, which its upper half wears");
        check(helper, BatteryBlock.mode(helper.getBlockState(lower.above()), BatteryBlock.Side.BACK) == FaceMode.OFF
                && BatteryBlock.mode(helper.getBlockState(lower), BatteryBlock.Side.BACK) == FaceMode.OUTPUT,
                "its back shown apart on each half: off above, giving out below");
        check(helper, BatteryBlock.mode(helper.getBlockState(pos), BatteryBlock.Side.LEFT) == FaceMode.OUTPUT
                && BatteryBlock.mode(helper.getBlockState(pos), BatteryBlock.Side.BACK) == FaceMode.OFF, "the faces set are the ones shown");
        helper.succeed();
    }

    /**
     * A Large Battery's side is set on each half apart (the user, 2026-12-04): its back giving out on the upper half while
     * the lower half's takes in - a Battery against the upper back is charged, a generator against the lower back charges
     * it, each half's terminal answering for itself.
     */
    static void halvesApart(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 1, 3);
        BlockPos upper = lower.above();
        BatteryBlockEntity battery = large(helper, lower, Direction.NORTH);
        setFace(helper, lower, Direction.SOUTH, FaceMode.INPUT);
        battery.energy().set(500_000_000);
        check(helper, BatteryBlock.mode(helper.getBlockState(upper), Direction.SOUTH) == FaceMode.OUTPUT
                && BatteryBlock.mode(helper.getBlockState(lower), Direction.SOUTH) == FaceMode.INPUT, "the back out above, in below");
        var level = helper.getLevel();
        var above = level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(upper), Direction.SOUTH);
        var below = level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(lower), Direction.SOUTH);
        check(helper, above != null && below != null, "both halves' backs are terminals");
        // the faces where its halves meet are no terminals; asked of no face, its lower half answers alone, so a meter
        // going round both counts its store once; one handler a way, not one a lookup (the 2026-12-04 review)
        check(helper, level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(lower), Direction.UP) == null
                && level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(upper), Direction.DOWN) == null,
                "the faces where its halves meet are no terminals");
        check(helper, level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(upper), null) == null
                && level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(lower), null) != null,
                "asked of no face, its lower half alone answers");
        var east = battery.face(helper.getBlockState(lower), Direction.EAST);
        check(helper, east != null && east == battery.face(helper.getBlockState(lower), Direction.WEST)
                && east == battery.face(helper.getBlockState(upper), Direction.EAST), "one handler taking in, whichever face asks");
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            check(helper, above.insert(1000, tx) == 0 && above.extract(1000, tx) > 0, "the upper back gives out and takes nothing in");
            check(helper, below.extract(1000, tx) == 0 && below.insert(1000, tx) > 0, "the lower back takes in and gives nothing out");
        }
        // an empty Battery against the upper back, its right side to it (taking in); a generator against the lower back
        BatteryBlockEntity sink = battery(helper, upper.south(), Direction.EAST);
        setFace(helper, upper.south(), Direction.DOWN, FaceMode.OFF); // the generator below it charges the large one alone
        helper.setBlock(lower.south(), ModBlocks.CREATIVE_GENERATOR.get());
        helper.runAfterDelay(10, () -> {
            check(helper, stored(sink) > 0, "the upper back charged the Battery against it: " + stored(sink));
            check(helper, battery.lastIn() > 0, "the generator against the lower back charged it: in " + battery.lastIn());
            // a handler kept past its battery's breaking moves nothing (its store went with the item)
            helper.setBlock(upper, Blocks.AIR);
            helper.setBlock(lower, Blocks.AIR);
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                check(helper, battery.isRemoved() && east.insert(1000, tx) == 0 && east.extract(1000, tx) == 0,
                        "a handler kept past its breaking moves nothing");
            }
            helper.succeed();
        });
    }

    private static boolean overlaps(int[] a, int[] b) {
        return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
    }

    /** A pack file the client loads (our models and item definitions), from the game's packs; null if there is none. */
    private static JsonObject asset(GameTestHelper helper, String path) {
        ResourceManager packs = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                helper.getLevel().getServer().getServerResources().resourceManager().listPacks().toList());
        Optional<Resource> resource = packs.getResource(NookTech.id(path));
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open()) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /**
     * A battery's item shows its charge on its gauge, by the rule its block shows it set down (BatteryBlock#segments):
     * none empty, one for any charge, six full - so one fresh from the bench shows an empty gauge. Its item definitions
     * are a range dispatch on that (nooktech:charge, the client's BatteryCharge) over a model for each count, each with
     * the front of that count; the Large Battery's both halves of it.
     */
    static void itemGauge(GameTestHelper helper) {
        long cap = BatteryBlockEntity.CAPACITY;
        long[][] cases = {{0, 0}, {1, 1}, {cap / 6, 1}, {cap / 6 + 1, 2}, {cap / 2, 3}, {cap / 2 + 1, 4}, {cap - 1, 6}, {cap, 6}};
        for (long[] c : cases) {
            int lit = BatteryBlock.segments(c[0], cap);
            check(helper, lit == c[1], c[0] + " FE of a billion should light " + c[1] + ", not " + lit);
        }
        check(helper, BatteryBlock.segments(BatteryBlockEntity.LARGE_CAPACITY / 2, BatteryBlockEntity.LARGE_CAPACITY) == 3, "a Large one half full, three");
        BlockPos pos = new BlockPos(2, 1, 2);
        BatteryBlockEntity battery = battery(helper, pos, Direction.NORTH);
        int charge = BatteryBlockEntity.CAPACITY / 2 + 1;
        battery.energy().set(charge);
        ItemStack item = charged(charge);
        int fromItem = BatteryBlock.segments(BatteryItem.charge(item), ((BatteryItem) item.getItem()).capacity());
        for (String name : List.of("battery", "large_battery")) {
            JsonObject definition = asset(helper, "items/" + name + ".json");
            check(helper, definition != null, name + " has an item definition");
            JsonObject model = definition.getAsJsonObject("model");
            check(helper, model.get("type").getAsString().equals("minecraft:range_dispatch") && model.get("property").getAsString().equals("nooktech:charge"),
                    name + "'s item looks up its charge");
            JsonArray entries = model.getAsJsonArray("entries");
            check(helper, entries.size() == 7, name + ": a model for each count of segments, none to six");
            for (int i = 0; i < entries.size(); i++) {
                JsonObject entry = entries.get(i).getAsJsonObject();
                String ref = entry.getAsJsonObject("model").get("model").getAsString();
                check(helper, entry.get("threshold").getAsFloat() == i && ref.equals("nooktech:item/" + name + "_" + i), name + ": " + i + " lit is " + ref);
                JsonObject textures = asset(helper, "models/item/" + name + "_" + i + ".json").getAsJsonObject("textures");
                String front = textures.get("south").getAsString() + (name.equals("battery") ? "" : " " + textures.get("u_south").getAsString());
                String expect = name.equals("battery") ? "nooktech:block/battery_front_" + i
                        : "nooktech:block/large_battery_front_lower_" + i + " nooktech:block/large_battery_front_upper_" + i;
                check(helper, front.equals(expect), name + "_" + i + " shows the front of " + i + " lit: " + front);
            }
        }
        helper.runAfterDelay(3, () -> {
            check(helper, helper.getBlockState(pos).getValue(BatteryBlock.CHARGE) == fromItem && fromItem == 4,
                    "set down, it shows what its item showed: " + helper.getBlockState(pos).getValue(BatteryBlock.CHARGE) + ", " + fromItem);
            helper.succeed();
        });
    }

    /**
     * Its models (tools/gen_models.py): every face but the front wears a terminal for each of its settings, whichever way
     * the battery faces - an off face a blanking plate - inside the block, so a cable's plug meets it at the block's face;
     * a Large Battery one in the middle of each block's face that takes or gives power, where a cable meets it - two up
     * each side, one a half; its top's on the upper half, its foot's on the lower - and none on the seam of its blocks,
     * where no cable met one (the user, 2026-11-08); and the glowing gauge as far off the panel as Nookworks' lamps
     * (0.05), clear of it.
     */
    static void models(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (String name : List.of("battery", "large_battery")) {
            JsonArray parts = asset(helper, "blockstates/" + name + ".json").getAsJsonArray("multipart");
            for (BatteryBlock.Side side : BatteryBlock.Side.values()) {
                for (FaceMode mode : FaceMode.values()) {
                    for (Direction facing : Direction.Plane.HORIZONTAL) {
                        List<JsonObject> found = new ArrayList<>();
                        for (int i = 0; i < parts.size(); i++) {
                            JsonObject part = parts.get(i).getAsJsonObject();
                            JsonObject when = part.getAsJsonObject("when");
                            String model = part.getAsJsonObject("apply").get("model").getAsString();
                            String key = side.getSerializedName() + "_face";
                            if (when.has(key) && when.get(key).getAsString().equals(mode.getSerializedName())
                                    && (!when.has("facing") || when.get("facing").getAsString().equals(facing.getSerializedName()))) {
                                found.add(part);
                                if (!model.startsWith("nooktech:block/battery_terminal_" + mode.getSerializedName())) {
                                    wrong.add(name + " " + side + " " + mode + ": " + model);
                                }
                                if (model.endsWith("_tall")) {
                                    wrong.add(name + " " + side + ": a terminal on the seam of its blocks, where no cable meets it (" + model + ")");
                                }
                            }
                        }
                        boolean sideFace = side != BatteryBlock.Side.TOP && side != BatteryBlock.Side.BOTTOM;
                        List<String> halves = found.stream().map(part -> part.getAsJsonObject("when").has("half")
                                ? part.getAsJsonObject("when").get("half").getAsString() : "").sorted().toList();
                        List<String> wanted = !name.equals("large_battery") ? List.of("")
                                : sideFace ? List.of("lower", "upper") : List.of(side == BatteryBlock.Side.TOP ? "upper" : "lower");
                        if (!halves.equals(wanted)) {
                            wrong.add(name + " facing " + facing + ", " + side + " " + mode + ": terminals on " + halves + ", not one on each of " + wanted);
                        }
                    }
                }
            }
        }
        for (FaceMode mode : FaceMode.values()) {
            for (String suffix : List.of("")) {
                String terminal = "battery_terminal_" + mode.getSerializedName() + suffix;
                JsonArray elements = asset(helper, "models/block/" + terminal + ".json").getAsJsonArray("elements");
                for (int i = 0; i < elements.size(); i++) {
                    float z = elements.get(i).getAsJsonObject().getAsJsonArray("from").get(2).getAsFloat();
                    if (z < 0) {
                        wrong.add(terminal + " stands out of the block");
                    }
                }
                if ((mode == FaceMode.OFF) != (elements.size() == 1)) {
                    wrong.add(mode + ": a blanking plate off, a flange, collar and post on");
                }
            }
        }
        for (int charge = 1; charge <= 6; charge++) {
            JsonObject glow = asset(helper, "models/block/battery_glow_" + charge + ".json");
            float z = glow.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonArray("from").get(2).getAsFloat();
            if (Math.abs(z - 15.05F) > 0.001F) {
                wrong.add("battery_glow_" + charge + " at z " + z);
            }
        }
        check(helper, wrong.isEmpty(), "battery models wrong: " + wrong);
        helper.succeed();
    }

    /**
     * A battery carried full earns its player the quest book's judge (BatteryItem#inventoryTick, looked at once a second):
     * carried a second and more one FE short of its capacity, nothing; filled, it is earned.
     */
    static void carriedFull(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        int capacity = ((BatteryItem) TecItems.BATTERY.get()).capacity();
        ItemStack stack = charged(capacity - 1);
        helper.onEachTick(() -> stack.inventoryTick(helper.getLevel(), player, null));
        helper.startSequence()
                .thenExecuteAfter(25, () -> {
                    check(helper, !TecGameTests.earned(helper, player, TecTriggers.BATTERY_FULL),
                            "carried one FE short of full, it earns nothing");
                    stack.set(ModDataComponents.HELD_ENERGY.get(), capacity);
                })
                .thenWaitUntil(() -> check(helper, TecGameTests.earned(helper, player, TecTriggers.BATTERY_FULL),
                        "carried full, it earns the quest book's judge"))
                .thenSucceed();
    }

    private BatteryTests() {}
}
