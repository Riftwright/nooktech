package dev.nooktech.packing;

import java.util.function.Consumer;

import dev.nooktech.machine.TecText;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A Cargo Bale (貨物ベール, {@link Bales}): one kind of item, up to eight stacks of it, wrapped and tied with Iron Wire by
 * a Ropeway Station with a Nookworks Baler beside it. Named after what it holds; used in hand, it is opened - its
 * contents into the inventory, what does not fit at the user's feet (a creative player's kept in the bale: Bales#openFor)
 * - and its wire is gone. One to a slot, and into no
 * shulker box, bundle, barrel or crate, nor another bale.
 */
public class BaleItem extends Item {
    public BaleItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        BaleContents held = Bales.contents(stack);
        return held == null ? super.getName(stack) : Component.translatable("item.nooktech.bale.of", held.item().getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        BaleContents held = Bales.contents(stack);
        if (held == null) {
            lines.accept(Component.translatable("tooltip.nooktech.bale.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        int max = Math.max(1, held.item().getMaxStackSize());
        lines.accept(Component.translatable("tooltip.nooktech.bale.holds", held.item().getHoverName(), TecText.number(held.count()),
                TecText.number((held.count() + max - 1) / max)).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("tooltip.nooktech.bale.open").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Bales.contents(stack) == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            if (!Bales.openFor(player, hand)) {
                return InteractionResult.FAIL;
            }
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.8F, 0.9F);
        }
        return InteractionResult.SUCCESS;
    }
}
