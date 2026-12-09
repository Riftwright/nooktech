package dev.nooktech.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.woodcutting.WoodcutterBlockEntity;
import dev.nooktech.woodcutting.WoodcutterMenu;
import dev.nooktech.woodcutting.Woodcutting;
import dev.nooktech.woodcutting.Woodcutting.Side;
import dev.nookworks.Clamp;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Woodcutter's screen, set by looking, not reading (the user's design, 2026-11-23):
 * <ul>
 * <li>two tabs, a log and planks, each drawn smaller than the shapes under them, a rule between the tabs and the well (the
 * user, 2026-11-26: 「上段タグと中段の区切りが曖昧だし、アイコンの大きさが同じだからタブ感が薄い」「タブのアイコンは原木と板材だけ
 * でいい」); the open one the well's colour with a brass rule on its top, the other dark and faded (the user, 2026-11-23:
 * 「選ばれてない方を薄くする、暗くするなど、タブならタブと分かりやすいように」);
 * <li>in that well, the shapes that kind is cut into, shown in oak, the one set framed;
 * <li>a row of its wood, as wide as the well over it: a switch, "any wood" as it comes - each wood cut to the shape of
 * its own - or "one wood", and only then the woods of the shape beside it, the one set framed;
 * <li>at the bay's foot, its wood, the arrow and what it is cut to.
 * </ul>
 * As it comes, a log is stripped and planks are cut into slabs.
 */
public class WoodcutterScreen extends TecMachineScreen<WoodcutterMenu> {
    private static final int LIST_X = TecLayout.WOODCUTTER_LIST_X;
    private static final int SETTINGS_Y = TecLayout.WOODCUTTER_SETTINGS_Y;
    private static final int SHAPES_Y = TecLayout.WOODCUTTER_SHAPES_Y;
    private static final int WOODS_Y = TecLayout.WOODCUTTER_WOODS_Y;
    private static final int COLUMNS = TecLayout.WOODCUTTER_COLUMNS;
    private static final int ROWS = TecLayout.WOODCUTTER_ROWS;
    private static final int CELL = 18;
    private static final int LIST_W = COLUMNS * CELL;
    /** The wells' outer edges: the shapes' and the wood row's alike, a pixel round the cells. */
    private static final int WELL_X = LIST_X - 1;
    private static final int WELL_W = LIST_W + 2;
    /** Each tab: half the well, the two side by side over it. */
    private static final int SETTING_W = WELL_W / 2;
    private static final int TAB_H = SHAPES_Y - 1 - SETTINGS_Y;
    /** The wood switch's width, and the woods beside it: as many cells as there is room for. */
    private static final int SWITCH_W = 62;
    private static final int WOODS_X = LIST_X + SWITCH_W + 2;
    private static final int WOOD_CELLS = (LIST_W - SWITCH_W - 2) / CELL;
    /** A tab's log or planks: three quarters of a shape's size, so the tabs read as tabs over the shapes. */
    private static final float TAB_ICON_SCALE = 0.75F;
    private static final int TAB_ICON = 12;
    /** The rule between the tabs and the shapes' well. */
    private static final int RULE = 0xFF4A515B;
    /** A tab not open: darker than the well, and what is on it dimmed. */
    private static final int TAB_SHUT = 0xFF24272C;
    private static final int DIMMED = 0xA0202328;
    private static final int WELL = 0xFF15171B;
    private static final int CHOSEN = 0xFF3A3222;
    private static final int HOVER = 0xFF2E333A;
    private static final int BRASS = 0xFFB08A3E;
    private static final int THUMB = 0xFF7E858F;

    /** The kind being set: logs as it opens. */
    private Side editing = Side.LOG;
    /** Each kind's wood switch turned to "one wood" here, before a wood is picked; one with a wood set is so already. */
    private final boolean[] oneWood = new boolean[2];
    /** The first wood shown in the woods' row. */
    private int scroll;
    private int lastX;
    private int lastY;

