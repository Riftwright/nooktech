package dev.nooktech.hopper;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.feature.DrawRights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;

/**
 * What a Long Hopper is where it stands - a pipe, an intake or an outlet - and Nookworks' Wrench changing it (the user,
 * 2026-10-25: one item, switched by the Wrench). The Wrench's own grammar is kept: sneak-use on a pipe switches the
 * clicked side off or on (Nookworks' PipeSides, done by the Wrench itself), and on an outlet turns it to its next way; a
 * plain use, free on a pipe since a pipe faces no way, takes any of the three on round pipe, intake, outlet, pipe. Each
 * change is said over the hotbar with a sound, as the Wrench says a pipe's side. What an intake holds - its buffer, its
 * gear and what it had on its way along its line - is given to the player (dropped at their feet when the inventory is
 * full); an outlet's settings go with it; what other intakes had on their way through a pipe made an end goes on to
 * another outlet or back to its intake (LongHopperIntakeBlockEntity#settle), and what was bound for an outlet made a
 * pipe waits for it as for one turned away.
 */
public final class LongHopperRoles {
    public enum Role {
        PIPE, INTAKE, OUTLET;

        /** The next role a plain Wrench use makes it. */
        Role next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    /**
     * Ticks an intake the Wrench makes waits before it takes anything in or sends: a second, time for the click after it
     * on round to an outlet.
     */
    static final int WRENCHED_WAIT = 20;
    /** Ways an outlet goes round under sneak-use of the Wrench, as Nookworks' Wrench takes a facing round: the sides clockwise, then down and up. */
    private static final List<Direction> ROUND = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN, Direction.UP);

    public static @Nullable Role of(BlockState state) {
        if (state.getBlock() instanceof LongHopperPipeBlock) {
            return Role.PIPE;
        }
        if (state.getBlock() instanceof LongHopperIntakeBlock) {
            return Role.INTAKE;
        }
        return state.getBlock() instanceof LongHopperOutletBlock ? Role.OUTLET : null;
    }

    /** Whether {@code stack} is a wrench: Nookworks' and any other mod's in {@code c:tools/wrench}. */
    public static boolean isWrench(ItemStack stack) {
        return stack.is(Tags.Items.TOOLS_WRENCH);
    }

