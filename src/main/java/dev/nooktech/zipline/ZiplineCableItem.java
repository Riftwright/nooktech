package dev.nooktech.zipline;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecNetwork;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.ropeway.RopewayLine;
import dev.nooktech.ropeway.RopewayNode;
import dev.nooktech.ropeway.RopewayStringing;
import dev.nookworks.machine.MachineIO;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * Wire Rope (the item zipline_cable, named Zipline Cable until 0.3.0, when the ropeway's own Ropeway Cable was folded into
 * it: the user, 2026-11-04, 「ワイヤーロープで一本化」): a coil of steel wire rope, strung between Zipline Anchors and
 * along a ropeway alike, a coil a span. A click on a Ropeway Station or Tower is the ropeway's (RopewayStringing); the
 * rest here is the zipline's. Used on a Zipline Anchor, the cable is started there and paid out to the
 * hand - drawn from the anchor's eye to whoever holds it, the coil's icon showing its end run out; used on a second
 * within reach, it is pulled taut and tied off, a coil spent. A cable started at an anchor and used on a ropeway's node
 * (or the other way round) is started again there. Used on a Zipline Anchor, the cable is started there and paid out to the
 * Used on the first anchor again, or crouching, the started
 * cable is let go; it is let go too when the player walks off past its reach, goes to another dimension, or puts the
 * coil out of hand, as Nookworks' Thin Chain is. A cable is refused where something stands in its way (the blocks shown
 * to the player, client/ObstacleMarks), and between two anchors already joined; shears cut one (WireCutting). Said as Nookworks' chain says it, with a chain's sounds.
 */
public class ZiplineCableItem extends Item {
    public ZiplineCableItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos node = RopewayStringing.nodeAt(level, context.getClickedPos());
        if (node != null) {
            if (!(level.getBlockEntity(node) instanceof RopewayNode)) {
                return InteractionResult.PASS;
            }
            if (!(level instanceof ServerLevel server)) {
                return InteractionResult.SUCCESS;
            }
            String said = RopewayStringing.use(server, context.getPlayer(), context.getItemInHand(), node);
            return said.endsWith(".started") || said.endsWith(".tied") || said.endsWith(".tied_on") || said.endsWith(".finished")
                    || said.endsWith(".dropped") ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        BlockState clicked = level.getBlockState(context.getClickedPos());
        if (!(clicked.getBlock() instanceof ZiplineAnchorBlock)) {
            return InteractionResult.PASS;
        }
        BlockPos pos = ZiplineAnchorBlock.footOf(clicked, context.getClickedPos());
        if (!(level.getBlockEntity(pos) instanceof ZiplineAnchorBlockEntity)) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        String said = use(server, context.getPlayer(), context.getItemInHand(), pos);
        return said.endsWith(".started") || said.endsWith(".tied") || said.endsWith(".dropped") ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /**
     * {@code player}'s cable {@code stack} used on the anchor whose foot is at {@code pos}: starts a cable there, ties one
     * off, or lets one go - or says why not. Returns the key of what the player was told. Cheap checks first, so a far
     * start (another dimension, out of reach, its chunk not loaded) is never read: that would load its chunk, or make one.
     */
    public static String use(ServerLevel level, @Nullable Player player, ItemStack stack, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ZiplineAnchorBlockEntity anchor)) {
            return "";
        }
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        boolean crouching = player != null && player.isShiftKeyDown();
        if (start != null && (start.pos().equals(pos) && start.dimension().equals(level.dimension()) || crouching)) {
            return letGo(level, player, stack, pos);
        }
        if (start == null || !start.dimension().equals(level.dimension())) {
            return start(level, player, stack, anchor); // none started, or one in another dimension: none here
        }
        BlockPos from = start.pos();
        if (!from.closerThan(pos, ZiplineAnchorBlockEntity.REACH + 0.5)) {
            return tell(player, "message.nooktech.zipline.too_far");
        }
        LevelChunk chunk = MachineIO.loadedChunk(level, from);
        if (chunk == null || !(chunk.getBlockEntity(from) instanceof ZiplineAnchorBlockEntity first)) {
            return start(level, player, stack, anchor); // the first anchor gone (or not loaded to ask): started again from here
        }
        // the start was clicked once, as this end is now: asked again, as Nookworks' drive belt asks both its ends
        if (player != null && (!player.mayUseItemAt(from, Direction.UP, stack) || !level.mayInteract(player, from))) {
            return letGo(level, player, stack, pos);
        }
        switch (first.canConnect(anchor)) {
            case ALREADY -> {
                return tell(player, "message.nooktech.zipline.already");
            }
            case FULL_HERE -> {
                return tell(player, "message.nooktech.zipline.start_full");
            }
            case FULL_THERE -> {
                return tell(player, "message.nooktech.zipline.full");
            }
            case TOO_FAR -> {
                return tell(player, "message.nooktech.zipline.too_far");
            }
            case TIED -> {
            }
        }
        List<BlockPos> inTheWay = ZiplineSpans.allInTheWay(level, from, pos, TecNetwork.Obstacles.MOST);
        if (!inTheWay.isEmpty()) {
            TecNetwork.showObstacles(player, ZiplineAnchorBlockEntity.tie(from), ZiplineAnchorBlockEntity.tie(pos), inTheWay);
            return tell(player, "message.nooktech.zipline.blocked");
        }
        first.connect(anchor);
        stack.remove(TecComponents.WIRE_START.get());
        if (player == null || !player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        level.playSound(null, pos.above(ZiplineAnchorBlock.HEIGHT - 1), TecSounds.ZIPLINE_CABLE_TIE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.BLOCK_ATTACH, pos);
        return tell(player, "message.nooktech.zipline.tied");
    }

