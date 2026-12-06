package dev.nooktech.compat.jei;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.TecNetwork;
import dev.nooktech.client.AutoCrafterScreen;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * An item dragged from JEI's list onto a cell of the Auto Crafter's pattern sets that cell, as clicking it there with the
 * item in hand would: a ghost, nothing taken.
 */
final class AutoCrafterGhosts implements IGhostIngredientHandler<AutoCrafterScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(AutoCrafterScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        List<Target<I>> targets = new ArrayList<>();
        if (!(ingredient.getIngredient() instanceof ItemStack)) {
            return targets;
        }
        AutoCrafterMenu menu = screen.getMenu();
        for (int i = 0; i < AutoCrafterBlockEntity.STOCK; i++) {
            int cell = i;
            Slot slot = menu.slots.get(AutoCrafterMenu.PATTERN_SLOT + i);
            Rect2i area = new Rect2i(screen.left() + slot.x, screen.top() + slot.y, 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I dropped) {
                    if (dropped instanceof ItemStack stack) {
                        List<ItemStack> cells = new ArrayList<>();
                        for (int c = 0; c < AutoCrafterBlockEntity.STOCK; c++) {
                            cells.add(c == cell ? stack.copyWithCount(1) : menu.cell(c).copy());
                        }
                        menu.setPattern(cells);
                        ClientPacketDistributor.sendToServer(new TecNetwork.Pattern(menu.containerId, cells));
                    }
                }
            });
        }
        return targets;
    }

    @Override
    public void onComplete() {}
}
