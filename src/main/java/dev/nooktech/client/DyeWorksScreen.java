package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.dye.Dye;
import dev.nooktech.dye.DyeWorksBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nookworks.registry.ModOil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

/**
 * The Dye Works' screen: the add-on's machine screen ({@link TecLayout#DYE_WORKS}) with, over each of its twelve result
 * slots, that colour's switch - a lamp sixteen pixels across. A click turns the colour on or off: lit in its dye's colour
 * while it is chosen, dark glass while not. Cyan's and light blue's are greyed, hatched, with no Block of Copper in the
 * catalyst slot, and say on hover that one there unlocks them; chosen before it was taken out, they show their colour
 * dimmed under the hatching, passed over till it is back. The colour in work is framed in brass and fills from the left
 * as its dye is made - it has no arrow. Beside the gunpowder and the iron a thin meter shows the dyes what was taken of
 * them still serves.
 */
public class DyeWorksScreen extends TecMachineScreen<TecMachineMenu> {
    public static final int SWITCH_W = 16;
    public static final int SWITCH_H = 5;
    /** A switch's top: two pixels over its slot's frame (its slot at y, its frame from y - 1). */
    public static final int SWITCH_OVER = SWITCH_H + 2;
    /** The reserve meters: four pixels wide, two clear of the inputs' frames, beside the gunpowder's slot and the iron's. */
    public static final int METER_X = TecLayout.INPUT_X - 7;
    public static final int METER_W = 4;
    private static final int RIM = 0xFF121418;
    private static final int RIM_HOVER = 0xFF5A616B;
    private static final int BRASS = 0xFFB08A3E;
    private static final int BRASS_LIT = 0xFFE2C27A;
    private static final int GREY = 0xFF2A2D33;
    private static final int HATCH = 0xFF464B53;
    private static final int WELL = 0xFF15171B;
    private static final int RESERVE = 0xFFA3A9B2;
    private static final int RESERVE_LIT = 0xFFD8DCE2;
    private int lastX;
    private int lastY;

