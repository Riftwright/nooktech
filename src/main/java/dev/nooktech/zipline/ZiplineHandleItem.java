package dev.nooktech.zipline;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Zipline Handle: a steel grip under a pulley. Used standing under a Wire Rope strung between two anchors, it hooks
 * on there - the handle stays in hand, its trolley on the cable (ZiplineTrolley) - and the player rides it down, both
 * hands on the grip, until it lets them off by the far anchor or they let go (sneak). The server decides the ride: a
 * player's own game only says whether there was a cable to reach for.
 */
public class ZiplineHandleItem extends Item {
    public ZiplineHandleItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isPassenger() || player.isShiftKeyDown() || player instanceof FakePlayer) {
            return InteractionResult.PASS;
        }
        ZiplineSpans.Reach reach = ZiplineSpans.reach(level, player, level.isClientSide() ? ZiplineSpans.NEAR : ZiplineSpans.NEAR_SERVER);
        if (reach == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            if (reach.ride() == null) {
                player.sendOverlayMessage(Component.translatable("message.nooktech.zipline_handle." + reach.refusal()));
            } else {
                ZiplineTrolley.hookOn(server, player, reach.ride());
            }
        }
        return InteractionResult.CONSUME;
    }
}
