package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.transport.CoordinateTransporterBlockEntity;
import dev.nooktech.transport.MachineFrame;
import dev.nooktech.transport.TransporterMenu;
import dev.nooktech.transport.TransporterMode;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SteelButton;
import dev.nookworks.client.gui.StepSlider;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;

/**
 * The Coordinate Transporter's screen ({@link TransporterMenu}): along the top its five modes, each a button showing what
 * it sends, the chosen one framed in brass over a strip of its exits' colour, and beside them its power and its liquid;
 * under them its nine slots; then its coordinates, four rows to a page (buttons 1 and 2 at their right) - what goes to
 * each (a ghost slot), where it is from the transporter, a lamp for how its exit stands, the way the exit faces (a click
 * turns it) and a cross to delete it. The third button, "+", shows where a new one is set in their place: three sliders,
 * back to front, left to right and down to up, each with its number to type, the way its exit is to face, and a button
 * to add it. Every way is told from the machine - its front, its own right - not by the compass (the user, 2026-12-10:
 * 「機械から見て前とか右とか書いてあげたほうが親切かも」, 「前後 左右 上下 にして、それぞれにスライドバーつければ？ もちろん数字も
 * 打てるようにしたほうがいいけど」); the compass beside a way round where there is room (「前（西）」).
 * <p>
 * A click on a coordinate's row opens it on the same sliders to be moved, the button under them "Change" then, and the
 * page it is on framed (「一度設定した座標の位置を変更できないのもおかしい」); a page button leaves it as it was. The wheel over a
 * number moves it one, as over its slider (「数字を直接入れる欄は、ホイール操作で増減させることもできてほしい」); the sliders
 * say nothing when pointed at (「スライダー周りの説明が邪魔。こんなのなくても分かる」). Its redstone mode and its filters' switch
 * are in Nookworks' Settings tab, as every machine's settings (「他の機械と揃えて、調整タブつけて」) - all the user, 2026-12-11.
 * <p>
 * (Its three rows of sliders did not fit under the coordinates' four: the screen, 264 high with one line to type in,
 * filled a 1080-line display at the GUI scale "auto" sets there.)
 */
public class TransporterScreen extends TecScreen<TransporterMenu> implements TabbedScreen {
    private static final int WIDTH = TransporterMenu.WIDTH;
    /** No taller than the smallest window the game lays a screen out for ({@link dev.nooktech.machine.TecLayout#LEAST_WINDOW}). */
    private static final int HEIGHT = TransporterMenu.INVENTORY_Y + 82;
    private static final int BAY_BOTTOM = 131;
    private static final int STATUS_Y = 134;
    private static final int MODE_X = 8;
    private static final int MODE_Y = 17;
    private static final int MODE_W = 18;
    private static final int MODE_PITCH = 20;
    private static final int BAR_X = 110;
    private static final int BAR_W = 58;
    private static final int ENERGY_Y = 18;
    private static final int LIQUID_Y = 27;
    private static final int BAR_H = 7;
    /** The filters' switch (Exact, on or off), in the Settings tab: as wide as the Large Quarry's there. */
    private static final int EXACT_W = 70;
    private static final int EXACT_H = 14;
    /** A row's parts, from its ghost slot's left. */
    private static final int TEXT_DX = 24;
    private static final int LAMP_DX = 19;
    /** What of a row a click opens to be moved: from past its ghost slot to its turn button. */
    private static final int EDIT_DX = 18;
    private static final int EDIT_W = 120 - 1 - EDIT_DX;
    private static final int TURN_DX = 120;
    private static final int DELETE_DX = 133;
    private static final int BUTTON_S = 10;
    /** The page buttons, at the rows' right. */
    private static final int PAGE_X = 156;
    private static final int PAGE_S = 12;
    private static final int PAGE_PITCH = 15;
    /** The "+" page: a slider row's top, and its parts' lefts and widths. */
    private static final int AXIS_Y = TransporterMenu.ROWS_Y + 3;
    private static final int AXIS_PITCH = 17;
    private static final int WORD_W = 18;
    private static final int LOW_X = 8;
    private static final int SLIDER_X = LOW_X + WORD_W + 1;
    private static final int SLIDER_W = 76;
    private static final int HIGH_X = SLIDER_X + SLIDER_W + 1;
    private static final int BOX_X = HIGH_X + WORD_W + 2;
    private static final int BOX_W = 26;
    /** Its last row: the new exit's way and the add button. */
    private static final int ADD_Y = TransporterMenu.ROWS_Y + 56;
    private static final int ADD_H = 13;
    private static final int FACING_LABEL_W = 46;
    private static final int ADD_FACING_X = LOW_X + FACING_LABEL_W + 2;
    private static final int ADD_FACING_W = 48;
    private static final int ADD_BUTTON_X = BOX_X + BOX_W - 42;
    private static final int ADD_BUTTON_W = 42;
    private static final MachineFrame.Way[][] ENDS = {{MachineFrame.Way.BACK, MachineFrame.Way.FRONT}, {MachineFrame.Way.LEFT, MachineFrame.Way.RIGHT},
            {MachineFrame.Way.DOWN, MachineFrame.Way.UP}};
    private static final String[] AXIS_KEYS = {"forward", "right", "up"};

