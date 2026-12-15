package dev.nooktech.kinetic;

import dev.nooktech.NookTech;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.cooking.HandMachineBlock;
import dev.nookworks.crop.RicePolisherBlock;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.oil.OilPressBlock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * A Nookworks Motor clicked opens the screen the add-on gives it ({@link MotorMenu}), where Nookworks only said its status
 * in the action bar - which the screen says too - whatever is held (the click rules agreed with Nookworks, 2026-11-05;
 * it opened for an empty hand only), its speed gear fitted there. Crouching, with Nookworks' Wrench (which turns it), or
 * with what is there to be set on its shaft ({@link #setOnIt}), as before.
 * <p>
 * Opened in the block's turn of the click (NeoForge's UseItemOnBlockEvent, its BLOCK phase), as Nookworks' own machines
 * open theirs from their block: an item's own use on a block goes first - the Oil Can oiling it, Soap washing it, a Label
 * set where the face is clicked - and a claim that says no to the block's use is minded. Opened as the click came in
 * (RightClickBlock), it was ahead of both (r21 review, X06-3, X08-2).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class MotorScreens {
    private MotorScreens() {}

    @SubscribeEvent
    static void use(UseItemOnBlockEvent event) {
        Player player = event.getPlayer();
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK || player == null || event.getHand() != InteractionHand.MAIN_HAND
                || player.isSecondaryUseActive() || event.getItemStack().is(Tags.Items.TOOLS_WRENCH) || setOnIt(player, event.getItemStack())
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof MotorBlock)
                || !(event.getLevel().getBlockEntity(event.getPos()) instanceof MotorBlockEntity motor)) {
            return;
        }
        event.cancelWithResult(InteractionResult.SUCCESS);
        if (!event.getLevel().isClientSide()) {
            open(player, motor);
        }
    }

    /**
     * Whether {@code player} holds what goes on a Motor (in the main hand, or the off hand with the main hand empty), set
     * against it without a sneak: a Shaft, as against a Clutch or a Reversing Gear - every shaft line starts at a Motor, and
     * the Shaft takes its axis from the face clicked (the user, 2026-11-06: as the review proposed, D11-1) - and Nookworks'
     * Drive Wheel and hand machines, which its next version sets on a Motor at a click, the shaft coming round to them (the
     * user, 2026-12-15). The add-on's other drive parts are set against it sneaking, as against a Clutch.
     */
    private static boolean setOnIt(Player player, ItemStack held) {
        return goesOnMotor(held) || held.isEmpty() && goesOnMotor(player.getOffhandItem());
    }

    private static boolean goesOnMotor(ItemStack stack) {
        return stack.is(TecItems.SHAFT.get()) || stack.getItem() instanceof BlockItem item
                && (item.getBlock() instanceof DriveWheelBlock || item.getBlock() instanceof HandMachineBlock
                || item.getBlock() instanceof RicePolisherBlock || item.getBlock() instanceof OilPressBlock);
    }

    /** Opens {@code motor}'s screen for {@code player} (on the server). */
    public static void open(Player player, MotorBlockEntity motor) {
        Upgrades.handBack(motor, player);
        boolean geared = TecStartupConfig.machineUpgrades();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> new MotorMenu(id, inventory, motor),
                motor.getName()), buf -> {
                    buf.writeBlockPos(motor.getBlockPos());
                    buf.writeBoolean(geared);
                });
    }
}
