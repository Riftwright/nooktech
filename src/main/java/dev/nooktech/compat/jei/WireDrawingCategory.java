package dev.nooktech.compat.jei;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.drawing.WireDrawerBlockEntity;
import dev.nooktech.drawing.WireDrawing;
import dev.nooktech.registry.TecItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The Wire Drawer: one item in, its wire out (the data map {@code nooktech:wire_drawing}), laid out as Nookworks' crushing
 * page is, the arrow running at its ungeared pace.
 */
public class WireDrawingCategory extends AbstractRecipeCategory<WireDrawingCategory.Recipe> {
    public static final IRecipeType<Recipe> TYPE = IRecipeType.create(NookTech.id("wire_drawing"), Recipe.class);

    public record Recipe(ItemStack input, ItemStack output) {}

    public WireDrawingCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("block.nooktech.wire_drawer"), gui.createDrawableItemLike(TecItems.WIRE_DRAWER.get()), 82, 26);
    }

    /** Every drawing the map has, as the machine reads it; none while the Wire Drawer's part is off. */
    static List<Recipe> recipes() {
        if (!TecParts.enabled(TecParts.WIRE_DRAWER)) {
            return List.of();
        }
        return WireDrawing.recipes().stream().map(pair -> new Recipe(pair[0], pair[1])).toList();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(1, 5).setStandardSlotBackground().add(recipe.input());
        builder.addOutputSlot(61, 5).setOutputSlotBackground().add(recipe.output());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Recipe recipe, IFocusGroup focuses) {
        builder.addAnimatedRecipeArrowWidget(WireDrawerBlockEntity.TICKS_PER_INGOT).setPosition(26, 5);
    }
}
