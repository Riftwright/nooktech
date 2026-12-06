package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.brewing.AutoBrewerBlockEntity;
import dev.nooktech.brewing.AutoBrewerMenu;
import dev.nooktech.machine.TecStatus;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Auto Brewer's screen (the user's mock-up, 2026-10-26; used from the bottom up, 2026-10-28): its column of four
 * ingredient places at the left, numbered 1 at the bottom to 4 at the top beside them (the number of the place the chain
 * is at lit in brass), the arrow, and the three bottles. A click on an empty place with nothing held closes it, as a
 * Crafter's slot: an iron lid with a brass handle drawn over it; a click opens it again. An empty open place shows faded
 * the kind it remembers (or the usual ingredients of its place in turn: nether wart at the bottom, gunpowder at the top -
 * TecHints). The status names the ingredient being brewed with, or the place the chain waits at.
 */
public class AutoBrewerScreen extends TecMachineScreen<AutoBrewerMenu> {
    /** A place's number: right of its slot, its middle on the slot's. */
    private static final int NUMBER_DX = 20;
    private static final int LID = 0xFF3B4048;
    private static final int LID_LIGHT = 0xFF5A616B;
    private static final int LID_SHADE = 0xFF24272C;
    private static final int RIVET = 0xFF8A919B;
    private static final int BRASS = 0xFFB08A3E;
    private static final int BRASS_LIT = 0xFFE2C27A;
    private static final int BRASS_DARK = 0xFF6E5424;

    public AutoBrewerScreen(AutoBrewerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private Slot place(int place) {
        return this.menu.slots.get(AutoBrewerBlockEntity.INGREDIENT + place);
    }

    /** The ingredient place of {@code slot}, or -1 for another slot. */
    private static int placeOf(@Nullable Slot slot) {
        int place = slot == null ? -1 : slot.index - AutoBrewerBlockEntity.INGREDIENT;
        return place >= 0 && place < AutoBrewerBlockEntity.INGREDIENTS ? place : -1;
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
        for (int place = 0; place < AutoBrewerBlockEntity.INGREDIENTS; place++) {
            if (this.menu.closed(place)) {
                Slot slot = this.place(place);
                lid(g, x + slot.x, y + slot.y);
            }
        }
    }

    /** A closed place's lid over its 16 x 16: an iron plate, lit at its top and left, riveted, with a brass handle. */
    private static void lid(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 16, y + 16, LID);
        g.fill(x, y, x + 16, y + 1, LID_LIGHT);
        g.fill(x, y + 1, x + 1, y + 16, LID_LIGHT);
        g.fill(x + 1, y + 15, x + 16, y + 16, LID_SHADE);
        g.fill(x + 15, y + 1, x + 16, y + 15, LID_SHADE);
        for (int[] rivet : new int[][] {{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            g.fill(x + rivet[0], y + rivet[1], x + rivet[0] + 1, y + rivet[1] + 1, RIVET);
        }
        g.fill(x + 5, y + 9, x + 6, y + 11, BRASS_DARK);
        g.fill(x + 10, y + 9, x + 11, y + 11, BRASS_DARK);
        g.fill(x + 4, y + 6, x + 12, y + 9, BRASS);
        g.fill(x + 4, y + 6, x + 12, y + 7, BRASS_LIT);
        g.fill(x + 4, y + 8, x + 12, y + 9, BRASS_DARK);
    }

    /** Each place's number beside it, 1 at the bottom: the one the chain is at in brass, a closed one's faint. */
    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        int at = this.menu.extra() - 1;
        for (int place = 0; place < AutoBrewerBlockEntity.INGREDIENTS; place++) {
            Slot slot = this.place(place);
            Component number = Component.literal(Integer.toString(place + 1));
            int colour = place == at ? MachineStyle.TITLE : this.menu.closed(place) ? 0xFF55595F : MachineStyle.DIM;
            g.text(this.font, number, slot.x + NUMBER_DX, slot.y + 4, colour, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int place = placeOf(this.hoveredSlot);
        if (place >= 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.menu.getCarried().isEmpty()
                && !this.place(place).hasItem()) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, AutoBrewerMenu.CLOSE_BUTTON + place);
            this.menu.predictClosed(place);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, this.menu.closed(place) ? 0.8F : 1.0F));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** A closed place shows its lid, no hint; an open one the kind it remembers, else its place's usual ingredients in turn. */
    @Override
    protected ItemStack hint(Slot slot) {
        int place = placeOf(slot);
        if (place >= 0 && this.menu.closed(place)) {
            return ItemStack.EMPTY;
        }
        if (place >= 0 && !this.menu.rememberedKind(place).isEmpty()) {
            return this.menu.rememberedKind(place);
        }
        return super.hint(slot);
    }

    /**
     * An empty place: its number, what it takes (or the kind it remembers) and that a click lids it; a closed one, that it
     * is lidded and a click opens it. Short, over the column it explains (the user, 2026-11-25): the order the places are
     * used in is the numbers' and its JEI page's.
     */
    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        super.tooltip(lines, mouseX, mouseY);
        Slot slot = this.hoveredSlot;
        int place = placeOf(slot);
        if (place < 0 || !lines.isEmpty() || slot.hasItem()) {
            return;
        }
        lines.add(Component.translatable("gui.nooktech.auto_brewer.place", place + 1));
        if (this.menu.closed(place)) {
            lines.add(Component.translatable("gui.nooktech.auto_brewer.closed").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.nooktech.auto_brewer.closed.hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        ItemStack kind = this.menu.rememberedKind(place);
        if (!kind.isEmpty()) {
            lines.add(Component.translatable("gui.nooktech.auto_brewer.remembers", kind.getHoverName()).withStyle(ChatFormatting.GRAY));
        } else {
            ItemStack hint = this.hint(slot);
            if (!hint.isEmpty()) {
                lines.add(this.takes(slot, hint));
            }
        }
        lines.add(Component.translatable("gui.nooktech.auto_brewer.open.hint").withStyle(ChatFormatting.GRAY));
    }

    /** Brewing, it names the ingredient; waiting at an open place, the kind it waits for, or that the place is empty. */
    @Override
    protected @Nullable Component statusDetail() {
        int place = this.menu.extra() - 1;
        if (place >= 0 && place < AutoBrewerBlockEntity.INGREDIENTS) {
            ItemStack held = this.place(place).getItem();
            if (this.menu.status() == TecStatus.RUNNING && !held.isEmpty()) {
                return Component.translatable("gui.nooktech.status.auto_brewer.running.detail", held.getHoverName(), place + 1);
            }
            if (this.menu.status() == TecStatus.NO_INGREDIENT && held.isEmpty()) {
                ItemStack kind = this.menu.rememberedKind(place);
                return kind.isEmpty() ? Component.translatable("gui.nooktech.status.auto_brewer.no_ingredient.open", place + 1)
                        : Component.translatable("gui.nooktech.status.auto_brewer.no_ingredient.waiting", kind.getHoverName(), place + 1);
            }
        }
        return super.statusDetail();
    }
}