    public DyeWorksScreen(TecMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** Where the switch of dye {@code i} is: its left and top, by its slot's place in the layout. */
    public static int switchX(int i) {
        return TecLayout.DYE_WORKS.spots().get(DyeWorksBlockEntity.FIRST_DYE + i).x();
    }

    public static int switchY(int i) {
        return TecLayout.DYE_WORKS.spots().get(DyeWorksBlockEntity.FIRST_DYE + i).y() - SWITCH_OVER;
    }

    private int chosen() {
        return DyeWorksBlockEntity.chosenOf(this.menu.extra());
    }

    private boolean copper() {
        return this.menu.slots.get(DyeWorksBlockEntity.CATALYST).getItem().is(Tags.BlockItems.STORAGE_BLOCKS_COPPER.item());
    }

    private ItemStack held(Dye dye) {
        return this.menu.slots.get(DyeWorksBlockEntity.FIRST_DYE + dye.ordinal()).getItem();
    }

    private boolean full(Dye dye) {
        ItemStack held = this.held(dye);
        return !held.isEmpty() && held.getCount() >= held.getMaxStackSize();
    }

    /** The switch under ({@code mouseX}, {@code mouseY}), its pixel over and under taken with it; null for none. */
    private @Nullable Dye switchAt(double mouseX, double mouseY) {
        for (Dye dye : Dye.ALL) {
            if (this.isHovering(switchX(dye.ordinal()), switchY(dye.ordinal()) - 1, SWITCH_W, SWITCH_H + 2, mouseX, mouseY)) {
                return dye;
            }
        }
        return null;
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
        int chosen = this.chosen();
        boolean copper = this.copper();
        Dye working = DyeWorksBlockEntity.targetOf(this.menu.extra());
        Dye hovered = this.switchAt(this.lastX, this.lastY);
        float done = this.menu.progressMax() > 0 ? Math.min(1.0F, (float) this.menu.progress() / this.menu.progressMax()) : 0.0F;
        for (Dye dye : Dye.ALL) {
            boolean on = (chosen & dye.bit()) != 0;
            boolean locked = dye.needsCopper && !copper;
            this.lamp(g, x + switchX(dye.ordinal()), y + switchY(dye.ordinal()), dye, on, locked, on && dye == working, done, dye == hovered);
        }
        int extra = this.menu.extra();
        this.meter(g, x + METER_X, y + this.slotY(DyeWorksBlockEntity.GUNPOWDER), DyeWorksBlockEntity.gunpowderOf(extra),
                DyeWorksBlockEntity.DYES_PER_GUNPOWDER);
        this.meter(g, x + METER_X, y + this.slotY(DyeWorksBlockEntity.IRON), DyeWorksBlockEntity.ironOf(extra), DyeWorksBlockEntity.DYES_PER_IRON_DUST);
    }

    private int slotY(int slot) {
        return this.layout().spots().get(slot).y();
    }

    /**
     * A colour's switch, a lamp sixteen by five: its rim dark, lit grey under the pointer, brass while its colour is in work;
     * its glass lit in the dye's colour (its top row catching the light, its foot a step darker) while chosen, the colour
     * in work filling from the left as it is made over its colour dimmed; dark, a trace of its colour in it, while not;
     * hatched grey while it waits for the copper, its colour dimmed under the hatching if it is chosen.
     */
    private void lamp(GuiGraphicsExtractor g, int x, int y, Dye dye, boolean on, boolean locked, boolean working, float done, boolean hover) {
        int rim = working ? (hover ? BRASS_LIT : BRASS) : hover ? RIM_HOVER : RIM;
        g.fill(x, y, x + SWITCH_W, y + SWITCH_H, rim);
        int ix = x + 1;
        int iy = y + 1;
        int iw = SWITCH_W - 2;
        int ih = SWITCH_H - 2;
        int lit = dye.rgb();
        if (locked) {
            g.fill(ix, iy, ix + iw, iy + ih, on ? mix(lit, 0xFF000000, 0.55F) : GREY);
            for (int i = 0; i < iw; i++) {
                for (int j = 0; j < ih; j++) {
                    if ((i + j) % 3 == 0) {
                        g.fill(ix + i, iy + j, ix + i + 1, iy + j + 1, HATCH);
                    }
                }
            }
            return;
        }
        if (!on) {
            g.fill(ix, iy, ix + iw, iy + ih, mix(lit, 0xFF0C0E11, 0.82F));
            return;
        }
        int dim = mix(lit, 0xFF000000, 0.5F);
        int filled = working ? Math.round(iw * done) : iw;
        if (filled < iw) {
            g.fill(ix + filled, iy, ix + iw, iy + ih, dim);
        }
        if (filled > 0) {
            g.fill(ix, iy, ix + filled, iy + ih, lit);
            g.fill(ix, iy, ix + filled, iy + 1, mix(lit, 0xFFFFFFFF, 0.35F));
            g.fill(ix, iy + ih - 1, ix + filled, iy + ih, mix(lit, 0xFF000000, 0.2F));
        }
    }

    /**
     * A reserve's meter beside its slot: a dark well as tall as the slot's item, filled from its foot as far as what is
     * left serves - the gunpowder's and the iron's two pixels apart, so they read as two (frame to frame, as the slots'
     * are, they read as one long empty gauge).
     */
    private void meter(GuiGraphicsExtractor g, int x, int y, int left, int most) {
        g.fill(x, y, x + METER_W, y + 16, RIM);
        g.fill(x + 1, y + 1, x + METER_W - 1, y + 15, WELL);
        int h = Math.round(14.0F * Math.clamp(left, 0, most) / most);
        if (h > 0) {
            g.fill(x + 1, y + 15 - h, x + METER_W - 1, y + 15, RESERVE);
            g.fill(x + 1, y + 15 - h, x + 2, y + 15, RESERVE_LIT);
        }
    }

    /** {@code a} taken toward {@code b} by {@code t} (0 none, 1 all), opaque. */
    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int gr = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | r << 16 | gr << 8 | bl;
    }

