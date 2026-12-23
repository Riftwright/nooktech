package dev.nooktech.compat.recipes;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.drawing.WireDrawing;
import dev.nooktech.registry.TecItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * The Wire Drawer's page, for every recipe viewer (JEI's WireDrawingCategory, REI's ReiWire): one item in, its wire out
 * (the data map {@code nooktech:wire_drawing}), laid out as Nookworks' crushing page is, the arrow running at its
 * ungeared pace.
 */
public final class WirePages {
    public static final Identifier ID = NookTech.id("wire_drawing");
    public static final int WIDTH = 82;
    public static final int HEIGHT = 26;
    /** Where the item, the arrow and the wire stand. */
    public static final int INPUT_X = 1;
    public static final int ARROW_X = 26;
    public static final int OUTPUT_X = 61;
    public static final int Y = 5;
    public static final int TICKS = WireDrawerBlockEntity.TICKS_PER_INGOT;

    public record Recipe(ItemStack input, ItemStack output) {}

    public static Component title() {
        return Component.translatable("block.nooktech.wire_drawer");
    }

    public static ItemLike icon() {
        return TecItems.WIRE_DRAWER.get();
    }

    /** Every drawing the map has, as the machine reads it; none while the Wire Drawer's part is off. */
    public static List<Recipe> recipes() {
        if (!TecParts.enabled(TecParts.WIRE_DRAWER)) {
            return List.of();
        }
        return WireDrawing.recipes().stream().map(pair -> new Recipe(pair[0], pair[1])).toList();
    }

    private WirePages() {}
}
