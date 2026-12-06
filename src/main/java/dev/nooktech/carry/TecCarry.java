package dev.nooktech.carry;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.steel.BrickFurnaceBlockEntity;
import dev.nookworks.carry.CarryEvent;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * The add-on's blocks under Nookworks' carried blocks (dev.nookworks.carry: what its rope ties up and the add-on's Hand
 * Truck loads - full blocks and #nookworks:carriable, never #nookworks:not_carriable). Most go as Nookworks' rule gives,
 * their block entity's data whole; these have a word of their own:
 * <ul>
 * <li>a Large Battery goes whole, both halves ({@link CarryEvent.Gather}; its lower half kept standing while its upper is
 * taken off it, BatteryBlockEntity#beforeCarried);</li>
 * <li>a built Coke Oven or Blast Furnace stays: the furnace is the brickwork round its door, and its works stand in the air
 * of it (an unbuilt door goes as any machine);</li>
 * <li>a Tar Still with its tower on it stays: the Distillation Columns and Condenser stand on it.</li>
 * </ul>
 * Linked blocks - poles, anchors, the ropeway's, the Long Hopper's ends - are kept by the tags (gen_data.py:
 * #nookworks:not_carriable, beside Create's #c:relocation_not_supported). The Large Battery, the Chunk Loader and the Mob
 * Data Bank are in Create's tag and in #nookworks:carriable, which Nookworks lets stand over it: a carry moves them whole.
 * A Chunk Loader and a Quarry let their chunks go when taken (CarryAware#beforeCarried), the Quarry's job ending where it
 * is set down; a Block Breaker's cracks go; a Data Bank's hours without power count on the way, as an item's do.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class TecCarry {
    private TecCarry() {}

    /** A Large Battery is carried whole: the half asked about first, the other with it. */
    @SubscribeEvent
    static void gather(CarryEvent.Gather event) {
        BlockState state = event.getState();
        if (state.getBlock() instanceof LargeBatteryBlock battery) {
            for (BlockPos half : battery.blocks(state, event.getPos())) {
                if (event.getLevel().getBlockState(half).is(battery)) {
                    event.set().add(half.immutable());
                }
            }
        }
    }

    /** What may not go for what it is part of: a built furnace, a still under its tower. */
    @SubscribeEvent
    static void check(CarryEvent.Check event) {
        for (BlockPos pos : event.set()) {
            Component why = refusal(event.getLevel(), pos);
            if (why != null) {
                event.refuse(why);
                return;
            }
        }
    }

    /** Why the block at {@code pos} may not be carried for what it is part of, or null. Public for tests. */
    public static @Nullable Component refusal(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if ((state.is(TecBlocks.COKE_OVEN.get()) || state.is(TecBlocks.BLAST_FURNACE.get()))
                && level.getBlockEntity(pos) instanceof BrickFurnaceBlockEntity furnace && furnace.formed()) {
            return Component.translatable("message.nooktech.carry.furnace_built");
        }
        if (state.is(TecBlocks.TAR_STILL.get())) {
            BlockState above = level.getBlockState(pos.above());
            if (above.is(ModBlocks.DISTILLATION_COLUMN.get()) || above.is(ModBlocks.CONDENSER.get())) {
                return Component.translatable("message.nooktech.carry.still_tower");
            }
        }
        return null;
    }
}