    /** A switch clicked turns its colour on or off, the server deciding (a greyed one turns on only with the copper in). */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Dye dye = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? this.switchAt(event.x(), event.y()) : null;
        if (dye == null) {
            return super.mouseClicked(event, doubleClick);
        }
        boolean on = (this.chosen() & dye.bit()) != 0;
        if (on || !dye.needsCopper || this.copper()) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, DyeWorksBlockEntity.BUTTON + dye.ordinal());
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
        return true;
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        Dye dye = this.switchAt(mouseX, mouseY);
        if (dye != null) {
            this.switchLines(lines, dye);
            return;
        }
        int extra = this.menu.extra();
        if (this.isHovering(METER_X, this.slotY(DyeWorksBlockEntity.GUNPOWDER), METER_W, 16, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.dye_works.gunpowder", DyeWorksBlockEntity.gunpowderOf(extra),
                    DyeWorksBlockEntity.DYES_PER_GUNPOWDER));
            return;
        }
        if (this.isHovering(METER_X, this.slotY(DyeWorksBlockEntity.IRON), METER_W, 16, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.nooktech.dye_works.iron", DyeWorksBlockEntity.ironOf(extra),
                    DyeWorksBlockEntity.DYES_PER_IRON_DUST, DyeWorksBlockEntity.DYES_PER_NUGGET));
            return;
        }
        Slot slot = this.getRawHoveredSlot();
        if (slot != null && slot.index < this.layout().slotCount() && !slot.hasItem()) {
            if (slot.index >= DyeWorksBlockEntity.FIRST_DYE) {
                // an empty result slot: its colour, and whether it is made
                this.switchLines(lines, Dye.ALL[slot.index - DyeWorksBlockEntity.FIRST_DYE]);
                return;
            }
            ItemStack hint = this.hint(slot);
            if (!hint.isEmpty()) {
                // what it takes; the copper's slot also what the copper is for - the others' yields are their meters'
                lines.add(this.takes(slot, hint));
                if (slot.index == DyeWorksBlockEntity.CATALYST) {
                    lines.add(Component.translatable("gui.nooktech.dye_works.catalyst.hint").withStyle(ChatFormatting.GRAY));
                }
                return;
            }
        }
        super.tooltip(lines, mouseX, mouseY);
    }

    /**
     * What a colour's switch says: its dye, whether it is made and how far, and why it is passed over - not what a click
     * does: the switch lit is the colour chosen (the user, 2026-11-25).
     */
    private void switchLines(List<Component> lines, Dye dye) {
        boolean on = (this.chosen() & dye.bit()) != 0;
        boolean locked = dye.needsCopper && !this.copper();
        lines.add(dye.stack().getHoverName().copy().withColor(dye.textRgb()));
        Dye working = DyeWorksBlockEntity.targetOf(this.menu.extra());
        if (on && dye == working && this.menu.status() == TecStatus.RUNNING) {
            lines.add(Component.translatable("gui.nooktech.dye_works.making",
                    TecText.percent(this.menu.progress(), Math.max(1, this.menu.progressMax()))).withColor(TecText.GOOD));
        }
        if (locked) {
            lines.add(Component.translatable(on ? "gui.nooktech.dye_works.waiting" : "gui.nooktech.dye_works.locked").withColor(TecText.WARN));
        } else if (on && this.full(dye)) {
            lines.add(Component.translatable("gui.nooktech.dye_works.full").withColor(TecText.WARN));
        }
    }

    /** What its empty slots show faded: gunpowder, iron in turn, a methanol bottle, the copper; each result slot its own dye. */
    @Override
    protected ItemStack hint(Slot slot) {
        if (slot.index >= this.layout().slotCount()) {
            return ItemStack.EMPTY;
        }
        return switch (slot.index) {
            case DyeWorksBlockEntity.GUNPOWDER -> new ItemStack(Items.GUNPOWDER);
            case DyeWorksBlockEntity.IRON -> new ItemStack(System.currentTimeMillis() / 1_000 % 2 == 0
                    ? dev.nooktech.registry.TecItems.IRON_DUST.get() : Items.IRON_NUGGET);
            case DyeWorksBlockEntity.METHANOL -> new ItemStack(ModOil.METHANOL.get());
            case DyeWorksBlockEntity.CATALYST -> new ItemStack(Items.COPPER_BLOCK.weathering().unaffected());
            default -> Dye.ALL[slot.index - DyeWorksBlockEntity.FIRST_DYE].stack();
        };
    }
}
