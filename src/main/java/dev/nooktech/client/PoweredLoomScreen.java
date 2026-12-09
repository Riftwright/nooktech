package dev.nooktech.client;

import java.util.List;

import dev.nooktech.client.databank.BankMachineScreen;
import dev.nooktech.client.loom.BannerArt;
import dev.nooktech.client.loom.LoomDesignScreen;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.loom.BannerDesign;
import dev.nooktech.loom.PoweredLoomBlockEntity;
import dev.nooktech.loom.PoweredLoomMenu;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;

/**
 * The Powered Loom's screen, under three tabs. Its work page holds its stock: the plain banner, a dye's slot a layer
 * (each showing, faded, the dye that layer takes; one the design does not use, or a hidden layer's, veiled), the banner pattern item, the
 * arrow and the banner it weaves. Its Design tab opens the design's own screen ({@link LoomDesignScreen}), larger than
 * a machine's panel; the Data Bank's page shows the banner pattern items it holds.
 */
public class PoweredLoomScreen extends BankMachineScreen<PoweredLoomMenu> {
    private static final int PREVIEW_Y = 22;
    // ---- the Data Bank's page
    private static final int GRID_X = 8;
    private static final int GRID_Y = 20;
    private static final int COLUMNS = 5;
    private static final int ROWS = 4;
    private static final int BANK_PREVIEW_X = 118;
    /** The veil over a stock slot the design does not use. */
    private static final int UNUSED = 0x9A1B1D21;

    private int bankScroll;
    /** Set while this screen gives way to the design's: the menu stays open under it. */
    private boolean toDesign;

    public PoweredLoomScreen(PoweredLoomMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected List<Component> ownPages() {
        return List.of(Component.translatable("gui.nooktech.powered_loom.tab.design"));
    }

    /** Three tabs: the work page's reads "Loom", the machine's whole name being the screen's title under it. */
    @Override
    protected Component workTabTitle() {
        return Component.translatable("gui.nooktech.powered_loom.tab.work");
    }

    @Override
    protected boolean opensElsewhere(int page) {
        if (page != PoweredLoomMenu.DESIGN_PAGE) {
            return false;
        }
        this.toDesign = true;
        this.minecraft.gui.setScreen(new LoomDesignScreen(this.menu, this.title));
        return true;
    }

    /**
     * Gone for the design's screen, the menu is not let go on this side as a closed screen's is: it is still open, the
     * player still at the loom (letting it go here would hand back, on this side alone, what a tab of Nookworks' holds).
     */
    @Override
    public void removed() {
        if (!this.toDesign) {
            super.removed();
        }
    }

    // ---------------------------------------------------------------- the work page

    @Override
    protected void extractWork(GuiGraphicsExtractor g, int x, int y) {
        super.extractWork(g, x, y);
        for (int i = 0; i < PoweredLoomBlockEntity.DYES; i++) {
            Slot slot = this.menu.slots.get(PoweredLoomBlockEntity.FIRST_DYE + i);
            if (!slot.hasItem() && !this.woven(i)) {
                g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, UNUSED);
            }
        }
    }

    /** Whether the design weaves layer {@code layer}: one it has, not hidden. */
    private boolean woven(int layer) {
        List<BannerDesign.Layer> layers = this.menu.design().layers();
        return layer < layers.size() && !layers.get(layer).hidden();
    }

    @Override
    protected boolean isFitting(Slot slot) {
        return slot.index == PoweredLoomBlockEntity.PATTERN || super.isFitting(slot);
    }