    /**
     * A Long Hopper block's use with {@code stack}: a plain use of a wrench changes its role, a sneak-use of one turns an
     * outlet; null for anything else, which the block handles as it would.
     */
    static @Nullable InteractionResult used(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!isWrench(stack)) {
            return null;
        }
        if (player.isShiftKeyDown()) {
            return of(state) == Role.OUTLET ? turnOutlet(stack, state, level, pos, player, hand, hit) : InteractionResult.PASS;
        }
        return cycle(stack, state, level, pos, player, hand, hit);
    }

    private static boolean mayChange(Level level, BlockPos pos, Player player, ItemStack stack, BlockHitResult hit) {
        return level.mayInteract(player, pos) && player.mayUseItemAt(pos, hit.getDirection(), stack);
    }

    /** Takes the block at {@code pos} on to its next role, giving back what it held. */
    static InteractionResult cycle(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        Role role = of(state);
        if (role == null) {
            return InteractionResult.PASS;
        }
        if (!mayChange(level, pos, player, stack, hit)) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        Role next = role.next();
        if (level.getBlockEntity(pos) instanceof LongHopperIntakeBlockEntity intake) {
            for (ItemStack held : intake.takeEverything()) {
                player.getInventory().placeItemBackInInventory(held, Prediction.SERVER_ONLY);
            }
        }
        BlockState made = stateFor(next, level, pos, hit.getDirection());
        level.setBlock(pos, made, Block.UPDATE_ALL);
        level.invalidateCapabilities(pos);
        if (level.getBlockEntity(pos) instanceof DrawRights.Owned owned) {
            owned.setOwner(player.getUUID()); // made so by this player, as if set down by them
        }
        if (level.getBlockEntity(pos) instanceof LongHopperIntakeBlockEntity intake) {
            intake.pause(WRENCHED_WAIT); // a click on its way round to an outlet takes nothing from the chest over it
        }
        Component said = switch (next) {
            case PIPE -> Component.translatable("message.nooktech.long_hopper.pipe");
            case INTAKE -> Component.translatable("message.nooktech.long_hopper.intake");
            case OUTLET -> Component.translatable("message.nooktech.long_hopper.outlet", direction(made.getValue(LongHopperOutletBlock.FACING)));
        };
        if (next == Role.OUTLET) {
            TecTriggers.did(player, TecTriggers.OUTLET_MADE);
        }
        // the Wrench's click, a step higher for each role on round (its event's own files play as made: 0.625, 0.75, 0.875
        // as heard - steps set when it played a vanilla click at 1.6; the user heard them so and took them, 2026-11-10)
        level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F, switch (next) {
            case PIPE -> 0.625F;
            case INTAKE -> 0.75F;
            case OUTLET -> 0.875F;
        });
        player.sendOverlayMessage(said);
        stack.hurtAndBreak(1, player, hand);
        return InteractionResult.SUCCESS;
    }

    /** Turns an outlet to its next way round, saying which way it now faces. */
    static InteractionResult turnOutlet(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!mayChange(level, pos, player, stack, hit)) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        Direction now = state.getValue(LongHopperOutletBlock.FACING);
        Direction next = ROUND.get((ROUND.indexOf(now) + 1) % ROUND.size());
        level.setBlock(pos, LongHopperOutletBlock.withFeed(level, pos, state.setValue(LongHopperOutletBlock.FACING, next)), Block.UPDATE_ALL);
        level.invalidateCapabilities(pos);
        level.playSound(null, pos, TecSounds.MACHINE_WRENCH_SET.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.nooktech.long_hopper.outlet_turned", direction(next)));
        stack.hurtAndBreak(1, player, hand);
        return InteractionResult.SUCCESS;
    }

    /** A way's name in Nookworks' words, as its Wrench names a pipe's side. */
    private static Component direction(Direction direction) {
        return Component.translatable("direction.nookworks." + direction.getSerializedName());
    }

    /** The block a Long Hopper at {@code pos} becomes as {@code role}, fitted to what is round it. */
    public static BlockState stateFor(Role role, Level level, BlockPos pos, Direction clicked) {
        return switch (role) {
            case PIPE -> Block.updateFromNeighbourShapes(TecBlocks.LONG_HOPPER_PIPE.get().defaultBlockState(), level, pos);
            case INTAKE -> Block.updateFromNeighbourShapes(TecBlocks.LONG_HOPPER_INTAKE.get().defaultBlockState(), level, pos);
            case OUTLET -> LongHopperOutletBlock.withFeed(level, pos, TecBlocks.LONG_HOPPER_OUTLET.get().defaultBlockState()
                    .setValue(LongHopperOutletBlock.FACING, outletFacing(level, pos, clicked)));
        };
    }

    /**
     * Which way a Long Hopper made an outlet at {@code pos} faces - the placing rules it had as an item of its own, read
     * from what is round it now. Its back goes on its line - a pipe open toward it, or an intake beside it or over it (not
     * the intake it stands on, whose funnel is no line) - and its nozzle away from it: the end of a line laid outward from
     * its intake. Of the ways that put its back on its line, one whose front has something that takes items (a chest, a
     * machine) first; of equals, the clicked face's way, then the rest in order. Then one into something that takes items
     * with its line beside it across that way, fed from the side (the user, 2026-10-26: a line's end over a chest bends
     * down into it). Then any that puts its back on its line. With no line beside it at all, into what
     * beside it takes items, else away from the face clicked.
     */
    static Direction outletFacing(Level level, BlockPos pos, Direction clicked) {
        Direction lineOnly = null;
        Direction lineAndTaker = null;
        Direction sideLineAndTaker = null;
        Direction taker = null;
        for (Direction facing : preferring(clicked)) {
            boolean line = onLine(level, pos, facing.getOpposite());
            boolean takes = takes(level, pos, facing);
            if (line && takes && lineAndTaker == null) {
                lineAndTaker = facing;
            }
            if (!line && takes && sideLineAndTaker == null && lineAcross(level, pos, facing)) {
                sideLineAndTaker = facing;
            }
            if (line && lineOnly == null) {
                lineOnly = facing;
            }
            if (!line && takes && taker == null) {
                taker = facing;
            }
        }
        if (lineAndTaker != null) {
            return lineAndTaker;
        }
        if (sideLineAndTaker != null) {
            return sideLineAndTaker; // fed from the side, the line bending into its spout (LongHopperOutletBlock#FEED)
        }
        if (lineOnly != null) {
            return lineOnly;
        }
        return taker != null ? taker : clicked.getOpposite();
    }

    /** Whether a line is beside {@code pos} on a side across {@code facing}: one an outlet facing so is fed from. */
    private static boolean lineAcross(BlockGetter level, BlockPos pos, Direction facing) {
        for (Direction side : Direction.values()) {
            if (side.getAxis() != facing.getAxis() && onLine(level, pos, side)) {
                return true;
            }
        }
        return false;
    }

    /** Every way, the clicked face's first, then the rest in their order. */
    private static List<Direction> preferring(Direction clicked) {
        List<Direction> ways = new java.util.ArrayList<>(List.of(Direction.values()));
        ways.remove(clicked);
        ways.addFirst(clicked);
        return ways;
    }

    /** Whether an outlet at {@code pos} with its back to {@code side} has its back on a line there. */
    private static boolean onLine(BlockGetter level, BlockPos pos, Direction side) {
        return LongHopperOutletBlock.lineOn(level, pos, side);
    }

    /** Whether what is on {@code side} of {@code pos} takes items, other than a pipe or outlet of a Long Hopper. */
    private static boolean takes(Level level, BlockPos pos, Direction side) {
        BlockPos at = pos.relative(side);
        Role there = of(level.getBlockState(at));
        if (there == Role.PIPE || there == Role.OUTLET || there == Role.INTAKE && side != Direction.DOWN) {
            return false;
        }
        return level.getCapability(Capabilities.Item.BLOCK, at, side.getOpposite()) != null;
    }

    private LongHopperRoles() {}
}
