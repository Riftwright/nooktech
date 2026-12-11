package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.transport.CoordinateTransporterBlockEntity;
import dev.nooktech.transport.TransporterMode;
import dev.nookworks.block.entity.NestedTimerBlockEntity;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Wither farm with its potions brewed on the spot (the user, 2026-12-10: 「ウィザー用のポーションって、自動ポーション醸造機
 * 使ったら自動化できるよね？2台使う必要あるかな。試しに作ってみて」): the cage and T of {@link TransporterTests#witherCageAndT},
 * and the transporter in dispenser mode fed by Auto Brewers over it - glass bottles from a chest through a hopper, filled
 * from the brewer's tank, then nether wart, a glistering melon slice, glowstone and gunpowder in its four places: Splash
 * Potions of Healing II in one chain - let go over the Wither by a Nookworks Nested Timer every half second from the start,
 * as a farm's timer would, the summoning's eleven seconds included. Power from Creative Generators; the tanks topped up as
 * a Water Pump on three sources keeps them. Each line logs how long the Wither lasted and the potions it took.
 */
final class WitherLineTests {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final BlockPos POTIONS = new BlockPos(0, 4, 0);

    private WitherLineTests() {}

    static void register() {
        test("a_wither_line_with_one_brewer_at_x16_kills_the_wither", 2400, helper -> kills(helper, 1, 4));
        test("a_wither_line_with_one_brewer_at_x8_kills_the_wither", 4400, helper -> kills(helper, 1, 3));
        test("a_wither_line_with_two_brewers_at_x8_kills_the_wither", 2400, helper -> kills(helper, 2, 3));
        test("a_wither_line_with_two_brewers_at_x16_kills_the_wither", 1600, helper -> kills(helper, 2, 4));
        test("a_wither_line_with_one_brewer_at_x2_falls_behind_its_healing", 2200, WitherLineTests::fallsBehind);
    }

    /** What a line counts as it runs: ticks, summoned at, hurtable at, potions let go by then, its lowest health. */
    private static final class Count {
        int ticks;
        int summoned = -1;
        int hurtable = -1;
        int wasted = -1;
        float lowest = Float.MAX_VALUE;
        String wrongPotion;
    }

    /**
     * Builds the line: the cage, its T and the potions' transporter with its exit over the Wither, {@code brewers} Auto
     * Brewers at power step {@code powerStep} over it (a second one handing down into a hopper into the transporter's side),
     * and the Nested Timer against it; summons the Wither and counts as it goes.
     */
    private static Count line(GameTestHelper helper, int brewers, int powerStep, CoordinateTransporterBlockEntity[] potionsOut) {
        TransporterTests.witherCageAndT(helper);
        helper.setBlock(POTIONS.below(), ModBlocks.CREATIVE_GENERATOR.get());
        CoordinateTransporterBlockEntity potions = TransporterTests.transporter(helper, POTIONS, TransporterMode.DISPENSER);
        TransporterTests.add(helper, potions, TransporterTests.CAGE_OVER, Direction.DOWN);
        potionsOut[0] = potions;
        List<BlockPos> stills = new ArrayList<>();
        for (int i = 0; i < brewers; i++) {
            BlockPos at = new BlockPos(i, 5, 0);
            helper.setBlock(at, TecBlocks.AUTO_BREWER.get());
            AutoBrewerBlockEntity brewer = helper.getBlockEntity(at, AutoBrewerBlockEntity.class);
            brewer.setPowerStep(powerStep);
            // the timer's pulses into the transporter under it reach it too: on its default setting it stops at each (a
            // fifth of its time), so it is set to work whatever the signal, as a player who saw that would set it
            brewer.setRedstoneMode(RedstoneMode.ALWAYS);
            brewer.setItem(AutoBrewerBlockEntity.INGREDIENT, new ItemStack(Items.NETHER_WART, 64));
            brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + 1, new ItemStack(Items.GLISTERING_MELON_SLICE, 64));
            brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + 2, new ItemStack(Items.GLOWSTONE_DUST, 64));
            brewer.setItem(AutoBrewerBlockEntity.INGREDIENT + 3, new ItemStack(Items.GUNPOWDER, 64));
            helper.setBlock(at.above(), ModBlocks.CREATIVE_GENERATOR.get());
            helper.setBlock(at.south(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH));
            helper.setBlock(at.south().above(), Blocks.CHEST);
            ((Container) helper.getBlockEntity(at.south().above(), net.minecraft.world.level.block.entity.ChestBlockEntity.class))
                    .setItem(0, new ItemStack(Items.GLASS_BOTTLE, 64));
            stills.add(at);
        }
        if (brewers > 1) {
            helper.setBlock(POTIONS.east(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST));
        }
        // the timer's front (away from its FACING, as a repeater's) against the transporter: a pulse each half second
        BlockPos timerPos = POTIONS.south();
        helper.setBlock(timerPos, ModBlocks.NESTED_TIMER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        NestedTimerBlockEntity timer = helper.getBlockEntity(timerPos, NestedTimerBlockEntity.class);
        timer.setInterval(10);
        timer.setPulses(1);
        helper.pulseRedstone(TransporterTests.CAGE_BUILDER.above(), 2);

        AABB arena = TransporterTests.arena(helper);
        Count count = new Count();
        helper.onEachTick(() -> {
            count.ticks++;
            for (BlockPos at : stills) {
                var tank = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(at), Direction.EAST);
                if (tank != null) {
                    try (Transaction transaction = Transaction.openRoot()) {
                        tank.insert(FluidResource.of(Fluids.WATER), 1000, transaction);
                        transaction.commit();
                    }
                }
            }
            for (int slot = 0; slot < CoordinateTransporterBlockEntity.SLOTS; slot++) {
                ItemStack held = potions.getItem(slot);
                // with two brewers an empty glass bottle came down too, before the brewer's fix of 2026-12-10: the hopper
                // under the second drew it out before its tank filled it, four to twelve a Wither
                if (!held.isEmpty() && !(held.is(Items.SPLASH_POTION)
                        && held.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.STRONG_HEALING))) {
                    count.wrongPotion = count.ticks + ": " + held + " " + held.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                }
            }
            List<WitherBoss> withers = helper.getLevel().getEntitiesOfClass(WitherBoss.class, arena);
            if (withers.isEmpty()) {
                return;
            }
            WitherBoss wither = withers.getFirst();
            if (count.summoned < 0) {
                count.summoned = count.ticks;
            }
            if (count.hurtable < 0 && wither.getInvulnerableTicks() <= 0) {
                count.hurtable = count.ticks;
                count.wasted = potions.actions();
            }
            if (count.hurtable >= 0 && wither.isAlive()) {
                count.lowest = Math.min(count.lowest, wither.getHealth());
            }
        });
        return count;
    }

    /** The line runs until the Wither's star is in the Magnet Chest, its potions all brewed by its brewers. */
    static void kills(GameTestHelper helper, int brewers, int powerStep) {
        CoordinateTransporterBlockEntity[] potions = new CoordinateTransporterBlockEntity[1];
        Count count = line(helper, brewers, powerStep, potions);
        helper.succeedWhen(() -> {
            check(helper, count.summoned >= 0, "no Wither yet");
            check(helper, count.wrongPotion == null, "only Splash Potions of Healing II came down to the transporter: " + count.wrongPotion);
            check(helper, TransporterTests.starCaught(helper), "no nether star in the Magnet Chest yet (" + potions[0].actions() + " potions let go)");
            TransporterTests.checkCageWhole(helper);
            int thrown = potions[0].actions();
            Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(TransporterTests.CAGE_MAGNET));
            int bottles = 0;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                bottles += chest.getItem(slot).is(Items.GLASS_BOTTLE) ? chest.getItem(slot).getCount() : 0;
            }
            check(helper, bottles == 0, "empty glass bottles were thrown into the cage: " + bottles);
            LOGGER.info("Wither line, {} brewer(s) at step {}: summoned at tick {}, hurtable at {}, the star in the chest by {} ({} s after"
                    + " it could be hurt); {} let go, {} of them before it could be hurt", brewers, powerStep,
                    count.summoned, count.hurtable, count.ticks, (count.ticks - count.hurtable) / 20.0, thrown, count.wasted);
        });
    }

    /**
     * One brewer at x2 makes three potions each forty seconds, 36 of the Wither's health against the 40 it heals back in
     * that time: eighty seconds after it can be hurt it is still all but whole.
     */
    static void fallsBehind(GameTestHelper helper) {
        CoordinateTransporterBlockEntity[] potions = new CoordinateTransporterBlockEntity[1];
        Count count = line(helper, 1, 1, potions);
        helper.succeedWhen(() -> {
            check(helper, count.hurtable >= 0 && count.ticks - count.hurtable >= 1600, "not yet eighty seconds after it could be hurt");
            List<WitherBoss> withers = helper.getLevel().getEntitiesOfClass(WitherBoss.class, TransporterTests.arena(helper));
            check(helper, withers.size() == 1 && withers.getFirst().isAlive(), "the Wither died: " + withers.size());
            WitherBoss wither = withers.getFirst();
            int thrown = potions[0].actions() - count.wasted;
            check(helper, thrown >= 3, "potions reached it once it could be hurt: " + thrown);
            check(helper, wither.getHealth() >= 250, "the Wither was worn down after all: " + wither.getHealth());
            LOGGER.info("Wither line, 1 brewer at step 1: {} potions in 80 s once it could be hurt, its health at lowest {}, now {}",
                    thrown, count.lowest, wither.getHealth());
            wither.discard();
        });
    }
}
