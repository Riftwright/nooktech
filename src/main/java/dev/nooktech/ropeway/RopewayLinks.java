package dev.nooktech.ropeway;

import java.util.List;

import dev.nooktech.registry.TecItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Tying and untying a ropeway's cables at both their ends, and keeping them with a node's block entity. */
public final class RopewayLinks {
    private RopewayLinks() {}

    /**
     * Ties a cable between {@code a} and {@code b} at both ends, and gives the line's stations the whole line if it is now:
     * how long that line is, or 0 while it reaches no station at one end ({@link #settle}).
     */
    public static double connect(ServerLevel level, RopewayNode a, RopewayNode b) {
        a.addLink(b.nodePos().immutable());
        b.addLink(a.nodePos().immutable());
        return settle(level, a);
    }

    /**
     * The line {@code node} is on, read from each of its stations (loading the chunks along it, a player's act), told to
     * both: the whole line from each, or nothing where it does not reach a station at its other end. How long it is, whole;
     * 0 if it is not.
     */
    public static double settle(ServerLevel level, RopewayNode node) {
        // the stations at the chain's two ends: walked to from here, each way
        BlockPos[] found = new BlockPos[2];
        if (node.station()) {
            found[0] = node.nodePos();
        }
        int k = node.station() ? 1 : 0;
        for (BlockPos first : node.links()) {
            BlockPos end = walkToEnd(level, node.nodePos(), first);
            if (end != null && k < 2) {
                found[k++] = end;
            }
        }
        double length = 0;
        for (BlockPos station : found) {
            if (station != null && RopewayLine.node(level, station, true) instanceof RopewayStationBlockEntity at) {
                List<BlockPos> line = RopewayLine.survey(level, station, true);
                at.setLine(line);
                if (line != null) {
                    length = RopewayLine.length(line);
                }
            }
        }
        return length;
    }

    /** The node at the end of the chain from {@code from} through {@code next}, read with its chunks loaded; null on a loop. */
    private static BlockPos walkToEnd(ServerLevel level, BlockPos from, BlockPos next) {
        BlockPos before = from;
        BlockPos at = next;
        for (int i = 0; i < RopewayLine.MOST_NODES; i++) {
            RopewayNode node = RopewayLine.node(level, at, true);
            if (node == null) {
                return null;
            }
            BlockPos on = null;
            for (BlockPos far : node.links()) {
                if (!far.equals(before)) {
                    on = far;
                }
            }
            if (on == null || on.equals(from)) {
                return node.station() ? at : null;
            }
            before = at;
            at = on;
        }
        return null;
    }

    /**
     * Cuts every cable tied to {@code node}, at both ends - the far node read even out of the loaded world, as breaking a
     * zipline anchor reads its cables' far ends - and tells the stations they ran to that their line is no more. How many
     * Wire Ropes they were, each given back once: only while the far end listed this one too.
     */
    public static int cutAll(ServerLevel level, RopewayNode node) {
        int count = 0;
        for (BlockPos far : List.copyOf(node.links())) {
            node.removeLink(far);
            if (!far.closerThan(node.nodePos(), RopewayLine.REACH + 1.0)) {
                continue;
            }
            RopewayNode there = RopewayLine.node(level, far, true);
            if (there != null && there.removeLink(node.nodePos())) {
                count++;
            }
            if (there instanceof RopewayStationBlockEntity station) {
                station.setLine(null);
            }
        }
        if (node instanceof RopewayStationBlockEntity station) {
            station.setLine(null);
        }
        return count;
    }

    /**
     * Cuts the one cable between the nodes at {@code a} and {@code b} (shears: wire/WireCutting), at both ends - the far one
     * read even out of the loaded world, as cutting a zipline cable reads it - each station it ran to told its line is no
     * more (the far stations find it broken at their next look). Whether its Wire Rope is to be given back: only while
     * both ends still listed it, so it is never given twice.
     */
    public static boolean cut(ServerLevel level, BlockPos a, BlockPos b) {
        RopewayNode here = RopewayLine.node(level, a, true);
        RopewayNode there = RopewayLine.node(level, b, true);
        boolean whole = here != null && there != null && here.links().contains(b) && there.links().contains(a);
        if (here != null) {
            here.removeLink(b);
        }
        if (there != null) {
            there.removeLink(a);
        }
        return whole;
    }

    /** {@code node} is broken: its cables come down, a Wire Rope each. */
    public static void dropCables(ServerLevel level, BlockPos pos, RopewayNode node) {
        int cables = cutAll(level, node);
        if (cables > 0) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, new ItemStack(TecItems.ZIPLINE_CABLE.get(), cables));
        }
    }

    public static void save(ValueOutput output, List<BlockPos> links) {
        if (!links.isEmpty()) {
            output.store("cables", BlockPos.CODEC.listOf(), List.copyOf(links));
        }
    }

    /** Its cables as saved: none longer than a cable reaches, nor to itself, nor more than it takes (a copy by a structure block). */
    public static void load(ValueInput input, List<BlockPos> links, BlockPos pos, int most) {
        links.clear();
        input.read("cables", BlockPos.CODEC.listOf()).ifPresent(list -> list.stream()
                .filter(far -> far.closerThan(pos, RopewayLine.REACH + 1.0) && !far.equals(pos)).distinct().limit(most).forEach(links::add));
    }
}
