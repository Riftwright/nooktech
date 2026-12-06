package dev.nooktech.kinetic;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;

/**
 * An empty hand's click on a turning part with no screen - a Conveyor Belt, a Loading Arm, a Shaft, a Bevel Gearbox, a
 * Hobson's Joint: what Jade shows of it, said over the hotbar, as Nookworks' machines without a screen say their status.
 * Jade is optional, and a run or a line that stands should not need it to say why. With something to use in hand
 * ({@link #handed}) the click is that thing's - a Shaft or a belt set on against it, Nookworks' Wrench - as with the
 * Clutch's lever.
 */
public final class StatusClick {
    private StatusClick() {}

    /**
     * A click on the block at {@code pos}: said on the server, the hand swung on the client; passed on with something to
     * use in hand ({@link #handed}).
     */
    public static InteractionResult use(Level level, BlockPos pos, Player player) {
        if (handed(player)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Readout readout) {
            Component said = said(readout);
            if (said != null) {
                player.sendOverlayMessage(said);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Whether {@code player}'s click on a part is the thing held's, not the part's: anything in the main hand, or, the
     * main hand empty, a block in the off hand to set on against it - a Shaft, a belt, a torch. The game asks a block's
     * empty-hand use of the main hand only, and taken there it never tries the off hand: a Shaft held there was not set on
     * along a line. Anything else held there - a shield, a totem, food - leaves the click the part's, as vanilla's lever is
     * thrown past it; let by, the click raised the shield, ate the bread or did nothing at all.
     */
    public static boolean handed(Player player) {
        return !player.getMainHandItem().isEmpty() || player.getOffhandItem().getItem() instanceof BlockItem;
    }

    /**
     * Its readout on one line, for the hotbar: the first line, each after it joined on with a dot (a running belt's
     * speed), every line in its own colour and the dots in the quiet one; null where it says nothing.
     */
    public static @Nullable Component said(Readout readout) {
        List<Component> lines = new ArrayList<>();
        readout.readout(lines::add);
        if (lines.isEmpty()) {
            return null;
        }
        Component said = lines.getFirst();
        for (Component line : lines.subList(1, lines.size())) {
            said = Component.translatable("message.nooktech.status_lines", said, line).withColor(TecText.QUIET);
        }
        return said;
    }
}
