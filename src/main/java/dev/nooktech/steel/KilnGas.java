package dev.nooktech.steel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.Renewables;
import dev.nooktech.registry.TecAttachments;
import dev.nookworks.mercury.StirringTankBlockEntity;
import dev.nookworks.ventilation.ChimneyBlock;
import dev.nookworks.ventilation.DuctBlock;
import dev.nookworks.ventilation.Ventilation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A Lime Kiln's carbon dioxide, carried along Nookworks' Ducts to the Stirring Tanks at their far ends (the user,
 * 2026-12-05: 「NWのダクトでいいよ」), where it carbonates quicklime slaked in water into calcite ({@link Renewables.Stir#CALCITE}).
 * The gas is not kept: a tank holds only what came in from one tick to the next ({@link #HELD}), so a tank makes calcite
 * only while a kiln burns - two machines working at once, as a real works' kiln gas goes straight to its carbonators.
 * <p>
 * The gas is counted in quicklimes' worth: a kiln gives off, as it works, one quicklime's worth for each quicklime it
 * burns, and a tank's calcite takes one quicklime's worth over its job - so a kiln keeps as many tanks working as it
 * burns quicklime for, and two tanks on one kiln each work at half pace. What no tank on its ducts takes goes out of the
 * ducts' open ends and chimneys as smoke (drawn on the client by Nookworks' Ventilation), or straight up from the kiln's
 * top when no duct or chimney joins it.
 */
public final class KilnGas {
    /** How far along its ducts a kiln's gas is followed, as Nookworks follows its smoke. */
    static final int DUCT_LIMIT = 96;
    /** The most gas a tank holds, in quicklimes' worth: what a kiln at its fastest gives in a tick, and a little over. */
    public static final double HELD = 0.25;
    /**
     * The most a tank holds now: {@link #HELD}, or where Nookworks' workTime makes every job shorter, a whole calcite's
     * worth - a tank with a fast gear spends up to that in a tick there, could hold a quarter of it, and never stirred
     * (the review of 2026-12-14).
     */
    static double held() {
        return dev.nookworks.machine.MachineTuning.factor(dev.nookworks.NookworksConfig.MACHINE_TIME) < 1 ? 1.0 : HELD;
    }

    /** How long a kiln keeps the tanks it found on its ducts before it looks again (ticks), as Nookworks keeps a way out. */
    static final int MEMORY = 40;
    /** What is too little to count, of a gas worked out in fractions. */
    private static final double EPSILON = 1e-9;

    private KilnGas() {}

    /** The sides of {@code kiln} a duct is joined to it on, and the duct there. */
    private static List<Direction> ductSides(Level level, BlockPos kiln) {
        List<Direction> sides = new ArrayList<>();
        for (Direction side : Direction.values()) {
            BlockPos next = kiln.relative(side);
            if (level.isLoaded(next)) {
                BlockState there = level.getBlockState(next);
                if (there.getBlock() instanceof DuctBlock && DuctBlock.connections(there).contains(side.getOpposite())) {
                    sides.add(side);
                }
            }
        }
        return sides;
    }

    /**
     * The Stirring Tanks the ducts joined to {@code kiln} lead to, in the order they are found: a tank joined by a duct
     * on any side. Ducts in chunks not loaded are not followed (nor loaded).
     */
    public static List<BlockPos> tanks(Level level, BlockPos kiln) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        seen.add(kiln.immutable());
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (Direction side : ductSides(level, kiln)) {
            BlockPos duct = kiln.relative(side).immutable();
            seen.add(duct);
            queue.add(duct);
        }
        int followed = 0;
        while (!queue.isEmpty() && followed++ < DUCT_LIMIT) {
            BlockPos duct = queue.poll();
            for (Direction side : DuctBlock.connections(level.getBlockState(duct))) {
                BlockPos next = duct.relative(side).immutable();
                if (!seen.add(next) || !level.isLoaded(next)) {
                    continue;
                }
                if (level.getBlockState(next).getBlock() instanceof DuctBlock) {
                    queue.add(next);
                } else if (level.getBlockEntity(next) instanceof StirringTankBlockEntity) {
                    found.add(next);
                }
            }
        }
        return found;
    }

    /** Whether the tank at {@code pos} is at calcite: quicklime in its input, so it wants a kiln's gas. */
    static @Nullable StirringTankBlockEntity wanting(Level level, BlockPos pos) {
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof StirringTankBlockEntity tank
                && Renewables.Stir.of(tank.getItem(StirringTankBlockEntity.INPUT)) == Renewables.Stir.CALCITE) {
            return tank;
        }
        return null;
    }

    /**
     * {@code gas} (quicklimes' worth) given to the tanks at calcite among {@code tanks}, the {@code first}th first and on
     * round, each up to what it holds ({@link #held}); returns what none took, let out of the ducts.
     */
    public static double give(Level level, List<BlockPos> tanks, int first, double gas) {
        double left = gas;
        for (int i = 0; i < tanks.size() && left > EPSILON; i++) {
            StirringTankBlockEntity tank = wanting(level, tanks.get(Math.floorMod(first + i, tanks.size())));
            if (tank == null) {
                continue;
            }
            double held = tank.getData(TecAttachments.KILN_GAS.get());
            double taken = Math.min(left, held() - held);
            if (taken > EPSILON) {
                tank.setData(TecAttachments.KILN_GAS.get(), held + taken);
                left -= taken;
            }
        }
        return Math.max(0.0, left);
    }

    /** Whether the tank holds {@code need} of a kiln's gas; spends it if so. */
    public static boolean spend(BlockEntity tank, double need) {
        double held = tank.getData(TecAttachments.KILN_GAS.get());
        if (held + EPSILON < need) {
            return false;
        }
        tank.setData(TecAttachments.KILN_GAS.get(), Math.max(0.0, held - need));
        return true;
    }

    /**
     * Where the gas let out of {@code kiln} comes out (the client's smoke): the open ends of the ducts joined to it and
     * the tops of the chimneys they reach or that stand on it, as Nookworks' Ventilation finds a range hood's; empty
     * when they are all closed (into tanks); null when no duct or chimney joins it, and the kiln smokes from its top.
     */
    public static @Nullable List<Vec3> outlets(Level level, BlockPos kiln) {
        List<Vec3> out = new ArrayList<>();
        boolean joined = false;
        Vec3 middle = Vec3.atCenterOf(kiln);
        for (Direction side : ductSides(level, kiln)) {
            joined = true;
            out.addAll(Ventilation.findOutlets(level, new Ventilation.Intake(kiln.immutable(), middle, kiln.relative(side), side)));
        }
        if (level.getBlockState(kiln.above()).getBlock() instanceof ChimneyBlock) {
            joined = true;
            out.addAll(Ventilation.findOutlets(level, new Ventilation.Intake(kiln.immutable(), middle, kiln.above(), Direction.UP)));
        }
        return joined ? out : null;
    }
}