    /** Starts a cable at {@code anchor}, unless it holds all the cables it can already. */
    private static String start(ServerLevel level, @Nullable Player player, ItemStack stack, ZiplineAnchorBlockEntity anchor) {
        stack.remove(TecComponents.WIRE_START.get());
        if (anchor.cables().size() >= ZiplineAnchorBlockEntity.MOST_CABLES) {
            return tell(player, "message.nooktech.zipline.full");
        }
        stack.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), anchor.getBlockPos().immutable()));
        level.playSound(null, anchor.getBlockPos().above(ZiplineAnchorBlock.HEIGHT - 1), TecSounds.ZIPLINE_CABLE_TIE.get(), SoundSource.BLOCKS,
                0.8F, 1.3F);
        return tell(player, "message.nooktech.zipline.started");
    }

    private static String letGo(ServerLevel level, @Nullable Player player, ItemStack stack, BlockPos pos) {
        stack.remove(TecComponents.WIRE_START.get());
        level.playSound(null, pos.above(ZiplineAnchorBlock.HEIGHT - 1), TecSounds.ZIPLINE_CABLE_UNTIE.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
        return tell(player, "message.nooktech.zipline.dropped");
    }

    /**
     * A started cable is let go when its player is past its reach of the anchor (and then some), in another dimension,
     * or holds the coil in neither hand, as Nookworks' Thin Chain is - so no start lingers to be tied off by surprise, or
     * carried into the Nether to name a block there.
     */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        if (start == null || !(owner instanceof Player player)) {
            return;
        }
        double reach = Math.max(ZiplineAnchorBlockEntity.REACH, RopewayLine.REACH) + 4;
        if (!start.dimension().equals(level.dimension()) || player.distanceToSqr(Vec3.atCenterOf(start.pos())) > reach * reach
                || slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND) {
            stack.remove(TecComponents.WIRE_START.get());
            if (start.dimension().equals(level.dimension()) && level.isLoaded(start.pos())
                    && level.getBlockEntity(start.pos()) instanceof ZiplineAnchorBlockEntity) {
                level.playSound(null, start.pos().above(ZiplineAnchorBlock.HEIGHT - 1), TecSounds.ZIPLINE_CABLE_UNTIE.get(), SoundSource.BLOCKS,
                        0.8F, 1.3F);
            }
            player.sendOverlayMessage(Component.translatable("message.nooktech.zipline.dropped"));
        }
    }

    private static String tell(@Nullable Player player, String key) {
        if (player != null) {
            boolean refused = !key.endsWith(".started") && !key.endsWith(".tied") && !key.endsWith(".dropped");
            // made fast, the line is there to see: nothing is said, and what the start asked for is taken off the bar
            Component line = key.endsWith(".tied") ? Component.empty() : Component.translatable(key);
            player.sendOverlayMessage(refused ? line.copy().withStyle(ChatFormatting.RED) : line);
        }
        return key;
    }
}
