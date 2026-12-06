package dev.nooktech.monitor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

/**
 * The sixteen colours a Monitor's text and background are chosen from: the dyes', in the creative tab's order, each
 * tuned to read as light on a screen rather than as cloth (white a little warm, black not quite black, the darks lifted
 * a step). Named by vanilla's own colour names.
 */
public final class MonitorPalette {
    public static final int SIZE = 16;
    public static final int WHITE = 0;
    public static final int BLACK = 3;

    private static final DyeColor[] DYES = {DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK, DyeColor.BROWN, DyeColor.RED,
        DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.LIME, DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE,
        DyeColor.MAGENTA, DyeColor.PINK};
    private static final int[] RGB = {0xF4F3EE, 0xB9BDC3, 0x6C727B, 0x121417, 0x8C5B34, 0xE0443A, 0xF2892A, 0xF7D53E, 0x8FDA3E, 0x3F9A3B,
        0x23A6AE, 0x62BAF2, 0x3B5FD8, 0x8A4BC9, 0xC94BC1, 0xF39CC1};

    /** Colour {@code index} as opaque ARGB; an index out of range is white. */
    public static int argb(int index) {
        return 0xFF000000 | RGB[index >= 0 && index < SIZE ? index : WHITE];
    }

    /** Colour {@code index}'s name, as vanilla names its dye's colour. */
    public static Component name(int index) {
        return Component.translatable("color.minecraft." + DYES[index >= 0 && index < SIZE ? index : WHITE].getName());
    }

    private MonitorPalette() {}
}
