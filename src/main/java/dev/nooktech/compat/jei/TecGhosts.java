package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.compat.recipes.TecDrops;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

/**
 * An item dragged from JEI's list onto a screen of the add-on's: a cell of the Auto Crafter's pattern, a stock ghost
 * slot. Where it lands and what it does there is {@link TecDrops}', which REI reads too.
 */
final class TecGhosts<S extends AbstractContainerScreen<?>> implements IGhostIngredientHandler<S> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(S screen, ITypedIngredient<I> ingredient, boolean doStart) {
        List<Target<I>> targets = new ArrayList<>();
        if (!(ingredient.getIngredient() instanceof ItemStack)) {
            return targets;
        }
        for (TecDrops.Target drop : TecDrops.targets(screen)) {
            Rect2i area = new Rect2i(drop.x(), drop.y(), 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I dropped) {
                    if (dropped instanceof ItemStack stack) {
                        drop.drop().accept(stack);
                    }
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {}
}
