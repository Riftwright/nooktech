package dev.nooktech.transport;

import java.util.UUID;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecComponents;
import dev.nookworks.item.WrenchItem;
import dev.nookworks.item.WrenchMode;
import dev.nookworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Setting a Coordinate Transporter's coordinates with Nookworks' Wrench (in its Adjust mode): sneak-click the transporter
 * and the Wrench holds it ({@link TecComponents#TRANSPORTER_LINK}); each click on a block face then adds the cell in front
 * of that face, the exit there facing into the block clicked; sneak-click the transporter again to end. A click on an exit
 * with the Wrench turns it to face the next way. Caught before the Wrench's own turning (NeoForge's RightClickBlock), on
 * both sides, so a client does not swing it into a turn the server does not make.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class TransporterLinking {
    private TransporterLinking() {}

    @SubscribeEvent
    static void clickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        // a spectator's click comes here too: the game asks whether they are one after this (the review of 2026-12-14)
        if (!stack.is(ModItems.WRENCH.get()) || WrenchItem.mode(stack) != WrenchMode.ADJUST || event.getEntity().isSpectator()) {
            return;
        }
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        GlobalPos link = stack.get(TecComponents.TRANSPORTER_LINK.get());
        boolean onTransporter = level.getBlockState(pos).getBlock() instanceof CoordinateTransporterBlock;
        boolean onExit = level.getBlockState(pos).getBlock() instanceof TransporterExitBlock;
        if (onTransporter && player.isShiftKeyDown()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof CoordinateTransporterBlockEntity transporter) {
                GlobalPos here = GlobalPos.of(level.dimension(), pos);
                if (here.equals(link)) {
                    stack.remove(TecComponents.TRANSPORTER_LINK.get());
                    tell(player, Component.translatable("message.nooktech.transporter.link_end", transporter.targets().size()));
                } else if (mayUse(player, transporter)) {
                    stack.set(TecComponents.TRANSPORTER_LINK.get(), here);
                    tell(player, Component.translatable("message.nooktech.transporter.link_start", transporter.targets().size(),
                            CoordinateTransporterBlockEntity.TARGETS));
                } else {
                    tell(player, Component.translatable("message.nooktech.transporter.not_yours").withStyle(ChatFormatting.RED));
                }
            }
            return;
        }
        if (onExit && link == null) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof TransporterExitBlockEntity exit) {
                CoordinateTransporterBlockEntity transporter = exit.source();
                if (transporter != null && mayUse(player, transporter) && transporter.turnAt(pos)) {
                    CoordinateTransporterBlockEntity.Target target = transporter.at(pos);
                    tell(player, Component.translatable("message.nooktech.transporter.turned", MachineFrame.describe(transporter.front(), target.facing())));
                }
            }
            return;
        }
        if (link == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(level instanceof ServerLevel)) {
            return;
        }
        if (!link.dimension().equals(level.dimension()) || !level.isLoaded(link.pos())
                || !(level.getBlockEntity(link.pos()) instanceof CoordinateTransporterBlockEntity transporter)) {
            stack.remove(TecComponents.TRANSPORTER_LINK.get());
            tell(player, Component.translatable("message.nooktech.transporter.link_lost").withStyle(ChatFormatting.RED));
            return;
        }
        if (!mayUse(player, transporter)) {
            // a Wrench set to a transporter by its owner, in another's hand now: it sets nothing
            stack.remove(TecComponents.TRANSPORTER_LINK.get());
            tell(player, Component.translatable("message.nooktech.transporter.not_yours").withStyle(ChatFormatting.RED));
            return;
        }
        Direction face = event.getFace() == null ? Direction.UP : event.getFace();
        BlockPos cell = pos.relative(face);
        CoordinateTransporterBlockEntity.Refusal refusal = transporter.add(cell.subtract(link.pos()), face.getOpposite());
        if (refusal == CoordinateTransporterBlockEntity.Refusal.NONE) {
            tell(player, Component.translatable("message.nooktech.transporter.added",
                    MachineFrame.describeOffset(transporter.front(), cell.subtract(link.pos())),
                    transporter.targets().size(), CoordinateTransporterBlockEntity.TARGETS));
        } else {
            tell(player, Component.translatable("message.nooktech.transporter.refused." + refusal.name().toLowerCase(java.util.Locale.ROOT),
                    CoordinateTransporterBlockEntity.RANGE).withStyle(ChatFormatting.RED));
        }
    }

    /** Whether {@code player} may set {@code transporter}'s coordinates: its owner, one it has none of, or an operator. */
    static boolean mayUse(Player player, CoordinateTransporterBlockEntity transporter) {
        UUID owner = transporter.owner();
        return owner == null || owner.equals(player.getUUID()) || player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    private static void tell(Player player, Component message) {
        player.sendOverlayMessage(message);
    }
}
