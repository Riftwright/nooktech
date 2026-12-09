package dev.nooktech.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import dev.nooktech.client.databank.BankMachineScreen;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.smithing.PoweredSmithingMenu;
import dev.nooktech.smithing.PoweredSmithingTableBlockEntity;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/**
 * The Powered Smithing Table's screen (the user, 2026-11-22: its screens "visual, to be used without thinking", and this
 * one "showing, as a mock-up, how the piece will look with the pattern on it", worn by an armour stand). At the right of
 * both its pages an armour stand turns slowly in a dark well, wearing what the machine is about to make - the very
 * piece, as the server works it out - or, with nothing in yet, a whole suit of iron in the template's pattern, in the
 * colour of the material in its slot (with none there, each material in turn): so a template is seen on armour before
 * a single piece is spent. On the Data Bank's page the stand shows the template under the pointer; a template the bank
 * has learnt, clicked, is the one the machine uses - framed in brass, none used up - and clicked again, the machine
 * goes back to the template in its own slot.
 */
public class PoweredSmithingScreen extends BankMachineScreen<PoweredSmithingMenu> {
    /** The armour stand's well, on both pages. */
    private static final int STAND_X = 112;
    private static final int STAND_Y = 19;
    private static final int STAND_W = 54;
    private static final int STAND_H = 92;
    private static final float STAND_SCALE = 36.0F;
    /** A turn of the stand, in milliseconds. */
    private static final long TURN = 12_000L;
    private static final Vector3fc STAND_TRANSLATION = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final Quaternionfc STAND_ANGLE = new Quaternionf().rotationXYZ(0.43633232F, 0.0F, (float) Math.PI);
    /** The templates' grid on the bank's page: five across, four down. */
    private static final int GRID_X = 8;
    private static final int GRID_Y = 20;
    private static final int COLUMNS = 5;
    private static final int ROWS = 4;
    private static final List<Item> SUIT = List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);

    private final ArmorStandRenderState stand = new ArmorStandRenderState();
    private int scroll;
    private @Nullable List<Item> materials;

    public PoweredSmithingScreen(PoweredSmithingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.stand.entityType = EntityTypes.ARMOR_STAND;
        this.stand.showBasePlate = false;
        this.stand.showArms = true;
        this.stand.xRot = 25.0F;
    }

    // ---------------------------------------------------------------- the armour stand

    /** Every item that gives a trim its colour, in the registry's order: what the stand turns through with no material in. */
    private List<Item> materials() {
        if (this.materials == null) {
            List<Item> found = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (new ItemStack(item).has(DataComponents.PROVIDES_TRIM_MATERIAL)) {
                    found.add(item);
                }
            }
            this.materials = found;
        }
        return this.materials;
    }

    /** The colour a trim is shown in: the material in its slot's, or with none there each in turn, two seconds each. */
    private @Nullable Holder<TrimMaterial> material() {
        Holder<TrimMaterial> held = this.menu.slots.get(PoweredSmithingTableBlockEntity.ADDITION).getItem().get(DataComponents.PROVIDES_TRIM_MATERIAL);
        if (held != null) {
            return held;
        }
        List<Item> all = this.materials();
        return all.isEmpty() ? null : new ItemStack(all.get((int) (System.currentTimeMillis() / 2_000 % all.size()))).get(DataComponents.PROVIDES_TRIM_MATERIAL);
    }

    private @Nullable Holder<TrimPattern> pattern(@Nullable Item template) {
        Identifier id = template == null ? null : this.menu.pattern(template);
        if (id == null || this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        return this.minecraft.level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).get(ResourceKey.create(Registries.TRIM_PATTERN, id))
                .orElse(null);
    }

    /** The template the stand shows: on the bank's page the one under the pointer; else the one the machine works with. */
    private @Nullable Item shownTemplate() {
        if (this.onBankPage()) {
            int at = this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.scroll, this.lastX, this.lastY);
            if (at >= 0) {
                return this.all().get(at);
            }
        }
        Item chosen = this.menu.chosen();
        if (chosen != null) {
            return chosen;
        }
        ItemStack own = this.menu.slots.get(PoweredSmithingTableBlockEntity.TEMPLATE).getItem();
        return own.isEmpty() ? null : own.getItem();
    }

    /**
     * What the stand wears: what the machine is about to make, if it makes anything and the pointer is on no other
     * template; else the piece in its slot - or with none a suit of iron - in the shown template's pattern; nothing for
     * a template that lays no pattern.
     */
    private List<ItemStack> worn() {
        Item template = this.shownTemplate();
        ItemStack made = this.menu.made();
        Item working = this.menu.chosen() != null ? this.menu.chosen()
                : this.menu.slots.get(PoweredSmithingTableBlockEntity.TEMPLATE).getItem().getItem();
        if (!made.isEmpty() && (template == null || template == working)) {
            return List.of(made);
        }
        Holder<TrimPattern> pattern = this.pattern(template);
        Holder<TrimMaterial> material = this.material();
        if (pattern == null || material == null) {
            return List.of();
        }
        ItemStack base = this.menu.slots.get(PoweredSmithingTableBlockEntity.BASE).getItem();
        List<ItemStack> pieces = new ArrayList<>();
        if (!base.isEmpty() && base.is(ItemTags.TRIMMABLE_ARMOR)) {
            pieces.add(base.copyWithCount(1));
        } else {
            SUIT.forEach(item -> pieces.add(new ItemStack(item)));
        }
        pieces.forEach(piece -> piece.set(DataComponents.TRIM, new ArmorTrim(material, pattern)));
        return pieces;
    }

    private void dress(List<ItemStack> pieces) {
        this.stand.leftHandItemStack = ItemStack.EMPTY;
        this.stand.leftHandItemState.clear();
        this.stand.headEquipment = ItemStack.EMPTY;
        this.stand.headItem.clear();
        this.stand.chestEquipment = ItemStack.EMPTY;
        this.stand.legsEquipment = ItemStack.EMPTY;
        this.stand.feetEquipment = ItemStack.EMPTY;
        ItemModelResolver resolver = this.minecraft.getItemModelResolver();
        for (ItemStack piece : pieces) {
            Equippable equippable = piece.get(DataComponents.EQUIPPABLE);
            EquipmentSlot slot = equippable != null ? equippable.slot() : null;
            if (slot == EquipmentSlot.HEAD) {
                if (HumanoidArmorLayer.shouldRender(piece, EquipmentSlot.HEAD)) {
                    this.stand.headEquipment = piece.copy();
                } else {
                    resolver.updateForTopItem(this.stand.headItem, piece, ItemDisplayContext.HEAD, this.minecraft.level, null, 0);
                }
            } else if (slot == EquipmentSlot.CHEST) {
                this.stand.chestEquipment = piece.copy();
            } else if (slot == EquipmentSlot.LEGS) {
                this.stand.legsEquipment = piece.copy();
            } else if (slot == EquipmentSlot.FEET) {
                this.stand.feetEquipment = piece.copy();
            } else {
                // a tool, a weapon: in its hand, as the smithing table's own stand holds one
                this.stand.leftHandItemStack = piece.copy();
                resolver.updateForTopItem(this.stand.leftHandItemState, piece, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, this.minecraft.level, null, 0);
            }
        }
    }

    /** The stand in its well, turning; with nothing to show, what to do, in the well. */
    private void stand(GuiGraphicsExtractor g, int x, int y) {
        MachineStyle.well(g, x + STAND_X, y + STAND_Y, STAND_W, STAND_H);
        List<ItemStack> worn = this.worn();
        if (worn.isEmpty()) {
            // nothing to wear: what the well is for, in its middle - a bare stand under the words was only clutter
            List<FormattedCharSequence> lines = wrap(this.font, Component.translatable("gui.nooktech.powered_smithing_table.stand"), STAND_W - 6);
            int shown = Math.min(lines.size(), 4);
            for (int i = 0; i < shown; i++) {
                g.text(this.font, lines.get(i), x + STAND_X + 3, y + STAND_Y + (STAND_H - shown * 10) / 2 + i * 10, MachineStyle.DIM, false);
            }
            return;
        }
        this.dress(worn);
        this.stand.bodyRot = 210.0F + System.currentTimeMillis() % TURN * 360.0F / TURN;
        g.entity(this.stand, STAND_SCALE, STAND_TRANSLATION, STAND_ANGLE, null, x + STAND_X + 1, y + STAND_Y + 1, x + STAND_X + STAND_W - 1,
                y + STAND_Y + STAND_H - 1);
    }

    // ---------------------------------------------------------------- the machine's page

    /** Its work tab reads "Smithing": the machine's whole name, the screen's title under it, was cut short in five languages. */
    @Override
    protected Component workTabTitle() {
        return Component.translatable("gui.nooktech.powered_smithing_table.tab.work");
    }

    @Override
    protected void extractWork(GuiGraphicsExtractor g, int x, int y) {
        super.extractWork(g, x, y);
        this.stand(g, x, y);
    }

    /** With the bank's template in use, the machine's own template slot shows it, framed in brass, as the bank's grid does. */
    @Override
    protected boolean inUse(Slot slot) {
        return slot.index == PoweredSmithingTableBlockEntity.TEMPLATE && this.menu.chosen() != null;
    }

    /** No Data Bank beside it, with power, has the template it is set to: framed red, marked "!" (TecScreen). */
    @Override
    protected boolean unavailable(Slot slot) {
        return this.inUse(slot) && this.menu.bankAway();
    }

    @Override
    protected Component unavailableWhy(Slot slot) {
        return Component.translatable("gui.nooktech.status.powered_smithing_table.no_bank.detail");
    }

    /**
     * Its empty slots show, faded, what goes in: the template in use - the bank's, or each there is in turn - a piece of
     * armour, a material; its result what it is about to make.
     */
    @Override
    protected ItemStack hint(Slot slot) {
        long turn = System.currentTimeMillis() / 1_000;
        return switch (slot.index) {
            case PoweredSmithingTableBlockEntity.TEMPLATE -> {
                Item chosen = this.menu.chosen();
                List<Item> all = this.menu.all();
                yield chosen != null ? new ItemStack(chosen) : all.isEmpty() ? ItemStack.EMPTY : new ItemStack(all.get((int) (turn % all.size())));
            }
            case PoweredSmithingTableBlockEntity.BASE -> new ItemStack(SUIT.get((int) (turn % SUIT.size())));
            case PoweredSmithingTableBlockEntity.ADDITION -> {
                List<Item> all = this.materials();
                yield all.isEmpty() ? ItemStack.EMPTY : new ItemStack(all.get((int) (turn % all.size())));
            }
            case PoweredSmithingTableBlockEntity.OUTPUT -> this.menu.made().copy();
            default -> super.hint(slot);
        };
    }

    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        if (slot.index > PoweredSmithingTableBlockEntity.OUTPUT) {
            return super.takes(slot, hint); // its gear's fitting, the bank's collecting slot
        }
        if (slot.index == PoweredSmithingTableBlockEntity.OUTPUT) {
            return AutoCrafterBlockEntity.makes(hint).withStyle(ChatFormatting.GRAY);
        }
        if (slot.index == PoweredSmithingTableBlockEntity.TEMPLATE && this.menu.chosen() != null) {
            return Component.translatable("gui.nooktech.powered_smithing_table.slot.bank", hint.getHoverName()).withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable("gui.nooktech.powered_smithing_table.slot." + switch (slot.index) {
            case PoweredSmithingTableBlockEntity.TEMPLATE -> "template";
            case PoweredSmithingTableBlockEntity.BASE -> "base";
            default -> "addition";
        }).withStyle(ChatFormatting.GRAY);
    }

    // ---------------------------------------------------------------- the Data Bank's page

    @Override
    protected void extractBankPage(GuiGraphicsExtractor g, int x, int y) {
        List<Item> learnt = this.menu.learnt();
        this.scroll = this.gridScrolled(this.scroll, 0, COLUMNS, ROWS);
        this.grid(g, x, y, GRID_X, GRID_Y, COLUMNS, ROWS, this.scroll, learnt, this.menu.chosen());
        this.stand(g, x, y);
        // beside the collecting slot: how much of the collection the bank holds
        g.text(this.font, this.count(learnt), x + PoweredSmithingMenu.COLLECT_X + 22, y + PoweredSmithingMenu.COLLECT_Y + 4, MachineStyle.TEXT, false);
    }

    @Override
    protected boolean bankClicked(MouseButtonEvent event) {
        int at = this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.scroll, event.x(), event.y());
        if (at < 0) {
            return false;
        }
        // the one in use is clicked to go back whether the bank still holds it or not (r2, Gemini I-01)
        if (this.menu.learnt().contains(this.all().get(at)) || this.all().get(at) == this.menu.chosen()) {
            this.button(PoweredSmithingMenu.TEMPLATE_BUTTON + this.menu.all().indexOf(this.all().get(at)));
        }
        return true;
    }

    /**
     * On the machine's page, a click with an empty hand on its own empty template slot while it is set to a bank's
     * template (or waits for a bank) sets it back to its own slot: the way back that needs no bank (r2, Gemini I-01). A
     * left click is the game's MOUSE_BUTTON_LEFT, 1 since its input went through SDL (26.3): asked as 0, it never came
     * (found 2026-11-25).
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.page() == dev.nooktech.databank.BankMachineMenu.WORK && this.getRawHoveredSlot() != null
                && this.getRawHoveredSlot().index == PoweredSmithingTableBlockEntity.TEMPLATE && !this.getRawHoveredSlot().hasItem()
                && this.menu.getCarried().isEmpty()
                && (this.menu.chosen() != null || this.menu.status() == dev.nooktech.machine.TecStatus.NO_BANK)) {
            this.button(PoweredSmithingMenu.CLEAR_TEMPLATE);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.onBankPage() && this.isHovering(GRID_X, GRID_Y, COLUMNS * CELL + 4, ROWS * CELL, x, y)) {
            this.scroll = this.gridScrolled(this.scroll, scrollY, COLUMNS, ROWS);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    /**
     * A template's name and nothing more (the user, 2026-11-25: 「型は名前だけでいいよ」) - the grid already shows which are
     * learnt (faded the rest) and which is in use (framed) - left of the pointer, clear of the stand that shows it.
     */
    @Override
    protected void bankTooltip(List<Component> lines, int mouseX, int mouseY) {
        int at = this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.scroll, mouseX, mouseY);
        if (at >= 0) {
            lines.add(new ItemStack(this.all().get(at)).getHoverName());
        }
    }

    @Override
    protected boolean tooltipLeft(int mouseX, int mouseY) {
        return this.onBankPage() && this.gridAt(GRID_X, GRID_Y, COLUMNS, ROWS, this.scroll, mouseX, mouseY) >= 0;
    }
}
