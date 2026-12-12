package dev.nooktech.power;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * How far into a machine's block Nookworks' Energy Cable is drawn, so that its flange meets the machine's side where that
 * stands back from the block (client.EnergyCablePlugModel). Kept apart from the client's model for its GameTest.
 */
public final class CableReach {
    /**
     * The deepest side the cable is drawn to, in pixels: a Ropeway Pier's chute. tools/gen_models_storage.py makes a
     * model for each pixel of it ({@link #model}).
     */
    public static final int DEEPEST = 10;
    /** What a side may stand back, in pixels, and still count as at the pixel before: a lamp or a dial's glass proud of it. */
    private static final float SLACK = 0.2F;

    /**
     * How many pixels into the block the cable is drawn for its side {@code side}, {@code in} blocks back from the block's
     * face: to the whole pixel past it, the flange half let into a side that stands at a half; none for a side at the
     * face, or deeper than {@link #DEEPEST}. At a top or an underside a pixel at most: a machine's works move there - the
     * Electric Sifter's tray, the Pumpkin Carver's pumpkin - drawn by its renderer, not its model, and a cable drawn down
     * to the model under them would run through them.
     */
    public static int pixels(Direction side, float in) {
        int pixels = Mth.ceil(in * 16 - SLACK);
        return pixels < 0 || pixels > (side.getAxis().isVertical() ? 1 : DEEPEST) ? 0 : pixels;
    }

    /** The cable's side drawn {@code pixels} into the block beside it, under models/. */
    public static String model(int pixels) {
        return "block/energy_cable_side_sunk" + (pixels == 1 ? "" : "_" + pixels);
    }

    private CableReach() {}
}