    public WoodcutterScreen(WoodcutterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** The shapes {@code side}'s wood can be cut to, in their order. */
    private List<Woodcutting.Shape> shapes(Side side) {
        List<Woodcutting.Shape> shapes = new ArrayList<>();
        for (Woodcutting.Made made : this.menu.made()) {
            if (made.side() == side && !shapes.contains(made.shape())) {
                shapes.add(made.shape());
            }
        }
        return shapes;
    }

    /** Whether the kind being set is to one wood: its switch so, or a wood set. */
    private boolean oneWood(Side side) {
        return this.oneWood[side.ordinal()] || this.menu.target(side) != null;
    }

    /** The woods the kind being set is cut into as its shape: vanilla's first, oak before all. */
    private List<Woodcutting.Made> woods() {
        return this.menu.of(this.editing, this.menu.shape(this.editing));
    }

    /** The thing of a list shown now, each a second in turn. */
    private static <T> T turn(List<T> all) {
        return all.get((int) (System.currentTimeMillis() / 1_000 % all.size()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        this.lastX = mouseX;
        this.lastY = mouseY;
        super.extractBackground(g);
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        super.extractBay(g, x, y);
        // the shapes' well, and over it its two tabs: the open one the well's own colour, a brass rule on its top; the
        // other shut - darker, what is on it faded; a rule across under both, between the tabs and the shapes
        MachineStyle.well(g, x + WELL_X, y + SHAPES_Y - 1, WELL_W, ROWS * CELL + 2);
        for (Side side : Side.values()) {
            int sx = x + this.settingX(side);
            int sy = y + SETTINGS_Y;
            boolean open = side == this.editing;
            boolean over = !open && this.settingAt(this.lastX, this.lastY) == side;
            if (open) {
                g.fill(sx, sy, sx + SETTING_W, sy + TAB_H, WELL);
                g.fill(sx, sy, sx + SETTING_W, sy + 1, BRASS);
            } else {
                g.fill(sx, sy + 2, sx + SETTING_W, sy + TAB_H, over ? HOVER : TAB_SHUT);
                g.fill(sx, sy + TAB_H - 1, sx + SETTING_W, sy + TAB_H, WELL);
            }
            // its log or planks alone, smaller than a shape, in the tab's middle
            g.pose().pushMatrix();
            g.pose().translate(sx + (SETTING_W - TAB_ICON) / 2.0F, sy + (open ? 3 : 4));
            g.pose().scale(TAB_ICON_SCALE, TAB_ICON_SCALE);
            g.fakeItem(new ItemStack(side == Side.LOG ? Items.OAK_LOG : Items.OAK_PLANKS), 0, 0);
            g.pose().popMatrix();
            if (!open) {
                g.fill(sx, sy + 2, sx + SETTING_W, sy + TAB_H - 1, DIMMED);
            }
        }
        g.fill(x + WELL_X, y + SHAPES_Y - 1, x + WELL_X + WELL_W, y + SHAPES_Y, RULE);
        // the shapes of the kind being set
        List<Woodcutting.Shape> shapes = this.shapes(this.editing);
        Woodcutting.Shape chosen = this.menu.shape(this.editing);
        int over = this.cellAt(SHAPES_Y, LIST_X, COLUMNS, ROWS, this.lastX, this.lastY);
        for (int i = 0; i < Math.min(shapes.size(), COLUMNS * ROWS); i++) {
            Woodcutting.Shape shape = shapes.get(i);
            this.cell(g, x + LIST_X + i % COLUMNS * CELL, y + SHAPES_Y + i / COLUMNS * CELL, new ItemStack(this.shown(this.editing, shape)),
                    shape == chosen, i == over);
        }
        // the wood: its switch, and the woods beside it while it is to one wood
        boolean one = this.oneWood(this.editing);
        boolean switchOver = this.overSwitch(this.lastX, this.lastY);
        MachineStyle.well(g, x + WELL_X, y + WOODS_Y, WELL_W, CELL);
        MachineStyle.button(g, x + LIST_X, y + WOODS_Y, SWITCH_W, CELL, switchOver, true);
        Component label = Component.translatable(one ? "gui.nooktech.woodcutter.wood.one" : "gui.nooktech.woodcutter.wood.any");
        MachineStyle.fitText(g, this.font, label, x + LIST_X + 4, y + WOODS_Y + 5, SWITCH_W - 8, one ? MachineStyle.TITLE : MachineStyle.TEXT, false);
        if (!one) {
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.woodcutter.wood.any.hint"), x + WOODS_X + 3, y + WOODS_Y + 5,
                    WOOD_CELLS * CELL - 2, MachineStyle.DIM, false);
            return;
        }
        List<Woodcutting.Made> woods = this.woods();
        this.scroll = Clamp.clamp(this.scroll, 0, Math.max(0, woods.size() - WOOD_CELLS));
        Woodcutting.Made target = this.menu.target(this.editing);
        int woodOver = this.cellAt(WOODS_Y, WOODS_X, WOOD_CELLS, 1, this.lastX, this.lastY);
        for (int cell = 0; cell < WOOD_CELLS && this.scroll + cell < woods.size(); cell++) {
            Woodcutting.Made made = woods.get(this.scroll + cell);
            this.cell(g, x + WOODS_X + cell * CELL, y + WOODS_Y, new ItemStack(made.result()), made == target, cell == woodOver);
        }
        if (woods.size() > WOOD_CELLS) {
            // a thumb along the row's foot, as long as the part of the row shown
            int length = WOOD_CELLS * CELL;
            int thumb = Math.max(6, length * WOOD_CELLS / woods.size());
            int left = (length - thumb) * this.scroll / (woods.size() - WOOD_CELLS);
            g.fill(x + WOODS_X + left, y + WOODS_Y + CELL - 1, x + WOODS_X + left + thumb, y + WOODS_Y + CELL, THUMB);
        }
    }

    private int settingX(Side side) {
        return WELL_X + side.ordinal() * (WELL_W - SETTING_W);
    }

    /** What a setting shows it cuts to: the one thing set, or its shape in oak. */
    private ItemStack settingShown(Side side) {
        Woodcutting.Made target = this.menu.target(side);
        if (target != null) {
            return new ItemStack(target.result());
        }
        List<Woodcutting.Made> all = this.menu.of(side, this.menu.shape(side));
        return all.isEmpty() ? ItemStack.EMPTY : new ItemStack(this.shown(side, this.menu.shape(side)));
    }

    /** The setting under the pointer; null for none. */
    private @Nullable Side settingAt(double mouseX, double mouseY) {
        for (Side side : Side.values()) {
            if (this.isHovering(this.settingX(side), SETTINGS_Y, SETTING_W, TAB_H, mouseX, mouseY)) {
                return side;
            }
        }
        return null;
    }

    private boolean overSwitch(double mouseX, double mouseY) {
        return this.isHovering(LIST_X, WOODS_Y, SWITCH_W, CELL, mouseX, mouseY);
    }

    /** The cell of a list at ({@code mouseX}, {@code mouseY}), counted along its rows; -1 for none. */
    private int cellAt(int listY, int listX, int columns, int rows, double mouseX, double mouseY) {
        if (!this.isHovering(listX, listY, columns * CELL, rows * CELL, mouseX, mouseY)) {
            return -1;
        }
        int column = (int) (mouseX - this.leftPos - listX) / CELL;
        int row = (int) (mouseY - this.topPos - listY) / CELL;
        return Clamp.clamp(row, 0, rows - 1) * columns + Clamp.clamp(column, 0, columns - 1);
    }

    /** A cell of a list: the thing's picture, framed in brass if it is what is set, lit under the pointer. */
    private void cell(GuiGraphicsExtractor g, int x, int y, ItemStack shown, boolean chosen, boolean hovered) {
        if (chosen) {
            g.fill(x, y, x + CELL, y + CELL, BRASS);
            g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, CHOSEN);
        } else if (hovered) {
            g.fill(x, y, x + CELL, y + CELL, HOVER);
        }
        if (!shown.isEmpty()) {
            g.fakeItem(shown, x + 1, y + 1);
        }
    }

    /** The thing a shape is shown as: oak's, where the game's oak has one; else the first there is. */
    private Item shown(Side side, Woodcutting.Shape shape) {
        List<Woodcutting.Made> all = this.menu.of(side, shape);
        for (Woodcutting.Made made : all) {
            Identifier id = BuiltInRegistries.ITEM.getKey(made.result());
            String path = id.getPath();
            if ((id.getNamespace().equals("minecraft") || id.getNamespace().equals("nookworks")) && made.inputs().stream()
                    .anyMatch(in -> BuiltInRegistries.ITEM.getKey(in).getPath().equals(side == Side.LOG ? "oak_log" : "oak_planks"))
                    || path.equals("stick")) {
                return made.result();
            }
        }
        return all.isEmpty() ? Items.AIR : all.get(0).result();
    }

    /**
     * The wood slot shows, faded, what goes in as the kind being set is set - each wood in turn - and the result slot
     * what comes of that one, so the pair read as a cut.
     */
    @Override
    protected ItemStack hint(Slot slot) {
        if (slot.index != WoodcutterBlockEntity.INPUT && slot.index != WoodcutterBlockEntity.OUTPUT) {
            return super.hint(slot);
        }
        ItemStack in = this.menu.slots.get(WoodcutterBlockEntity.INPUT).getItem();
        Side side = in.isEmpty() ? this.editing : Side.of(in.getItem());
        if (side == null) {
            return ItemStack.EMPTY;
        }
        Woodcutting.Made made = this.menu.target(side);
        if (made == null) {
            List<Woodcutting.Made> woods = this.menu.of(side, this.menu.shape(side));
            if (woods.isEmpty()) {
                return ItemStack.EMPTY;
            }
            made = woods.stream().filter(one -> one.inputs().contains(in.getItem())).findFirst().orElseGet(() -> turn(woods));
        }
        if (slot.index == WoodcutterBlockEntity.OUTPUT) {
            return new ItemStack(made.result(), made.count());
        }
        List<Item> inputs = made.inputs();
        return inputs.isEmpty() ? ItemStack.EMPTY : new ItemStack(turn(inputs), made.takes());
    }

    /** "Makes" what it cuts, over the empty result slot it is shown faded in. */
    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        if (slot.index == WoodcutterBlockEntity.OUTPUT) {
            return AutoCrafterBlockEntity.makes(hint).withStyle(ChatFormatting.GRAY);
        }
        return super.takes(slot, hint);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        double mx = event.x();
        double my = event.y();
        Side setting = this.settingAt(mx, my);
        if (setting != null) {
            if (setting != this.editing) {
                this.editing = setting;
                this.scroll = 0;
                this.click();
            }
            return true;
        }
        if (this.overSwitch(mx, my)) {
            boolean one = this.oneWood(this.editing);
            this.oneWood[this.editing.ordinal()] = !one;
            if (one && this.menu.target(this.editing) != null) {
                this.press(WoodcutterMenu.ANY_BUTTON + this.editing.ordinal()); // back to any wood
            } else {
                this.click();
            }
            return true;
        }
        List<Woodcutting.Shape> shapes = this.shapes(this.editing);
        int cell = this.cellAt(SHAPES_Y, LIST_X, COLUMNS, ROWS, mx, my);
        if (cell >= 0) {
            if (cell < shapes.size()) {
                this.scroll = 0;
                this.oneWood[this.editing.ordinal()] = false; // a shape is any wood's, until a wood is picked again
                this.press(WoodcutterMenu.SHAPE_BUTTON + this.editing.ordinal() * WoodcutterMenu.PER_SIDE + shapes.get(cell).ordinal());
            }
            return true;
        }
        Woodcutting.Made made = this.woodAt(mx, my);
        if (made != null) {
            this.press(WoodcutterMenu.ITEM_BUTTON + this.menu.made().indexOf(made));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void press(int button) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, button);
        this.click();
    }

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }

    /** The wood under the pointer in the woods' row; null for none, or with the switch at any wood. */
    private Woodcutting.@Nullable Made woodAt(double mouseX, double mouseY) {
        if (!this.oneWood(this.editing)) {
            return null;
        }
        List<Woodcutting.Made> woods = this.woods();
        int cell = this.cellAt(WOODS_Y, WOODS_X, WOOD_CELLS, 1, mouseX, mouseY);
        int index = cell < 0 ? -1 : this.scroll + cell;
        return index >= 0 && index < woods.size() ? woods.get(index) : null;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.oneWood(this.editing) && this.isHovering(WOODS_X, WOODS_Y, WOOD_CELLS * CELL, CELL, x, y)) {
            this.scroll = Clamp.clamp(this.scroll - (int) Math.signum(scrollY), 0, Math.max(0, this.woods().size() - WOOD_CELLS));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    /** "Planks ×4 → ×3": what a cut takes and gives. */
    private static net.minecraft.network.chat.MutableComponent rate(Side side, int takes, int count) {
        return Component.translatable("gui.nooktech.woodcutter.rate." + side.key(), takes, count);
    }

    /**
     * What each part is, and its figures: no "click to..." under a tab, a shape or a wood - the open tab and the framed
     * cell show what is set (the user, 2026-11-25: a name where a name will do).
     */
    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        Side setting = this.settingAt(mouseX, mouseY);
        if (setting != null) {
            lines.add(Component.translatable("gui.nooktech.woodcutter.side." + setting.key(), this.settingShown(setting).getHoverName()));
            return;
        }
        if (this.overSwitch(mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.woodcutter.wood"));
            lines.add(Component.translatable(this.oneWood(this.editing) ? "gui.nooktech.woodcutter.wood.one.tooltip" : "gui.nooktech.woodcutter.wood.any.tooltip")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        List<Woodcutting.Shape> shapes = this.shapes(this.editing);
        int cell = this.cellAt(SHAPES_Y, LIST_X, COLUMNS, ROWS, mouseX, mouseY);
        if (cell >= 0 && cell < shapes.size()) {
            Woodcutting.Shape shape = shapes.get(cell);
            lines.add(Component.translatable(shape.translationKey()));
            List<Woodcutting.Made> of = this.menu.of(this.editing, shape);
            if (!of.isEmpty()) {
                lines.add(rate(this.editing, of.get(0).takes(), of.get(0).count()).withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        Woodcutting.Made made = this.woodAt(mouseX, mouseY);
        if (made != null) {
            lines.add(new ItemStack(made.result()).getHoverName());
            lines.add(Component.translatable("gui.nooktech.woodcutter.from",
                    ComponentUtils.formatList(made.inputs(), item -> new ItemStack(item).getHoverName())).withStyle(ChatFormatting.GRAY));
            lines.add(rate(this.editing, made.takes(), made.count()).withStyle(ChatFormatting.GRAY));
            return;
        }
        super.tooltip(lines, mouseX, mouseY);
    }
}
