package dev.nooktech.ropeway;

import java.util.List;

import dev.nooktech.registry.TecSounds;
import dev.nookworks.feature.Permission;
import net.minecraft.sounds.SoundSource;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Gondola: an open steel bucket on a grip, hung on a station's wheel by using it on the station. It must be a finished
 * line's station (the cable reaches another), with no gondola already waiting at its wheel; there it waits for cargo or a
 * rider, and that station is its home - it goes out and comes back to it.
 */
public class GondolaItem extends Item {
    public GondolaItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (!(state.getBlock() instanceof RopewayStationBlock)) {
            return InteractionResult.PASS;
        }
        BlockPos foot = RopewayStationBlock.footOf(state, context.getClickedPos());
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        String said = hang(server, context.getPlayer(), context.getItemInHand(), foot);
        return said.isEmpty() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /** Hangs the gondola {@code stack} on the station at {@code foot}: empty if it was, else the key of why not (told). */
    public static String hang(ServerLevel level, Player player, ItemStack stack, BlockPos foot) {
        if (!(level.getBlockEntity(foot) instanceof RopewayStationBlockEntity station)) {
            return "";
        }
        List<BlockPos> line = station.line();
        String refusal = null;
        if (player != null && !Permission.mayBreak(level, foot, player)) {
            refusal = "message.nooktech.gondola.protected";
        } else if (line == null) {
            refusal = "message.nooktech.gondola.no_line";
        } else if (Gondola.dockTaken(level, foot, null)) {
            refusal = "message.nooktech.gondola.taken";
        }
        if (refusal != null) {
            if (player != null) {
                player.sendOverlayMessage(Component.translatable(refusal).withStyle(ChatFormatting.RED));
            }
            return refusal;
        }
        Gondola gondola = Gondola.docked(level, line);
        if (!level.addFreshEntity(gondola)) {
            return "message.nooktech.gondola.taken";
        }
        // hung with the ropeway's own knock of a cable taken on, at the dock: it appeared in silence (r21 review, D13-9)
        level.playSound(null, gondola.getX(), gondola.getY() + 1, gondola.getZ(), TecSounds.ZIPLINE_CABLE_FASTEN.get(), SoundSource.NEUTRAL, 0.9F, 0.8F);
        if (player == null || !player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        return "";
    }
}
