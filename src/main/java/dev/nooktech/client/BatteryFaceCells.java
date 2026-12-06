package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.BatteryFaceMap;
import dev.nooktech.power.FaceMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * A battery's faces on its screen (BatteryFaceMap's cells), each drawn as the block wears it, pixel for pixel: a face's
 * terminal - its steel flange and pale studs, the collar blue taking in or amber giving out round its copper post, or a
 * blanking plate where the face is off (tools/textures/gen_tec.py's terminal) - and the front its gauge, lit as far as
 * the block's is. Hovered, a cell says what the face does, which way it looks in the world, and how to set it.
 */
final class BatteryFaceCells {
    private static final int EDGE = 0xFF121418;
    private static final int PANEL = 0xFF32353A;
    // Nookworks' machine colours (its gen_machine_faces.py), as the textures have them
    private static final int DARK_HI = 0xFF484C52;
    private static final int DARK = 0xFF32353A;
    private static final int DARK_LO = 0xFF26282C;
    private static final int DARK_DK = 0xFF1A1C1F;
    private static final int STUD_HI = 0xFFDBDEE3;
    private static final int STUD = 0xFFAEB1B6;
    private static final int STUD_LO = 0xFF86898E;
    private static final int STUD_DK = 0xFF595C60;
    private static final int COPPER_HI = 0xFFECA070;
    private static final int COPPER = 0xFFC47046;
    private static final int COPPER_LO = 0xFF924C2E;
    private static final int BRASS_HI = 0xFFEECC74;
    private static final int BRASS = 0xFFC89C44;
    private static final int BRASS_DK = 0xFF60421A;
    private static final int SEG_ON = 0xFF7CEC78;
    private static final int SEG_OFF = 0xFF243A26;
    // the collars: lit, mid, shaded, dark - blue taking in, amber giving out (gen_tec.py's IN_COLLAR, OUT_COLLAR)
    private static final int[] IN = {0xFF5676AA, 0xFF3E5A8C, 0xFF2C4268, 0xFF1E2E4A};
    private static final int[] OUT = {0xFFCC8C46, 0xFFB07230, 0xFF82501E, 0xFF5C3816};
    /** The gauge's glass rows in the front's cell. */
    private static final int GLASS_ROWS = 7;

    /**
     * Draws every cell of the battery {@code state} - a Large Battery's from its two halves, {@code state} the lower and
     * {@code upper} the upper ({@code null} for a one-block battery) - the screen's corner at ({@code x}, {@code y}).
     */
    static void draw(GuiGraphicsExtractor g, int x, int y, BlockState state, @Nullable BlockState upper) {
        for (BatteryFaceMap.Cell cell : BatteryFaceMap.cells(upper != null)) {
            BlockState half = halfOf(cell, state, upper);
            int cx = x + cell.x();
            int cy = y + cell.y();
            g.fill(cx, cy, cx + BatteryFaceMap.CELL, cy + BatteryFaceMap.CELL, EDGE);
            g.fill(cx + 1, cy + 1, cx + BatteryFaceMap.CELL - 1, cy + BatteryFaceMap.CELL - 1, PANEL);
            if (cell.side() == null) {
                gauge(g, cx, cy, half.getValue(BatteryBlock.CHARGE));
            } else {
                terminal(g, cx + 2, cy + 2, BatteryBlock.mode(half, cell.side()));
            }
        }
    }

    /** The block a cell shows: a Large Battery's upper half for its upper cells, else {@code state}. */
    static BlockState halfOf(BatteryFaceMap.Cell cell, BlockState state, @Nullable BlockState upper) {
        return cell.half() == DoubleBlockHalf.UPPER && upper != null ? upper : state;
    }

    /** A terminal, 6 x 6 from ({@code x}, {@code y}), as the block's face shows it. */
    private static void terminal(GuiGraphicsExtractor g, int x, int y, FaceMode mode) {
        g.fill(x + 1, y, x + 5, y + 1, DARK_HI);
        g.fill(x, y + 1, x + 1, y + 5, DARK);
        g.fill(x + 5, y + 1, x + 6, y + 5, DARK_LO);
        g.fill(x + 1, y + 5, x + 5, y + 6, DARK_DK);
        dot(g, x, y, STUD_HI);
        dot(g, x + 5, y, STUD);
        dot(g, x, y + 5, STUD_LO);
        dot(g, x + 5, y + 5, STUD_DK);
        if (mode == FaceMode.OFF) { // the blanking plate
            g.fill(x + 1, y + 1, x + 5, y + 5, DARK_LO);
            g.fill(x + 1, y + 1, x + 4, y + 2, DARK);
            return;
        }
        int[] c = mode == FaceMode.INPUT ? IN : OUT;
        g.fill(x + 1, y + 1, x + 5, y + 2, c[0]);
        g.fill(x + 1, y + 2, x + 2, y + 4, c[1]);
        g.fill(x + 4, y + 2, x + 5, y + 4, c[2]);
        g.fill(x + 1, y + 4, x + 5, y + 5, c[3]);
        dot(g, x + 4, y + 1, c[1]);
        dot(g, x + 1, y + 4, c[2]);
        dot(g, x + 2, y + 2, COPPER_HI);
        dot(g, x + 3, y + 2, COPPER);
        dot(g, x + 2, y + 3, COPPER);
        dot(g, x + 3, y + 3, COPPER_LO);
    }

    /** The front's gauge in its cell: brass rails and bar, its glass lit from the foot as far as the block's segments. */
    private static void gauge(GuiGraphicsExtractor g, int x, int y, int segments) {
        g.fill(x + 2, y + 1, x + 7, y + 2, BRASS_HI);
        dot(g, x + 7, y + 1, BRASS);
        g.fill(x + 2, y + 2, x + 3, y + 9, BRASS);
        g.fill(x + 7, y + 2, x + 8, y + 9, BRASS_DK);
        int lit = segments <= 0 ? 0 : Math.max(1, (segments * GLASS_ROWS + 5) / 6);
        for (int row = 0; row < GLASS_ROWS; row++) {
            int ry = y + 8 - row;
            g.fill(x + 3, ry, x + 7, ry + 1, row < lit ? SEG_ON : SEG_OFF);
        }
    }

    private static void dot(GuiGraphicsExtractor g, int x, int y, int colour) {
        g.fill(x, y, x + 1, y + 1, colour);
    }

    /** The cell the pointer is over, at ({@code mouseX}, {@code mouseY}) from the screen's corner; null if none. */
    static BatteryFaceMap.@Nullable Cell at(int mouseX, int mouseY, boolean tall) {
        for (BatteryFaceMap.Cell cell : BatteryFaceMap.cells(tall)) {
            if (mouseX >= cell.x() && mouseX < cell.x() + BatteryFaceMap.CELL && mouseY >= cell.y() && mouseY < cell.y() + BatteryFaceMap.CELL) {
                return cell;
            }
        }
        return null;
    }

    /**
     * What a hovered cell says: the face and what it does ("Back: gives power out", the Wrench's own words), or that the
     * front is the gauge; which way it looks in the world ("Faces north"), so the cell can be found on the block; and,
     * for a face that can be set, how.
     */
    static void tooltip(List<Component> lines, BlockState state, BatteryFaceMap.Cell cell) {
        BatteryBlock.Side side = cell.side();
        Component name = side == null ? null : state.getBlock() instanceof BatteryBlock battery ? battery.faceName(state, side) : side.displayName();
        lines.add(side == null ? Component.translatable("message.nooktech.battery.gauge")
                : Component.translatable(BatteryBlock.mode(state, side).translationKey(), name));
        Direction toward = cell.toward(state.getValue(TecMachineBlock.FACING));
        lines.add(Component.translatable("gui.nooktech.battery.toward", Component.translatable("direction.nookworks." + toward.getSerializedName()))
                .withStyle(ChatFormatting.GRAY));
        if (side != null) {
            lines.add(Component.translatable("gui.nooktech.battery.face_hint").withStyle(ChatFormatting.GRAY));
        }
    }

    private BatteryFaceCells() {}
}
