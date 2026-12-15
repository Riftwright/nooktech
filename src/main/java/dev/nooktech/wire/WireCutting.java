package dev.nooktech.wire;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.ropeway.RopewayLinks;
import dev.nooktech.ropeway.RopewaySpans;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nooktech.zipline.ZiplineSpans;
import dev.nooktech.zipline.ZiplineTrolley;
import dev.nookworks.feature.Permission;
import dev.nookworks.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A wire, a zipline cable or a ropeway span struck, or used with shears, comes down: the one the player looks at, nearer
 * than any block (the nearest, where more are in sight), and all it took goes back to them - its Wire Coils, its Wire
 * Rope or its Wire Rope - without breaking either pole, anchor, station or tower (which lets every line on it go). A bare
 * strike does it as shears do (the user, 2026-11-06: 「ロープを外すのに、いちいちハサミを持ってこなきゃならないのは不便」),
 * as Nookworks' Thin Rope comes off its knot struck; the strike is the client's ({@code client.LineStrikes}), sent here
 * ({@link #strike}) and the line picked again. A line has no block to click, so the look is
 * followed to it, on both sides alike, before anything else is done with the click, as Nookworks hangs things on its
 * rope. A line may be cut by whoever could break either of its ends (claims asked so), as breaking one would let it go;
 * never by a rider hanging from the cable (both hands are on the grip), nor by one riding a gondola (the user, 2026-11-03:
 * shears cut the ropeway's cable as they cut the zipline's).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class WireCutting {
    private WireCutting() {}

    @SubscribeEvent
    static void clickAir(PlayerInteractEvent.RightClickItem event) {
        InteractionResult result = onWire(event.getLevel(), event.getEntity(), event.getItemStack(), event.getHand());
        if (result != null) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    @SubscribeEvent
    static void clickBlock(PlayerInteractEvent.RightClickBlock event) {
        InteractionResult result = onWire(event.getLevel(), event.getEntity(), event.getItemStack(), event.getHand());
        if (result != null) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    /** Cuts the wire or cable the player is looking at with the shears {@code stack}. Null when they are not looking at one. */
    public static @Nullable InteractionResult onWire(Level level, Player player, ItemStack stack, InteractionHand hand) {
        if (stack.isEmpty() || !stack.is(Tags.Items.TOOLS_SHEAR)) {
            return null;
        }
        return cut(level, player, stack, hand);
    }

    /** Whether {@code player} may take a line down and looks at one, nearer than any block: what a strike of theirs comes down on. */
    public static boolean striking(Level level, Player player) {
        return mayCut(player) && (WireSpans.pick(level, player) != null || ZiplineSpans.pickToCut(level, player) != null
                || RopewaySpans.pickToCut(level, player) != null);
    }

    /** {@code player}'s strike, sent by their client: the line they look at taken down, as shears would, the shears not worn. */
    public static void strike(ServerLevel level, Player player) {
        Integer now = level.getServer().getTickCount();
        if (player.isAlive() && !player.isSpectator() && !now.equals(STRUCK.put(player, now))) {
            cut(level, player, null, InteractionHand.MAIN_HAND);
        }
    }

    /** The server's tick each player last struck a line in: one strike a tick is looked into, however many a client sends. */
    private static final java.util.Map<Player, Integer> STRUCK = new java.util.WeakHashMap<>();

    private static boolean mayCut(Player player) {
        return player.mayBuild() && !(player.getVehicle() instanceof ZiplineTrolley) && !(player.getVehicle() instanceof Gondola);
    }

    /** Cuts the line the player looks at, with {@code shears} or (null) struck. Null when they are not looking at one. */
    private static @Nullable InteractionResult cut(Level level, Player player, @Nullable ItemStack shears, InteractionHand hand) {
        if (!mayCut(player)) {
            return null;
        }
        WireSpans.Pick wire = WireSpans.pick(level, player);
        ZiplineSpans.Pick cable = ZiplineSpans.pickToCut(level, player);
        RopewaySpans.Pick span = RopewaySpans.pickToCut(level, player);
        double wireAt = wire == null ? Double.MAX_VALUE : wire.distance();
        double cableAt = cable == null ? Double.MAX_VALUE : cable.distance();
        if (span != null && span.distance() < wireAt && span.distance() < cableAt) {
            return cutSpan(level, player, shears, hand, span);
        }
        if (cable != null && (wire == null || cable.distance() < wire.distance())) {
            return cutCable(level, player, shears, hand, cable);
        }
        if (wire == null) {
            return null;
        }
        if (level instanceof ServerLevel server) {
            // the far pole asked only where it is loaded: asking reads its block, which would load it
            if (!Permission.mayBreak(server, wire.a(), player) && !(server.isLoaded(wire.b()) && Permission.mayBreak(server, wire.b(), player))) {
                return InteractionResult.FAIL;
            }
            if (!(server.getBlockEntity(wire.a()) instanceof UtilityPoleBlockEntity pole) || !pole.wires().contains(wire.b())) {
                return InteractionResult.FAIL;
            }
            // cut at both ends at once, its coils given back only while both listed it (UtilityPoleBlockEntity.cut: never twice)
            if (pole.cut(server, wire.b())) {
                give(player, new ItemStack(TecItems.WIRE_COIL.get(), WireSpans.coilsFor(wire.a(), wire.b())));
            }
            snip(server, player, shears, hand, wire.point(), TecSounds.WIRE_SNIP.get());
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Cuts the zipline cable picked, at both its anchors (the far one read even out of the loaded world: cutting is now and
     * then), from the one that lists the other - a half left dangling is drawn from that one alone - its Wire Rope
     * given back only while both still listed it (ZiplineAnchorBlockEntity.cut: never twice). A rider on it falls from
     * where they hang, as from any cable cut (ZiplineTrolley).
     */
    private static InteractionResult cutCable(Level level, Player player, @Nullable ItemStack shears, InteractionHand hand, ZiplineSpans.Pick cable) {
        if (level instanceof ServerLevel server) {
            BlockPos here = server.getBlockEntity(cable.from()) instanceof ZiplineAnchorBlockEntity from && from.cables().contains(cable.to())
                    ? cable.from() : cable.to();
            BlockPos far = here.equals(cable.from()) ? cable.to() : cable.from();
            if (!Permission.mayBreak(server, here, player) && !Permission.mayBreak(server, far, player)) {
                return InteractionResult.FAIL;
            }
            if (!(server.getBlockEntity(here) instanceof ZiplineAnchorBlockEntity anchor) || !anchor.cables().contains(far)) {
                return InteractionResult.FAIL;
            }
            if (anchor.cut(server, far)) {
                give(player, new ItemStack(TecItems.ZIPLINE_CABLE.get()));
            }
            Vec3 a = ZiplineAnchorBlockEntity.tie(cable.from());
            Vec3 b = ZiplineAnchorBlockEntity.tie(cable.to());
            snip(server, player, shears, hand, ZiplineAnchorBlockEntity.at(a, b, cable.t()), ModSounds.THIN_CHAIN_UNTIE.get());
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Cuts the ropeway span picked at both its nodes (RopewayLinks.cut), its Wire Rope given back once - only while both
     * still listed it. A gondola on the line finds it broken, as when a tower is taken down: it turns back, or waits where
     * it is with its cargo.
     */
    private static InteractionResult cutSpan(Level level, Player player, @Nullable ItemStack shears, InteractionHand hand, RopewaySpans.Pick span) {
        if (level instanceof ServerLevel server) {
            if (!Permission.mayBreak(server, span.a(), player) && !(server.isLoaded(span.b()) && Permission.mayBreak(server, span.b(), player))) {
                return InteractionResult.FAIL;
            }
            if (RopewayLinks.cut(server, span.a(), span.b())) {
                give(player, new ItemStack(TecItems.ZIPLINE_CABLE.get()));
            }
            snip(server, player, shears, hand, span.point(), ModSounds.THIN_CHAIN_UNTIE.get());
        }
        return InteractionResult.SUCCESS;
    }

    private static void give(Player player, ItemStack what) {
        if (!player.hasInfiniteMaterials()) {
            player.getInventory().placeItemBackInInventory(what, Prediction.SERVER_ONLY);
        }
    }

    /**
     * Heard and felt where the line came down: snipped, the shears worn a point; struck, {@code struck} - a power wire's
     * own snip, a zipline cable or ropeway span let go as Nookworks' Thin Chain is untied from its knot.
     */
    private static void snip(ServerLevel level, Player player, @Nullable ItemStack shears, InteractionHand hand, Vec3 at, SoundEvent struck) {
        if (shears != null) {
            shears.hurtAndBreak(1, player, hand);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SHEARS_SNIP, SoundSource.PLAYERS, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.SHEAR, BlockPos.containing(at));
        } else {
            level.playSound(null, at.x, at.y, at.z, struck, SoundSource.PLAYERS, 1.0F, 1.0F); // a wire's snip, a rope's untying
            level.gameEvent(player, GameEvent.BLOCK_DETACH, BlockPos.containing(at));
        }
    }
}
