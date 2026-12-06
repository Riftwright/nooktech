package dev.nooktech.dye;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
        return this.colour.getTextureDiffuseColor() | 0xFF000000;
    }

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
