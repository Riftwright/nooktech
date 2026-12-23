package dev.nooktech.wire;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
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
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * Wire Coil: used on a Utility Pole, a wire is started there (at the top of its stack) and paid out to the hand - drawn
 * from the pole to whoever holds it, the coil's icon showing its end out; used on a second pole within reach, it is tied
 * off, a Wire Coil for every {@link WireSpans#BLOCKS_PER_COIL} blocks it runs across - from the top of the first pole's
 * stack, a pole set on it since it was started standing over it. Used on the first pole's stack again, or crouching, the
 * started wire is let go; it is let go too when the player walks off past its reach, goes to another
 * dimension, or puts the coil out of hand, as Nookworks' Thin Rope is. A wire is refused where something stands in its
 * way, and between two poles already wired; shears cut one (WireCutting). Said as Nookworks' rope says it, with its
 * sounds.
 */
public class WireCoilItem extends Item {
    /** The wires a pole holds for the quest book's "a line split three ways". */
    private static final int HUB_WIRES = 3;

    public WireCoilItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = top(level, context.getClickedPos());
        if (!(level.getBlockEntity(pos) instanceof UtilityPoleBlockEntity)) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        String said = use(server, context.getPlayer(), context.getItemInHand(), pos);
        return said.endsWith(".started") || said.endsWith(".tied") || said.endsWith(".dropped") ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /** The top of the pole stacked at {@code pos}: where a wire is tied, on its crossarm. */
    public static BlockPos top(Level level, BlockPos pos) {
        BlockPos.MutableBlockPos at = pos.mutable();
        while (level.getBlockState(at.above()).getBlock() instanceof UtilityPoleBlock) {
            at.move(Direction.UP);
        }
        return at.immutable();
    }

    /**
     * {@code player}'s coil {@code stack} used on the pole topping out at {@code pos}: starts a wire there, ties one off,
     * or lets one go - or says why not. Returns the key of what the player was told. Cheap checks first, so a far start
     * (another dimension, out of reach, its chunk not loaded) is never read: that would load its chunk, or make one.
     */
    public static String use(ServerLevel level, @Nullable Player player, ItemStack stack, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof UtilityPoleBlockEntity pole)) {
            return "";
        }
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        boolean crouching = player != null && player.isShiftKeyDown();
        if (start != null && (start.pos().equals(pos) && start.dimension().equals(level.dimension()) || crouching)) {
            return letGo(level, player, stack, pos);
        }
        if (start == null || !start.dimension().equals(level.dimension())) {
            return start(level, player, stack, pole); // none started, or one in another dimension: none here
        }
        BlockPos started = start.pos();
        double reach = UtilityPoleBlockEntity.REACH + 0.5;
        int dx = started.getX() - pos.getX();
        int dz = started.getZ() - pos.getZ();
        if (dx * dx + dz * dz >= reach * reach) {
            return tell(player, "message.nooktech.wire.too_far"); // across, before its chunk is read: no higher stack brings it nearer
        }
        LevelChunk chunk = MachineIO.loadedChunk(level, started);
        if (chunk == null || !(chunk.getBlockEntity(started) instanceof UtilityPoleBlockEntity)) {
            return start(level, player, stack, pole); // the first pole gone (or not loaded to ask): started again from here
        }
        // tied from the top of the first pole's stack, as it was started: a pole set on it since stands over it now, its
        // crossarm the one the wire goes to (in the same chunk: the column is loaded with it)
        BlockPos from = top(level, started);
        if (from.getX() == pos.getX() && from.getZ() == pos.getZ()) {
            return letGo(level, player, stack, pos); // the first pole's stack again (no wire runs up a column)
        }
        if (!(level.getBlockEntity(from) instanceof UtilityPoleBlockEntity first)) {
            return start(level, player, stack, pole);
        }
        if (!from.closerThan(pos, reach)) {
            return tell(player, "message.nooktech.wire.too_far");
        }
        if (player != null && (!player.mayUseItemAt(from, Direction.UP, stack) || !level.mayInteract(player, from))) {
            return letGo(level, player, stack, pos);
        }
        if (first.wires().contains(pos) || pole.wires().contains(from)) {
            return tell(player, "message.nooktech.wire.already");
        }
        if (first.wires().size() >= UtilityPoleBlockEntity.MOST_WIRES) {
            return tell(player, "message.nooktech.wire.start_full");
        }
        if (pole.wires().size() >= UtilityPoleBlockEntity.MOST_WIRES) {
            return tell(player, "message.nooktech.wire.full");
        }
        java.util.List<BlockPos> inTheWay = WireSpans.allInTheWay(level, from, pos, dev.nooktech.TecNetwork.Obstacles.MOST);
        if (!inTheWay.isEmpty()) {
            // lit for the one refused, as the wire rope's are (TecNetwork.Obstacles): along the span's middle, each block traced
            dev.nooktech.TecNetwork.showObstacles(player, WireSpans.middle(from), WireSpans.middle(pos), inTheWay);
            return tell(player, "message.nooktech.wire.blocked");
        }
        int coils = WireSpans.coilsFor(from, pos);
        boolean free = player == null || player.hasInfiniteMaterials();
        if (!free && player.getInventory().countItem(TecItems.WIRE_COIL.get()) < coils) {
            player.sendOverlayMessage(Component.translatable("message.nooktech.wire.needs", coils).withStyle(ChatFormatting.RED));
            return "message.nooktech.wire.needs";
        }
        if (first.connect(pole) != UtilityPoleBlockEntity.Tie.TIED) {
            return tell(player, "message.nooktech.wire.full");
        }
        stack.remove(TecComponents.WIRE_START.get());
        if (!free) {
            take(player, stack, coils);
        }
        level.playSound(null, pos, TecSounds.WIRE_TIE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.BLOCK_ATTACH, pos);
        TecTriggers.did(player, TecTriggers.WIRE_STRUNG);
        if (first.wires().size() >= HUB_WIRES || pole.wires().size() >= HUB_WIRES) {
            TecTriggers.did(player, TecTriggers.POLE_HUB); // a pole with three wires: the quest book's
        }
        return tell(player, "message.nooktech.wire.tied");
    }

    /** Starts a wire at {@code pole}, unless it holds all the wires it can already. */
    private static String start(ServerLevel level, @Nullable Player player, ItemStack stack, UtilityPoleBlockEntity pole) {
        stack.remove(TecComponents.WIRE_START.get());
        if (pole.wires().size() >= UtilityPoleBlockEntity.MOST_WIRES) {
            return tell(player, "message.nooktech.wire.full");
        }
        stack.set(TecComponents.WIRE_START.get(), GlobalPos.of(level.dimension(), pole.getBlockPos().immutable()));
        level.playSound(null, pole.getBlockPos(), TecSounds.WIRE_TIE.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        return tell(player, "message.nooktech.wire.started");
    }

    private static String letGo(ServerLevel level, @Nullable Player player, ItemStack stack, BlockPos pos) {
        stack.remove(TecComponents.WIRE_START.get());
        level.playSound(null, pos, TecSounds.WIRE_SNIP.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        return tell(player, "message.nooktech.wire.dropped");
    }

    /** Takes {@code count} coils, from the stack in hand first and then from the rest of the inventory. */
    private static void take(Player player, ItemStack inHand, int count) {
        int fromHand = Math.min(count, inHand.getCount());
        inHand.shrink(fromHand);
        int left = count - fromHand;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != inHand && stack.is(TecItems.WIRE_COIL.get())) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
    }

    /**
     * A started wire is let go when its player is past its reach of the pole (and then some), in another dimension, or
     * holds the coil in neither hand, as Nookworks' Thin Rope is - so no start lingers to be tied off by surprise, or
     * carried into the Nether to name a block there.
     */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        if (start == null || !(owner instanceof Player player)) {
            return;
        }
        double reach = UtilityPoleBlockEntity.REACH + 4;
        if (!start.dimension().equals(level.dimension()) || player.distanceToSqr(Vec3.atCenterOf(start.pos())) > reach * reach
                || slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND) {
            stack.remove(TecComponents.WIRE_START.get());
            if (start.dimension().equals(level.dimension()) && level.isLoaded(start.pos())) {
                level.playSound(null, start.pos(), TecSounds.WIRE_SNIP.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            player.sendOverlayMessage(Component.translatable("message.nooktech.wire.dropped"));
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
