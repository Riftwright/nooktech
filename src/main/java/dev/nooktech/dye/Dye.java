package dev.nooktech.dye;

import java.util.Locale;

import net.minecraft.util.CommonColors;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.ColorCollection;

/**
 * The twelve dyes the Dye Works makes (the user, 2026-11-07), in the order its screen and its turn go: the rainbow's,
 * then brown. Never black (creosote's carbon black, in Nookworks' Sealed Retort), white (a mineral pigment) or the two
 * greys (black and white mixed, as vanilla makes them). Cyan and light blue are copper phthalocyanine and need its Block
 * of Copper; blue, synthetic indigo, needs none.
 */
public enum Dye implements StringRepresentable {
    RED(DyeColor.RED, false),
    ORANGE(DyeColor.ORANGE, false),
    YELLOW(DyeColor.YELLOW, false),
    LIME(DyeColor.LIME, false),
    GREEN(DyeColor.GREEN, false),
    CYAN(DyeColor.CYAN, true),
    LIGHT_BLUE(DyeColor.LIGHT_BLUE, true),
    BLUE(DyeColor.BLUE, false),
    PURPLE(DyeColor.PURPLE, false),
    MAGENTA(DyeColor.MAGENTA, false),
    PINK(DyeColor.PINK, false),
    BROWN(DyeColor.BROWN, false);

    /** The dyes in their order; {@code Dye.ALL[i]} is the one of slot {@code DyeWorksBlockEntity.FIRST_DYE + i}. */
    public static final Dye[] ALL = values();

    public final DyeColor colour;
    /** Whether it is made only with the Block of Copper in the catalyst slot (copper phthalocyanine). */
    public final boolean needsCopper;

    Dye(DyeColor colour, boolean needsCopper) {
        this.colour = colour;
        this.needsCopper = needsCopper;
    }

    public Item item() {
        return Items.DYE.pick(this.colour);
    }

    public ItemStack stack() {
        return new ItemStack(this.item());
    }

    /** Its dye's colour, as vanilla tints with it (a sheep's wool, a leather tunic): opaque RGB. */
    public int rgb() {
        return CommonColors.TEXTURE_TINT_COLORS.pick(this.colour) | 0xFF000000;
    }

    /**
     * Its dye's colour as a sign writes with it: RGB. Vanilla's {@code DyeColor#getTextColor} up to 26.3; since 26.4 the
     * table is the client's sign renderer's alone, so it is kept here, the same sixteen in vanilla's order of dyes.
     */
    public int textRgb() {
        return TEXT_COLOURS.pick(this.colour);
    }

    private static final ColorCollection<Integer> TEXT_COLOURS = new ColorCollection<>(0xFFFFFF, 0xFF681F, 0xFF00FF, 0x9AC0CD, 0xFFFF00,
            0xBFFF00, 0xFF69B4, 0x808080, 0xD3D3D3, 0x00FFFF, 0xA020F0, 0x0000FF, 0x8B4513, 0x00FF00, 0xFF0000, 0x000000);

    /** Its bit in a set of dyes: {@code 1 << ordinal}. */
    public int bit() {
        return 1 << this.ordinal();
    }

    public static Dye byId(int id) {
        return ALL[Math.floorMod(id, ALL.length)];
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
