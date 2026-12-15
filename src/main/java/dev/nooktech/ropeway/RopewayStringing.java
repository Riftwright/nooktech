package dev.nooktech.ropeway;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecNetwork;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.feature.Permission;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * Stringing a ropeway with the Wire Rope (the item zipline_cable, ZiplineCableItem, which hands a click on a station or a
 * tower here): used on a station or a tower (any section of it: the cable goes to its top), it is started there and paid
 * out to the hand; used on the next, up to {@link RopewayLine#REACH} blocks off, it is pulled taut and made fast, a coil
 * spent a span - and made fast at a tower it is paid out on from there at once, so one pass station, tower, tower, ...,
 * station strings the whole line (0.3.0's check: each tower had to be clicked twice). The line is finished when its cable
 * reaches the second station, and both stations are told the whole of it. Shears cut a span again (wire/WireCutting), its
 * coil given back. Until 0.3.0 the ropeway had a Ropeway Cable of its own; the user, 2026-11-04, asked for one rope for
 * both (「ワイヤーロープで一本化」).
 * Used on the first node again, or crouching, the started cable is let go; and when its player walks off past its reach,
 * goes to another dimension or puts the coil out of hand (ZiplineCableItem#inventoryTick). Refused where either rope, or a
 * gondola hanging from it, would meet a block on the way (the blocks shown to the player, RopewayBlockedFx); across less
 * than {@link RopewayLine#SHORTEST} blocks of ground or up a slope steeper than one in one; turning a line at a tower by
 * more than {@link RopewayLine#MOST_TURN} degrees; back to its own chain (a loop); and between nodes its player may not
 * break (claims, spawn protection: asked at both ends).
 */
public final class RopewayStringing {
    private RopewayStringing() {
    }

    /** The node a click at {@code pos} means: a station's foot, a tower's top; null for anything else. */
    public static @Nullable BlockPos nodeAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof RopewayStationBlock) {
            return RopewayStationBlock.footOf(state, pos);
        }
        if (state.getBlock() instanceof RopewayTowerBlock) {
            return RopewayTowerBlock.topOf(level, pos);
        }
        return null;
    }

    /**
     * {@code player}'s cable {@code stack} used on the node at {@code pos}: starts a cable there, makes one fast, or lets
     * one go - or says why not. Returns the key of what the player was told. A far start is never read out of the loaded
     * world (that would load its chunk).
     */
    public static String use(ServerLevel level, @Nullable Player player, ItemStack stack, BlockPos clicked) {
        BlockPos at = nodeAt(level, clicked);
        BlockPos pos = at != null ? at : clicked;
        if (!(level.getBlockEntity(pos) instanceof RopewayNode node)) {
            return "";
        }
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        boolean crouching = player != null && player.isShiftKeyDown();
        if (start != null && (start.pos().equals(pos) && start.dimension().equals(level.dimension()) || crouching)) {
            return letGo(level, player, stack, pos);
        }
        if (start == null || !start.dimension().equals(level.dimension())) {
            return start(level, player, stack, node);
        }
        BlockPos from = start.pos();
        if (!from.closerThan(pos, RopewayLine.REACH + 1.0)) {
            return tell(player, "message.nooktech.ropeway.too_far");
        }
        RopewayNode first = RopewayLine.node(level, from, false);
        if (first == null) {
            return start(level, player, stack, node); // the first node gone (or not loaded to ask): started again from here
        }
        if (player != null && (!Permission.mayBreak(level, from, player) || !Permission.mayBreak(level, pos, player))) {
            stack.remove(TecComponents.WIRE_START.get());
            return tell(player, "message.nooktech.ropeway.protected");
        }
        RopewayLine.Tie tie = RopewayLine.canConnect(level, first, node);
        if (tie != RopewayLine.Tie.TIED) {
            return tell(player, "message.nooktech.ropeway." + switch (tie) {
                case SAME -> "dropped";
                case ALREADY -> "already";
                case FULL_HERE -> "start_full";
                case FULL_THERE -> "full";
                case TOO_FAR -> "too_far";
                case TOO_SHORT -> "too_short";
                case TOO_STEEP -> "too_steep";
                case TOO_SHARP -> "too_sharp";
                case LOOP -> "loop";
                case TIED -> "tied";
            });
        }
        List<BlockPos> inTheWay = RopewayLine.allInTheWay(level, first, node, TecNetwork.Obstacles.MOST);
        if (!inTheWay.isEmpty()) {
            TecNetwork.showObstacles(player, first.centre(), node.centre(), inTheWay);
            return tell(player, "message.nooktech.ropeway.blocked");
        }
        double length = RopewayLinks.connect(level, first, node);
        stack.remove(TecComponents.WIRE_START.get());
        if (player == null || !player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        level.playSound(null, pos, TecSounds.ZIPLINE_CABLE_FASTEN.get(), SoundSource.BLOCKS, 1.0F, 0.9F);
        level.gameEvent(player, GameEvent.BLOCK_ATTACH, pos);
        if (length > 0) {
            if (length >= RopewayLine.LONG_LINE && player != null) {
                TecTriggers.did(player, TecTriggers.LONG_ROPEWAY);
            }
            if (player != null) {
                player.sendOverlayMessage(Component.translatable("message.nooktech.ropeway.finished", Math.round(length)));
            }
            return "message.nooktech.ropeway.finished";
        }
        // made fast at a tower with room for its next cable and a coil left in hand: paid out on from here
        if (!node.station() && node.links().size() < node.maxLinks() && !stack.isEmpty()) {
            stack.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), node.nodePos().immutable()));
            return tell(player, "message.nooktech.ropeway.tied_on");
        }
        return tell(player, "message.nooktech.ropeway.tied");
    }

    private static String start(ServerLevel level, @Nullable Player player, ItemStack stack, RopewayNode node) {
        stack.remove(TecComponents.WIRE_START.get());
        if (node.links().size() >= node.maxLinks()) {
            return tell(player, "message.nooktech.ropeway.full");
        }
        stack.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), node.nodePos().immutable()));
        level.playSound(null, node.nodePos(), TecSounds.ZIPLINE_CABLE_FASTEN.get(), SoundSource.BLOCKS, 0.8F, 1.2F);
        return tell(player, "message.nooktech.ropeway.started");
    }

    private static String letGo(ServerLevel level, @Nullable Player player, ItemStack stack, BlockPos pos) {
        stack.remove(TecComponents.WIRE_START.get());
        level.playSound(null, pos, TecSounds.ZIPLINE_CABLE_UNFASTEN.get(), SoundSource.BLOCKS, 0.8F, 1.2F);
        return tell(player, "message.nooktech.ropeway.dropped");
    }

    private static String tell(@Nullable Player player, String key) {
        if (player != null) {
            boolean refused = !key.endsWith(".started") && !key.endsWith(".tied") && !key.endsWith(".tied_on") && !key.endsWith(".dropped");
            // made fast, the rope is there to see: nothing is said, and what the start asked for is taken off the bar
            Component line = key.endsWith(".tied") ? Component.empty() : Component.translatable(key);
            player.sendOverlayMessage(refused ? line.copy().withStyle(ChatFormatting.RED) : line);
        }
        return key;
    }
}
