package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.Collectors;

import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.conveyor.LoadingArmBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * What another mod of the series holds on to in our classes by Mixin, by name: nothing here says the add-on is at
 * fault. A test that fails says a name, its arguments or what it returns has changed, and that the other mod's
 * session is to be told before the change goes out (HANDOFF, "The other sessions") - a mixin that finds no such
 * member stops a game with both mods at its start, or quietly does nothing.
 */
final class LeanedOnTests {
    private LeanedOnTests() {}

    static void register() {
        test("what_nook_cask_and_cup_mixes_into_stands_as_it_was", LeanedOnTests::caskAndCup);
    }

    /**
     * Nook Cask & Cup (its session's notice of 2026-12-24, read in its source; the user: hold them with a test): in the
     * belt it shadows onward(Level, int), speed(), running() and jammed(), and adds to the answer of stops(Level, int,
     * Entity, boolean, Direction); in the Loading Arm to that of the static pay(BlockEntity). As 1.6.0 has them.
     */
    static void caskAndCup(GameTestHelper helper) {
        String who = "Nook Cask & Cup";
        holds(helper, who, ConveyorBeltBlockEntity.class, "onward", BlockPos.class, false, Level.class, int.class);
        holds(helper, who, ConveyorBeltBlockEntity.class, "speed", int.class, false);
        holds(helper, who, ConveyorBeltBlockEntity.class, "running", boolean.class, false);
        holds(helper, who, ConveyorBeltBlockEntity.class, "jammed", boolean.class, false);
        holds(helper, who, ConveyorBeltBlockEntity.class, "stops", boolean.class, false, Level.class, int.class, Entity.class, boolean.class, Direction.class);
        holds(helper, who, LoadingArmBlockEntity.class, "pay", boolean.class, true, BlockEntity.class);
        helper.succeed();
    }

    /** {@code owner} declares {@code name} taking {@code takes}, returning {@code returns}, static or not as said. */
    private static void holds(GameTestHelper helper, String who, Class<?> owner, String name, Class<?> returns, boolean isStatic, Class<?>... takes) {
        String what = owner.getSimpleName() + "." + name + "(" + Arrays.stream(takes).map(Class::getSimpleName).collect(Collectors.joining(", ")) + ")";
        String tell = " - " + who + " mixes into it: tell its session before this goes out";
        Method method = null;
        try {
            method = owner.getDeclaredMethod(name, takes);
        } catch (NoSuchMethodException gone) {
            // told below
        }
        check(helper, method != null, what + " is gone or takes something else" + tell);
        check(helper, method.getReturnType() == returns, what + " returns " + method.getReturnType().getSimpleName() + ", not " + returns.getSimpleName() + tell);
        check(helper, Modifier.isStatic(method.getModifiers()) == isStatic, what + " is " + (isStatic ? "no longer" : "now") + " static" + tell);
    }
}