    private final EditBox[] boxes = new EditBox[3];
    private final AxisSlider[] sliders = new AxisSlider[3];
    /** The new coordinate, told from the machine: how far to its front, to its right and up (negative the other way). */
    private final int[] wanted = new int[3];
    /** A box's text being set from its slider (or put back within reach), not typed. */
    private boolean echoing;
    private Direction addFacing = Direction.DOWN;
    /** The coordinate the sliders are moving, or -1 while they set a new one. */
    private int editing = -1;
    /** The new one's sliders and way, kept while another coordinate is on them. */
    private final int[] draft = new int[3];
    private Direction draftFacing = Direction.DOWN;
    private @Nullable SteelButton exact;

    public TransporterScreen(TransporterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT, BAY_BOTTOM, STATUS_Y, TransporterMenu.INVENTORY_Y);
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < 3; i++) {
            int axis = i;
            int y = this.topPos + AXIS_Y + i * AXIS_PITCH;
            Component name = Component.translatable("gui.nooktech.transporter.axis." + AXIS_KEYS[i]);
            this.sliders[i] = this.addRenderableWidget(new AxisSlider(this.leftPos + SLIDER_X, y, SLIDER_W, name,
                    () -> this.wanted[axis] + CoordinateTransporterBlockEntity.RANGE, step -> this.set(axis, step - CoordinateTransporterBlockEntity.RANGE, true)));
            EditBox box = new EditBox(this.font, this.leftPos + BOX_X + 3, y + 2, BOX_W - 4, 10, name);
            box.setBordered(false);
            box.setMaxLength(3);
            box.setTextColor(MachineStyle.TEXT);
            box.setTextShadow(false);
            box.setValue(String.valueOf(this.wanted[i])); // laid out again (the window resized), as it was
            box.setResponder(text -> {
                if (this.echoing) {
                    return;
                }
                String kept = text.replaceAll("[^0-9-]", "");
                if (!kept.equals(text)) {
                    box.setValue(kept);
                    return;
                }
                try {
                    boolean partial = kept.isEmpty() || kept.equals("-");
                    int value = partial ? 0 : Integer.parseInt(kept);
                    int within = Math.max(-CoordinateTransporterBlockEntity.RANGE, Math.min(CoordinateTransporterBlockEntity.RANGE, value));
                    // written again when out of reach, or as typed after the nought it held ("03", "-07")
                    this.set(axis, within, !partial && !String.valueOf(within).equals(kept));
                } catch (NumberFormatException e) {
                    // "--" and the like: left as typed, the slider where it was
                }
            });
            this.boxes[i] = this.addRenderableWidget(box);
        }
        // its filters' switch, in the Settings tab under its redstone mode: the button names the way they match now
        this.exact = this.screenTabs().addSetting(this.addRenderableWidget(new SteelButton(0, 0, EXACT_W, EXACT_H, this.exactLabel(),
                () -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, TransporterMenu.EXACT)) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                this.setMessage(TransporterScreen.this.exactLabel());
                super.extractContents(g, mouseX, mouseY, a);
            }
        }), () -> Component.translatable("gui.nooktech.transporter.filters"));
        this.showControls(); // a coordinate being moved stays on the sliders
    }

    @Override
    protected ScreenTabs makeTabs() {
        return new ScreenTabs(this, this.menu.tabs());
    }

    @Override
    public ScreenTabs tabs() {
        return this.screenTabs();
    }

    /**
     * The filters' switch as a Nookworks sorter's: its lamp and its word, Nookworks' own "Exact" (the user, 2026-12-11:
     * 「タブのところは、精密仕分け機とかと用語をそろえてほしい」), lit while on.
     */
    private Component exactLabel() {
        boolean on = this.menu.exact();
        return Component.literal("● ").withColor(on ? 0x7EDC7E : 0x3A3F46)
                .append(Component.translatable("gui.nookworks.sorter.components.name").withColor(on ? 0xE6E0CE : 0xA3A9B2));
    }

    /** Sets the new coordinate's {@code axis} to {@code value}, its box's number written again if {@code echo}. */
    private void set(int axis, int value, boolean echo) {
        this.wanted[axis] = value;
        if (echo) {
            this.echoing = true;
            this.boxes[axis].setValue(String.valueOf(value));
            this.echoing = false;
        }
    }

    /** Shows page {@code page}: a page of coordinates, or the "+" page's sliders; one being moved is left as it was. */
    private void showPage(int page) {
        this.stopEditing();
        this.menu.page = page;
        this.showControls();
    }

    /** The sliders and their numbers shown on the "+" page alone. */
    private void showControls() {
        boolean adding = this.adding();
        for (int i = 0; i < 3; i++) {
            this.sliders[i].visible = adding;
            this.boxes[i].setVisible(adding);
            if (!adding) {
                this.boxes[i].setFocused(false);
            }
        }
    }

    /** Opens coordinate {@code i} on the sliders, to be moved: its place told from the machine, its exit's way. */
    private void edit(int i) {
        this.showPage(TransporterMenu.ADD_PAGE);
        System.arraycopy(this.wanted, 0, this.draft, 0, 3);
        this.draftFacing = this.addFacing;
        int[] at = MachineFrame.toFrame(this.front(), this.menu.offset(i));
        for (int axis = 0; axis < 3; axis++) {
            this.set(axis, at[axis], true);
        }
        this.addFacing = this.menu.facing(i);
        this.editing = i;
    }

    /** Puts the new one's sliders back, if another coordinate was on them. */
    private void stopEditing() {
        if (this.editing >= 0) {
            this.editing = -1;
            for (int axis = 0; axis < 3; axis++) {
                this.set(axis, this.draft[axis], true);
            }
            this.addFacing = this.draftFacing;
        }
    }

    /** Which way the machine's front faces, as the client has its block. */
    private Direction front() {
        return this.minecraft.level == null ? Direction.NORTH
                : MachineFrame.level(TecMachineBlock.front(this.minecraft.level.getBlockState(this.menu.pos())));
    }

    private boolean adding() {
        return this.menu.page == TransporterMenu.ADD_PAGE;
    }

    @Override
    protected RedstoneMode redstoneMode() {
        return this.menu.redstoneMode();
    }

    @Override
    protected int redstoneButton() {
        return TransporterMenu.REDSTONE;
    }

    // ---- what it says

    private int open() {
        int open = 0;
        for (int i = 0; i < this.menu.count(); i++) {
            if (this.menu.targetStatus(i) == CoordinateTransporterBlockEntity.Status.OPEN) {
                open++;
            }
        }
        return open;
    }

    private boolean troubled() {
        for (int i = 0; i < this.menu.count(); i++) {
            switch (this.menu.targetStatus(i)) {
                case BLOCKED, PROTECTED, ANCHORED, UNLOADED -> {
                    return true;
                }
                default -> {}
            }
        }
        return false;
    }

    @Override
    protected Component statusLine() {
        if (this.menu.count() == 0) {
            return Component.translatable("gui.nooktech.transporter.status.no_targets");
        }
        TecStatus status = this.menu.status();
        String key = switch (status) {
            case RUNNING -> "running";
            case NO_POWER -> "no_power";
            case WAITING_PULSE -> "waiting_pulse";
            case REDSTONE -> "redstone";
            case NOTHING_TO_PLACE -> "nothing";
            case CANNOT_PLACE -> "cannot_place";
            case FRONT_PROTECTED -> "protected";
            case EMPTY -> "empty";
            case NO_RECEIVER -> "no_receiver";
            case OUTPUT_BLOCKED -> "blocked";
            default -> "idle";
        };
        return Component.translatable("gui.nooktech.transporter.status." + key, this.open(), this.menu.count());
    }

    @Override
    protected MachineStatus.Tone tone() {
        if (this.menu.count() == 0) {
            return MachineStatus.Tone.QUIET;
        }
        return switch (this.menu.status()) {
            case RUNNING -> this.troubled() ? MachineStatus.Tone.WARN : MachineStatus.Tone.GOOD;
            case NO_POWER -> MachineStatus.Tone.BAD;
            case CANNOT_PLACE, FRONT_PROTECTED, NO_RECEIVER, OUTPUT_BLOCKED -> MachineStatus.Tone.WARN;
            default -> this.troubled() ? MachineStatus.Tone.WARN : MachineStatus.Tone.QUIET;
        };
    }

    @Override
    protected boolean isFitting(Slot slot) {
        return slot instanceof TransporterMenu.Ghost;
    }

    // ---- drawing

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        TransporterMode chosen = this.menu.mode();
        for (TransporterMode mode : TransporterMode.values()) {
            int bx = x + MODE_X + mode.ordinal() * MODE_PITCH;
            int by = y + MODE_Y;
            boolean hover = this.isHovering(MODE_X + mode.ordinal() * MODE_PITCH, MODE_Y, MODE_W, MODE_W, this.mouseX, this.mouseY);
            MachineStyle.button(g, bx, by, MODE_W, MODE_W, hover, true);
            g.fill(bx + 2, by + MODE_W - 3, bx + MODE_W - 2, by + MODE_W - 2, mode == chosen ? mode.colour() : 0x60000000 | mode.colour() & 0xFFFFFF);
            if (mode == chosen) {
                MachineStyle.chosen(g, bx - 1, by - 1, MODE_W + 2, MODE_W + 2);
            }
        }
        MachineStyle.energyBar(g, x + BAR_X, y + ENERGY_Y, BAR_W, BAR_H, this.menu.energy(), CoordinateTransporterBlockEntity.CAPACITY,
                this.menu.energy() > 0 ? MachineStatus.Tone.GOOD : MachineStatus.Tone.QUIET);
        MachineStyle.well(g, x + BAR_X, y + LIQUID_Y, BAR_W, BAR_H);
        int liquid = this.menu.liquid();
        if (liquid > 0) {
            int w = Math.max(1, (BAR_W - 2) * liquid / CoordinateTransporterBlockEntity.TANK);
            int colour = this.menu.fluid().isSame(Fluids.LAVA) ? 0xFFE0702A : TransporterMode.LIQUID.colour();
            g.fill(x + BAR_X + 1, y + LIQUID_Y + 1, x + BAR_X + 1 + w, y + LIQUID_Y + BAR_H - 1, colour);
        }
        for (int i = this.first(); i < this.last(); i++) {
            int rx = x + TransporterMenu.rowX(i);
            int ry = y + TransporterMenu.rowY(i);
            boolean hoverTurn = this.isHovering(TransporterMenu.rowX(i) + TURN_DX, TransporterMenu.rowY(i) + 3, BUTTON_S, BUTTON_S, this.mouseX, this.mouseY);
            boolean hoverDelete = this.isHovering(TransporterMenu.rowX(i) + DELETE_DX, TransporterMenu.rowY(i) + 3, BUTTON_S, BUTTON_S, this.mouseX, this.mouseY);
            if (this.isHovering(TransporterMenu.rowX(i) + EDIT_DX, TransporterMenu.rowY(i) - 1, EDIT_W, 18, this.mouseX, this.mouseY)) {
                g.fill(rx + EDIT_DX, ry - 1, rx + EDIT_DX + EDIT_W, ry + 17, 0x18FFFFFF); // a click opens it to be moved
            }
            MachineStyle.button(g, rx + TURN_DX, ry + 3, BUTTON_S, BUTTON_S, hoverTurn, true);
            MachineStyle.button(g, rx + DELETE_DX, ry + 3, BUTTON_S, BUTTON_S, hoverDelete, true);
            g.fill(rx + LAMP_DX, ry + 11, rx + LAMP_DX + 3, ry + 14, lamp(this.menu.targetStatus(i), chosen));
        }
        if (!this.adding()) {
            for (int i = Math.max(this.menu.count(), this.first()); i < (this.menu.page + 1) * TransporterMenu.PAGE; i++) {
                MachineStyle.well(g, x + TransporterMenu.rowX(i) - 1, y + TransporterMenu.rowY(i) - 1, 18, 17); // the bay between two
            }
        }
        for (int page = 0; page <= PAGES; page++) {
            int py = TransporterMenu.ROWS_Y + 1 + page * PAGE_PITCH;
            MachineStyle.button(g, x + PAGE_X, y + py, PAGE_S, PAGE_S, this.isHovering(PAGE_X, py, PAGE_S, PAGE_S, this.mouseX, this.mouseY), true);
            if (page == this.chosenPage()) {
                MachineStyle.chosen(g, x + PAGE_X - 1, y + py - 1, PAGE_S + 2, PAGE_S + 2);
            }
        }
        if (this.adding()) {
            // the "+" page: each slider's number in a well, the new exit's way and the add button under them
            for (int i = 0; i < 3; i++) {
                MachineStyle.well(g, x + BOX_X, y + AXIS_Y + i * AXIS_PITCH, BOX_W, 12);
            }
            MachineStyle.button(g, x + ADD_FACING_X, y + ADD_Y, ADD_FACING_W, ADD_H,
                    this.isHovering(ADD_FACING_X, ADD_Y, ADD_FACING_W, ADD_H, this.mouseX, this.mouseY), true);
            MachineStyle.button(g, x + ADD_BUTTON_X, y + ADD_Y, ADD_BUTTON_W, ADD_H,
                    this.isHovering(ADD_BUTTON_X, ADD_Y, ADD_BUTTON_W, ADD_H, this.mouseX, this.mouseY), this.mayAdd());
        }
    }

    /**
     * Whether the button under the sliders may be pressed: a coordinate is being moved, or there is room for a new one; and
     * the sliders say one - all at nought is the transporter itself.
     */
    private boolean mayAdd() {
        return (this.editing >= 0 || this.menu.count() < CoordinateTransporterBlockEntity.TARGETS)
                && (this.wanted[0] != 0 || this.wanted[1] != 0 || this.wanted[2] != 0);
    }

    /** Whether another of its coordinates is at {@code offset}. */
    private boolean taken(BlockPos offset) {
        for (int i = 0; i < this.menu.count(); i++) {
            if (i != this.editing && this.menu.offset(i).equals(offset)) {
                return true;
            }
        }
        return false;
    }

    /** The page button framed: the page shown, or the one of the coordinate being moved. */
    private int chosenPage() {
        return this.editing >= 0 ? this.editing / TransporterMenu.PAGE : this.menu.page;
    }

    private int mouseX;
    private int mouseY;
    private static final int PAGES = CoordinateTransporterBlockEntity.TARGETS / TransporterMenu.PAGE;

    /** The first coordinate on the page shown, and one past its last there is (none on the "+" page). */
    private int first() {
        return this.adding() ? 0 : this.menu.page * TransporterMenu.PAGE;
    }

    private int last() {
        return this.adding() ? 0 : Math.min(this.menu.count(), this.first() + TransporterMenu.PAGE);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        super.extractBackground(g, mouseX, mouseY, a);
    }

    /** A coordinate's lamp: its mode's colour while its exit is open, blue while its block stands there, red while it cannot open. */
    private static int lamp(CoordinateTransporterBlockEntity.Status status, TransporterMode mode) {
        return switch (status) {
            case OPEN -> mode.colour();
            case FILLED -> 0xFF6FA8E8;
            case BLOCKED, PROTECTED, ANCHORED -> 0xFFD8483A;
            case UNLOADED -> 0xFF8A8F96;
            case WAITING -> 0xFF5A5F66;
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        for (TransporterMode mode : TransporterMode.values()) {
            g.fakeItem(new ItemStack(mode.icon()), MODE_X + 1 + mode.ordinal() * MODE_PITCH, MODE_Y + 0);
        }
        Direction front = this.front();
        for (int i = this.first(); i < this.last(); i++) {
            int rx = TransporterMenu.rowX(i);
            int ry = TransporterMenu.rowY(i);
            int[] at = MachineFrame.toFrame(front, this.menu.offset(i));
            int tx = rx + TEXT_DX;
            for (int axis = 0; axis < 3; axis++) {
                // 「前12」「左5」「上2」: the way dim, how far bright
                Component way = shortWay(at[axis] >= 0 ? ENDS[axis][1] : ENDS[axis][0]);
                String far = String.valueOf(Math.abs(at[axis]));
                int wordW = Math.min(this.font.width(way), 16);
                MachineStyle.fitText(g, this.font, way, tx, ry + 5, 16, MachineStyle.DIM, false);
                g.text(this.font, far, tx + wordW + 1, ry + 5, MachineStyle.TEXT, false);
                tx += 31;
            }
            Component face = shortWay(MachineFrame.way(front, this.menu.facing(i)));
            if (this.font.width(face) > BUTTON_S - 1) {
                face = Component.literal(face.getString().substring(0, 1)); // "Fr": no room for two letters, and no two begin alike
            }
            MachineStyle.fitText(g, this.font, face, rx + TURN_DX + Math.max(1, (BUTTON_S - this.font.width(face)) / 2 + 1), ry + 4, BUTTON_S - 1,
                    MachineStyle.TEXT, false);
            g.text(this.font, "×", rx + DELETE_DX + 3, ry + 4, 0xFFE07060, false);
        }
        for (int page = 0; page <= PAGES; page++) {
            String number = page == TransporterMenu.ADD_PAGE ? "+" : String.valueOf(page + 1);
            g.text(this.font, number, PAGE_X + (PAGE_S - this.font.width(number)) / 2 + 1, TransporterMenu.ROWS_Y + 3 + page * PAGE_PITCH,
                    page == this.chosenPage() ? MachineStyle.TEXT : MachineStyle.DIM, false);
        }
        if (this.adding()) {
            for (int axis = 0; axis < 3; axis++) {
                int y = AXIS_Y + axis * AXIS_PITCH + 2;
                Component low = shortWay(ENDS[axis][0]);
                Component high = shortWay(ENDS[axis][1]);
                boolean toLow = this.wanted[axis] < 0;
                boolean toHigh = this.wanted[axis] > 0;
                MachineStyle.fitText(g, this.font, low, LOW_X + Math.max(0, (WORD_W - this.font.width(low)) / 2), y, WORD_W,
                        toLow ? MachineStyle.TEXT : MachineStyle.DIM, false);
                MachineStyle.fitText(g, this.font, high, HIGH_X + Math.max(0, (WORD_W - this.font.width(high)) / 2), y, WORD_W,
                        toHigh ? MachineStyle.TEXT : MachineStyle.DIM, false);
            }
            Component label = Component.translatable("gui.nooktech.transporter.add.facing.label");
            MachineStyle.fitText(g, this.font, label, LOW_X, ADD_Y + 3, FACING_LABEL_W, MachineStyle.DIM, false);
            Component face = MachineFrame.describe(front, this.addFacing);
            MachineStyle.fitText(g, this.font, face, ADD_FACING_X + Math.max(3, (ADD_FACING_W - this.font.width(face)) / 2), ADD_Y + 3, ADD_FACING_W - 6,
                    MachineStyle.TEXT, false);
            Component add = Component.translatable(this.editing >= 0 ? "gui.nooktech.transporter.change" : "gui.nooktech.transporter.add");
            MachineStyle.fitText(g, this.font, add, ADD_BUTTON_X + Math.max(3, (ADD_BUTTON_W - this.font.width(add)) / 2), ADD_Y + 3, ADD_BUTTON_W - 6,
                    this.mayAdd() ? MachineStyle.TEXT : MachineStyle.DIM, false);
        }
    }

    private static Component shortWay(MachineFrame.Way way) {
        return Component.translatable("gui.nooktech.transporter.way." + way.key() + ".short");
    }

    /** A ghost slot's item faded, as a sample is: nothing is in it. */
    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        if (slot instanceof TransporterMenu.Ghost && slot.hasItem()) {
            MachineStyle.ghost(g, slot.getItem(), slot.x, slot.y);
            return;
        }
        super.extractSlot(g, slot, mouseX, mouseY);
    }

    // ---- what the pointer is told

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        // only what the screen does not show: a mode's name (its icon alone), its power and liquid, and a coordinate's
        // state and place in the world - no button explained (the user, 2026-12-11: 「おまえ、すべてのボタンに説明出す
        // つもりなのか？全部文字で書くんなら、アイコンとかスライダーとかGUIとかいらないだろ」)
        for (TransporterMode mode : TransporterMode.values()) {
            if (this.isHovering(MODE_X + mode.ordinal() * MODE_PITCH, MODE_Y, MODE_W, MODE_W, mouseX, mouseY)) {
                lines.add(Component.translatable("gui.nooktech.transporter.mode." + mode.getSerializedName()));
                return;
            }
        }
        if (this.isHovering(BAR_X, ENERGY_Y, BAR_W, BAR_H, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.transporter.energy", dev.nooktech.machine.TecText.number(this.menu.energy()),
                    dev.nooktech.machine.TecText.number(CoordinateTransporterBlockEntity.CAPACITY)));
            return;
        }
        if (this.isHovering(BAR_X, LIQUID_Y, BAR_W, BAR_H, mouseX, mouseY)) {
            Component name = this.menu.liquid() > 0 ? this.menu.fluid().defaultFluidState().createLegacyBlock().getBlock().getName()
                    : Component.translatable("gui.nooktech.transporter.liquid.none");
            lines.add(Component.translatable("gui.nooktech.transporter.liquid", name, dev.nooktech.machine.TecText.number(this.menu.liquid()),
                    dev.nooktech.machine.TecText.number(CoordinateTransporterBlockEntity.TANK)));
            return;
        }
        for (int i = this.first(); i < this.last(); i++) {
            int rx = TransporterMenu.rowX(i);
            int ry = TransporterMenu.rowY(i);
            // its words and lamp (its ghost slot shows the item in it, as a slot does)
            if (this.isHovering(rx + EDIT_DX, ry - 1, EDIT_W, 18, mouseX, mouseY)) {
                BlockPos at = this.menu.pos().offset(this.menu.offset(i));
                lines.add(Component.translatable("gui.nooktech.transporter.target.status." + this.menu.targetStatus(i).key()));
                lines.add(Component.translatable("gui.nooktech.transporter.target.at", at.getX(), at.getY(), at.getZ()).withStyle(ChatFormatting.GRAY));
                return;
            }
        }
        super.tooltip(lines, mouseX, mouseY);
    }

    // ---- clicks and keys

    private void press(int id) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            double mx = event.x();
            double my = event.y();
            for (TransporterMode mode : TransporterMode.values()) {
                if (this.isHovering(MODE_X + mode.ordinal() * MODE_PITCH, MODE_Y, MODE_W, MODE_W, mx, my)) {
                    this.press(TransporterMenu.MODE + mode.ordinal());
                    return true;
                }
            }
            for (int page = 0; page <= PAGES; page++) {
                if (this.isHovering(PAGE_X, TransporterMenu.ROWS_Y + 1 + page * PAGE_PITCH, PAGE_S, PAGE_S, mx, my)) {
                    this.showPage(page);
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
            }
            for (int i = this.first(); i < this.last(); i++) {
                int rx = TransporterMenu.rowX(i);
                int ry = TransporterMenu.rowY(i);
                if (this.isHovering(rx + TURN_DX, ry + 3, BUTTON_S, BUTTON_S, mx, my)) {
                    this.press(TransporterMenu.TURN + i);
                    return true;
                }
                if (this.isHovering(rx + DELETE_DX, ry + 3, BUTTON_S, BUTTON_S, mx, my)) {
                    this.press(TransporterMenu.DELETE + i);
                    return true;
                }
                if (this.isHovering(rx + EDIT_DX, ry - 1, EDIT_W, 18, mx, my)) {
                    this.edit(i);
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
            }
            if (this.adding() && this.isHovering(ADD_FACING_X, ADD_Y, ADD_FACING_W, ADD_H, mx, my)) {
                this.addFacing = MachineFrame.turned(this.front(), this.addFacing);
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            if (this.adding() && this.isHovering(ADD_BUTTON_X, ADD_Y, ADD_BUTTON_W, ADD_H, mx, my)) {
                this.confirm();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * Adds the coordinate the sliders are set to (each within reach: the boxes keep to it), or moves the one on them there,
     * told to the server as it lies in the world; then shows the page it is on, a new one's sliders back at nought.
     */
    private void confirm() {
        if (!this.mayAdd()) {
            return;
        }
        BlockPos offset = MachineFrame.toWorld(this.front(), this.wanted[0], this.wanted[1], this.wanted[2]);
        if (this.taken(offset)) {
            this.say(Component.translatable("message.nooktech.transporter.refused.twice"));
            return; // the sliders left as they are, to be set on
        }
        if (this.editing >= 0) {
            int moved = this.editing;
            this.press(TransporterMenu.moveButton(moved, offset, this.addFacing));
            this.showPage(moved / TransporterMenu.PAGE);
            return;
        }
        int page = this.menu.count() / TransporterMenu.PAGE; // the page the new one will be on
        this.press(TransporterMenu.ADD + TransporterMenu.pack(offset) * 6 + this.addFacing.get3DDataValue());
        for (int i = 0; i < 3; i++) {
            this.set(i, 0, true);
        }
        this.showPage(page);
    }

    /** The wheel over a number moves it one, as over its slider. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.adding() && scrollY != 0) {
            for (int axis = 0; axis < 3; axis++) {
                if (this.isHovering(BOX_X, AXIS_Y + axis * AXIS_PITCH, BOX_W, 12, mouseX, mouseY)) {
                    int r = CoordinateTransporterBlockEntity.RANGE;
                    this.set(axis, Math.max(-r, Math.min(r, this.wanted[axis] + (scrollY > 0 ? 1 : -1))), true);
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * A slider from {@code -RANGE} back (or left, or down) to {@code RANGE} front: Nookworks' step slider, its groove filled from
     * its middle, nought, out to the knob, a notch at every sixteen and a taller one at nought; the wheel moves it a step.
     */
    private static final class AxisSlider extends StepSlider {
        private static final int EDGE = 0xFF121418;
        private static final int GROOVE = 0xFF15171B;
        private static final int NOTCH = 0xFF5A616B;
        private static final int FILL = 0xFF7A5F2E;
        private static final int POINTER = 0xFFE2C27A;
        private static final int POINTER_DARK = 0xFFB08A3E;
        private static final int STEPS = 2 * CoordinateTransporterBlockEntity.RANGE + 1;

        AxisSlider(int x, int y, int width, Component name, java.util.function.IntSupplier current, java.util.function.IntConsumer choose) {
            super(x, y, width, STEPS, name, current, choose);
        }

        private int xOf(int step) {
            return this.getX() + 3 + (int) Math.round((this.width - 7) * (double) step / (STEPS - 1));
        }

        @Override
        public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
            if (scrollY == 0) {
                return false;
            }
            this.keyPressed(new KeyEvent(scrollY > 0 ? InputConstants.KEY_RIGHT : InputConstants.KEY_LEFT, 0, 0));
            return true;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            int x = this.getX();
            int mid = this.getY() + 6;
            int right = x + this.width;
            g.fill(x + 1, mid - 2, right - 1, mid + 2, EDGE);
            g.fill(x + 2, mid - 1, right - 2, mid + 1, GROOVE);
            int at = this.xOf(this.shown());
            int nought = this.xOf(CoordinateTransporterBlockEntity.RANGE);
            g.fill(Math.min(at, nought), mid - 1, Math.max(at, nought) + 1, mid + 1, FILL);
            for (int s = 0; s < STEPS; s += 16) {
                int nx = this.xOf(s);
                g.fill(nx, mid + 3, nx + 1, s == CoordinateTransporterBlockEntity.RANGE ? mid + 6 : mid + 5, NOTCH);
            }
            g.fill(x, mid - 4, x + 1, mid + 4, NOTCH);
            g.fill(right - 1, mid - 4, right, mid + 4, NOTCH);
            boolean lit = this.isHovered() || this.isFocused();
            int left = at - 2;
            int top = mid - 5;
            g.fill(left, top + 1, left + 5, top + 9, EDGE);
            g.fill(left + 1, top, left + 4, top + 10, EDGE);
            g.fill(left + 1, top + 1, left + 4, top + 9, lit ? POINTER : POINTER_DARK);
            g.fill(left + 1, top + 1, left + 4, top + 2, lit ? 0xFFF4E2B0 : POINTER);
            g.fill(left + 2, top + 3, left + 3, top + 7, lit ? POINTER_DARK : 0xFF8A6A2E);
        }
    }

    /** Typing goes into the box with the cursor: the inventory key and the rest do nothing while one has it. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            this.minecraft.player.closeContainer();
            return true;
        }
        for (EditBox box : this.boxes) {
            if (box.isVisible() && box.isFocused()) {
                if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
                    this.confirm();
                    return true;
                }
                return box.keyPressed(event) || box.canConsumeInput() || super.keyPressed(event);
            }
        }
        return super.keyPressed(event);
    }
}