    /** Its empty slots show, faded, what goes in: the plain banner, each layer's dye, a banner pattern item; its result the banner. */
    @Override
    protected ItemStack hint(Slot slot) {
        BannerDesign design = this.menu.design();
        if (slot.index == PoweredLoomBlockEntity.BANNER) {
            return design.plain();
        }
        if (slot.index >= PoweredLoomBlockEntity.FIRST_DYE && slot.index < PoweredLoomBlockEntity.FIRST_DYE + PoweredLoomBlockEntity.DYES) {
            int layer = slot.index - PoweredLoomBlockEntity.FIRST_DYE;
            return layer < design.layers().size() ? new ItemStack(BannerArt.dye(design.layers().get(layer).colour())) : ItemStack.EMPTY;
        }
        if (slot.index == PoweredLoomBlockEntity.PATTERN) {
            List<Item> all = this.all();
            return all.isEmpty() ? ItemStack.EMPTY : new ItemStack(all.get((int) (System.currentTimeMillis() / 1_000 % all.size())));
        }
        if (slot.index == PoweredLoomBlockEntity.OUTPUT) {
            return design.woven().isEmpty() ? ItemStack.EMPTY : design.banner(this.minecraft.level.registryAccess());
        }
        return super.hint(slot);
    }

    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        if (slot.index == PoweredLoomBlockEntity.OUTPUT) {
            return AutoCrafterBlockEntity.makes(hint).withStyle(ChatFormatting.GRAY);
        }
        if (slot.index == PoweredLoomBlockEntity.PATTERN) {
            return Component.translatable("gui.nooktech.powered_loom.slot.pattern").withStyle(ChatFormatting.GRAY);
        }
        return super.takes(slot, hint);
    }

    @Override
    protected void workTooltip(List<Component> lines, int mouseX, int mouseY) {
        super.workTooltip(lines, mouseX, mouseY);
        Slot slot = this.getRawHoveredSlot();
        if (slot == null || slot.hasItem() || slot.index < PoweredLoomBlockEntity.FIRST_DYE || slot.index >= PoweredLoomBlockEntity.FIRST_DYE + PoweredLoomBlockEntity.DYES) {
            return;
        }
        int layer = slot.index - PoweredLoomBlockEntity.FIRST_DYE;
        if (layer >= this.menu.design().layers().size()) {
            if (lines.isEmpty()) {
                lines.add(Component.translatable("gui.nooktech.powered_loom.slot.unused").withStyle(ChatFormatting.GRAY));
            }
        } else if (!this.woven(layer)) {
            lines.add(Component.translatable("gui.nooktech.powered_loom.slot.hidden").withStyle(ChatFormatting.GRAY));
        }
    }

    // ---------------------------------------------------------------- the Data Bank's page

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.onBankPage() && this.isHovering(GRID_X, GRID_Y, COLUMNS * CELL + 4, ROWS * CELL, x, y)) {
            this.bankScroll = this.gridScrolled(this.bankScroll, scrollY, COLUMNS, ROWS);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    protected void extractBankPage(GuiGraphicsExtractor g, int x, int y) {
        List<Item> learnt = this.menu.learnt();
        this.bankScroll = this.gridScrolled(this.bankScroll, 0, COLUMNS, ROWS);
        this.grid(g, x, y, GRID_X, GRID_Y, COLUMNS, ROWS, this.bankScroll, learnt, null);
        g.text(this.font, this.count(learnt), x + PoweredLoomMenu.COLLECT_X + 22, y + PoweredLoomMenu.COLLECT_Y + 4, MachineStyle.TEXT, false);
        // the pattern of the item under the pointer, in black on a white banner
        MachineStyle.well(g, x + BANK_PREVIEW_X - 1, y + PREVIEW_Y - 1, BannerArt.FLAG_W * 2 + 2, BannerArt.FLAG_H * 2 + 2);
        int at = this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.bankScroll, this.lastX, this.lastY);
        HolderSet<BannerPattern> given = at < 0 ? null : new ItemStack(this.all().get(at)).get(DataComponents.PROVIDES_BANNER_PATTERNS);
        if (given != null && given.size() > 0) {
            Holder<BannerPattern> shown = given.get((int) (System.currentTimeMillis() / 1_500 % given.size()));
            shown.unwrapKey().ifPresent(key -> BannerArt.cloth(g, x + BANK_PREVIEW_X, y + PREVIEW_Y, 2.0F, DyeColor.WHITE,
                    List.of(new BannerDesign.Layer(key.identifier(), DyeColor.BLACK))));
        } else {
            BannerArt.cloth(g, x + BANK_PREVIEW_X, y + PREVIEW_Y, 2.0F, DyeColor.WHITE, List.of());
        }
    }

    @Override
    protected void bankTooltip(List<Component> lines, int mouseX, int mouseY) {
        int at = this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.bankScroll, mouseX, mouseY);
        if (at < 0) {
            return;
        }
        // its name alone, as the Powered Smithing Table's templates (the user, 2026-11-25): the grid shows what is learnt
        lines.add(new ItemStack(this.all().get(at)).getHoverName());
    }

    /** Left of the pointer over the bank's grid, clear of the banner beside it that shows the pattern. */
    @Override
    protected boolean tooltipLeft(int mouseX, int mouseY) {
        return this.onBankPage() && this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.bankScroll, mouseX, mouseY) >= 0;
    }
}
