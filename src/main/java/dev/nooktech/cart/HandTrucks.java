package dev.nooktech.cart;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nookworks.carry.Carrying;
import dev.nookworks.rope.ChestVehicles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Choosing for a Hand Truck: sneaking, an empty hand used on a block with a truck parked beside it chooses that block to
 * load (an empty truck) or the spot facing the click to set its load down on (a loaded one; the block clicked itself if a
 * block could be placed into it, as grass), instead of what the click would do - a barrel is opened only by a plain
 * click. Without a truck beside, the click is the game's as ever, and a choice its player had made is dropped. Asked on
 * both sides alike, so a client does not open what the server keeps shut.
 * <p>
 * A chest boat or chest minecart the same: sneaking, an empty hand used on it with an empty truck parked beside its chest
 * chooses its chest instead of opening it (ahead of Nookworks' own click, which ties and unties; a tied chest is not
 * chosen, so that click still unties it); a plain boat or minecart with a loaded truck beside it, to put the load in.
 * Not a vehicle with no plain or chest version to become (another mod's that Nookworks cannot swap), nor while the
 * player leads an animal on a lead: that click is the game's, tying it to the boat.
 * <p>
 * And a pusher's jump: none while they push (HandTruck#NO_JUMP), taken off them once they push nothing.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class HandTrucks {
    private HandTrucks() {}

    /** {@link HandTruck#NO_JUMP} taken off a player who has it and pushes no truck near them (server side). */
    @SubscribeEvent
    static void pushing(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && HandTruck.pushing(player)
                && player.level().getEntitiesOfClass(HandTruck.class, player.getBoundingBox().inflate(16.0), t -> !t.isRemoved() && t.holder() == player).isEmpty()) {
            HandTruck.letJump(player);
        }
    }

    /**
     * A pusher's jump undone, on whichever side moves them: their jump strength is nothing, but a Jump Boost still lifts
     * (LivingEntity#getJumpPower adds it after) - no hop, nor a sprinting jump's lunge.
     */
    @SubscribeEvent
    static void jump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof Player player && HandTruck.pushing(player)) {
            Vec3 motion = player.getDeltaMovement();
            double x = motion.x;
            double z = motion.z;
            if (player.isSprinting()) {
                float angle = player.getYRot() * Mth.DEG_TO_RAD;
                x += Mth.sin(angle) * 0.2;
                z -= Mth.cos(angle) * 0.2;
            }
            player.setDeltaMovement(x, Math.min(motion.y, 0.0), z);
        }
    }

    /**
     * A sneaking bare-handed click beside a truck chooses for it. Not for one who may not build (adventure mode): the
     * click is the game's then, as Nookworks' rope asks mayBuild before it ties or frees a chest (the CLI team's review
     * of 2026-12-19: a chest came out of a boat, a block onto a truck, in adventure mode). With an empty truck parked a
     * little too far from a block it could take ({@link #justOutOfReach}), the click is taken too and its player told to
     * bring the truck closer (the user, 2026-12-22: the chest opened, and nothing said why it was not chosen).
     */
    @SubscribeEvent
    static void clickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || player.isSpectator()
                || !player.mayBuild()) {
            return;
        }
        Level level = event.getLevel();
        HandTruck truck = beside(level, event.getPos(), event.getFace());
        if (truck == null) {
            boolean nearly = justOutOfReach(level, event.getPos());
            if (nearly) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            if (player instanceof ServerPlayer server) {
                dropChoices(level, player, null);
                if (nearly) {
                    HandTruck.tell(server, Component.translatable("message.nooktech.hand_truck.closer"));
                }
            }
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer server) {
            dropChoices(level, player, truck);
            truck.choose(server, cellFor(truck, level, event.getPos(), event.getFace()));
        }
    }

    /**
     * Whether an empty truck is parked a little too far from the block at {@code clicked} to take it
     * ({@link HandTruck#nearly}), that block one a truck carries by its shape and tags (Nookworks' Carrying#couldCarry,
     * the same on both sides). Not a loaded truck, whose click would pick a spot and opens nothing; and not a block that
     * gives something back to a sneaking empty hand (Nookworks' SneakEmptyHand: an Iron Pot, a Hand Quern), whose click
     * out of a truck's reach is that taking back.
     */
    public static boolean justOutOfReach(Level level, BlockPos clicked) {
        BlockState state = level.getBlockState(clicked);
        if (!Carrying.couldCarry(state) || dev.nookworks.feature.SneakEmptyHand.takesWithSneak(state.getBlock())) {
            return false;
        }
        AABB around = new AABB(clicked).inflate(HandTruck.BESIDE + HandTruck.NEARLY + 1.0);
        return !level.getEntitiesOfClass(HandTruck.class, around, t -> !t.isRemoved() && !t.held() && !t.loaded() && t.nearly(clicked)).isEmpty();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void clickEntity(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        Entity vehicle = event.getTarget();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || player.isSpectator()
                || !player.mayBuild()) {
            return;
        }
        boolean full = ChestVehicles.holdsChest(vehicle);
        if (full ? ChestVehicles.isTied(vehicle) : !ChestVehicles.carriesNoChest(vehicle)) {
            return;
        }
        if (ChestVehicles.counterpart(vehicle, !full) == null
                || !net.minecraft.world.entity.Leashable.leashableInArea(vehicle, l -> l.getLeashHolder() == player).isEmpty()) {
            return;
        }
        Level level = event.getLevel();
        HandTruck truck = besideVehicle(level, vehicle, !full);
        if (truck == null) {
            if (player instanceof ServerPlayer) {
                dropChoices(level, player, null);
            }
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer server) {
            dropChoices(level, player, truck);
            truck.chooseVehicle(server, vehicle);
        }
    }

    /**
     * The nearest truck parked beside {@code vehicle}'s chest, or where its chest would ride, loaded ({@code loaded}: to
     * put its load in - one carrying a plain chest before any other, which would only be told no) or empty (to take the
     * chest on); null when none is.
     */
    public static @Nullable HandTruck besideVehicle(Level level, Entity vehicle, boolean loaded) {
        BlockPos cell = ChestVehicles.chestCell(vehicle);
        HandTruck best = null;
        double nearest = Double.MAX_VALUE;
        boolean bestFits = false;
        for (HandTruck truck : level.getEntitiesOfClass(HandTruck.class, new AABB(cell).inflate(HandTruck.BESIDE + 2.0),
                t -> !t.isRemoved() && !t.held() && t.loaded() == loaded && t.beside(cell))) {
            boolean fits = !loaded || truck.carriesOneChest();
            double far = truck.distanceToSqr(Vec3.atCenterOf(cell));
            if (fits && !bestFits || fits == bestFits && far < nearest) {
                nearest = far;
                best = truck;
                bestFits = fits;
            }
        }
        return best;
    }

    /**
     * The cell a click on {@code clicked}'s {@code face} picks for {@code truck}: the block clicked, to load; loaded, the
     * spot the face looks into - or the block clicked itself, one a block could be placed into (grass, snow).
     */
    public static BlockPos cellFor(HandTruck truck, Level level, BlockPos clicked, @Nullable Direction face) {
        if (!truck.loaded() || face == null || level.getBlockState(clicked).canBeReplaced()) {
            return clicked.immutable();
        }
        return clicked.relative(face);
    }

    /** The nearest truck parked (not pushed) beside what a click on {@code clicked}'s {@code face} picks for it, or null. */
    public static @Nullable HandTruck beside(Level level, BlockPos clicked, @Nullable Direction face) {
        HandTruck best = null;
        double nearest = Double.MAX_VALUE;
        AABB around = new AABB(clicked).inflate(HandTruck.BESIDE + 2.0);
        for (HandTruck truck : level.getEntitiesOfClass(HandTruck.class, around, t -> !t.isRemoved() && !t.held())) {
            BlockPos cell = cellFor(truck, level, clicked, face);
            if (truck.beside(cell)) {
                double far = truck.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(cell));
                if (far < nearest) {
                    nearest = far;
                    best = truck;
                }
            }
        }
        return best;
    }

    /** {@code player}'s choices on trucks round them dropped, but on {@code except}. */
    static void dropChoices(Level level, Player player, @Nullable HandTruck except) {
        for (HandTruck truck : level.getEntitiesOfClass(HandTruck.class, player.getBoundingBox().inflate(HandTruck.CHOICE_REACH + 4.0),
                t -> t != except && t.choiceOf(player))) {
            truck.clearChoice();
        }
    }
}
