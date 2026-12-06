package dev.nooktech.steel;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecFluids;
import dev.nookworks.block.Clicks;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Bottles;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * A full bucket or bottle clicked on a machine holding a liquid (the Coke Oven, the Tar Still): poured into its tanks as
 * they allow - the still's tar - the empty container handed back, as on Nookworks' tanks; when nothing moves, why is
 * said. A bottle is a quarter of a bucket, which bottle holds which liquid read from Nookworks' bottle table
 * ({@link Bottles}). Nothing is drawn out by a click (the user's rule of 2026-11-08, DECISIONS: "Liquids, bottles and
 * buckets in both mods' machines"): an empty bucket or bottle opens the machine's screen as a bare hand does, where its
 * gauge draws - until the Liquid tab takes that over - or the liquid is piped to a tank and drawn there.
 */
final class Liquids {
    /** Whether {@code stack} is a filled bucket or bottle - or another mod's container - holding a liquid to pour in. */
    static boolean poursLiquid(ItemStack stack) {
        return poured(stack) != null;
    }

    /** What {@code stack} would pour: a bottle's liquid by Nookworks' table, else what its fluid capability holds; null for nothing. */
    private static @Nullable Fluid poured(ItemStack stack) {
        Fluid bottled = Bottles.fluidOf(stack);
        if (bottled != null) {
            return bottled;
        }
        var held = FluidUtil.getFirstStackContained(stack);
        return held.isEmpty() ? null : held.getFluid();
    }

    static InteractionResult click(Level level, BlockPos pos, Player player, InteractionHand hand, ResourceHandler<FluidResource> tanks) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS; // the client does not know how full it is: the server decides
        }
        ItemStack stack = player.getItemInHand(hand);
        Fluid bottled = Bottles.fluidOf(stack);
        if (bottled != null) {
            if (!Move.insertExactly(tanks, FluidResource.of(bottled), TecFluids.BOTTLE)) {
                return refused(player);
            }
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        // the tanks as the hand meets them: poured into, never drawn from
        if (FluidUtil.interactWithFluidHandler(player, hand, pos, dev.nookworks.fluid.Tanks.fillOnly(tanks), null)) {
            return InteractionResult.SUCCESS;
        }
        return refused(player);
    }

    /** A click that moved nothing, and why, over the hotbar (the click rules: none refused without a word). */
    private static InteractionResult refused(Player player) {
        player.sendOverlayMessage(Component.translatable("message.nooktech.tank_cannot"));
        return Clicks.REFUSED;
    }

    private Liquids() {}
}
