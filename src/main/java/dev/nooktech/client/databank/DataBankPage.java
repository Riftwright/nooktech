package dev.nooktech.client.databank;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import dev.nooktech.client.TecScreen;
import dev.nooktech.databank.DataBankExtension;
import dev.nooktech.databank.DataBankNetwork;
import dev.nooktech.databank.DataBankView;
import dev.nooktech.databank.GridScroll;
import dev.nooktech.databank.MobBook;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecItems;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.SpawnerControllerPages;
import dev.nookworks.machine.MachineStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The Mob Data Bank's page on the Spawner Controller's screen (Nookworks 1.4's controller pages): the bank is worked from
 * the controller, which looks like a laptop (the user: 「ポチポチやってスポナーの設定を変えるイメージ」).
 * <ul>
 * <li>At its top the egg slot (a spawn egg fed in registers its mob, the egg used up) and the book's count, "12 / 54",
 * over a bar in three colours - vanilla's mobs, Nookworks', other mods' - each mod's count on hover.</li>
 * <li>Under it the book: every mob a spawner can be set to, then the bosses and the mobs not to be taken out; each
 * registered one its spawn egg, each not yet a black silhouette of it, "???" on hover; those that join by being killed
 * framed red, and said on hover never to be set on a spawner. A click on a registered mob sets every spawner the
 * receiver reaches to it. The mob the spawners are on is framed green. The wheel scrolls it, and its scroll mark can be
 * dragged.</li>
 * <li>A button at its top right turns it to the redstone map: sixteen strengths, each the mob it picks; a strength
 * clicked shows the book again to pick its mob from (a right-click goes back), a strength right-clicked is cleared.</li>
 * <li>Under that two lines of status: power, or how long its data is kept without it; then what the last click did, or
 * what to do next. On hover, the rule that ten hours without power wipe it all.</li>
 * </ul>
 * With no bank beside the controller's receiver it says where one goes. Without its standing power its page does not
 * open (the user, 2026-11-03): it says it has no power, what power it wants, how long its data is kept still and the
 * rule, and nothing more - no book, no map, its egg slot covered.
 * <p>
 * Every line fits its room in all eight languages (tools/gen_lang.py checks them); a mob's long name may still cut a
 * line, and the display then gives both lines whole on hover.
 */
public final class DataBankPage implements SpawnerControllerPages.Page {
    private static final int BAR_X = 30;
    /** The book's head line beside the egg slot, its bar under it. */
    private static final int HEAD_Y = 17;
    private static final int BAR_Y = 27;
    private static final int BAR_W = 114;
    private static final int GRID_X = 8;
    private static final int GRID_Y = 34;
    private static final int CELL = 13;
    private static final int COLUMNS = 11;
    private static final int ROWS = 3;
    private static final int MAP_CELL = 18;
    /** The bay over the status display: from under the title to the grid's foot. */
    private static final int BAY_Y = 15;
    private static final int BAY_BOTTOM = GRID_Y - 1 + ROWS * CELL + 1;
    /**
     * The status display, as tall as Nookworks' own on the controller's settings (22), its two lines three and twelve
     * pixels down it - both whole inside its frame, descenders and all (0.3.0's check: the second sat on its bottom edge) -
     * and its foot a pixel over the inventory's label (Nookworks' SpawnerControllerMenu INVENTORY_Y less 10).
     */
    private static final int DISPLAY_Y = 73;
    private static final int DISPLAY_H = 22;
    private static final int STATUS_Y = DISPLAY_Y + 3;
    /** The status lines' start on the display, past its lamp (MachineStyle#display). */
    private static final int LINE_X = 18;
    private static final int TEXT_W = 160;
    /** The bay's words, a line of the font apart: the room above the status display holds five. */
    private static final int LINE_H = 9;
    private static final int VANILLA = 0xFF6FBF5A;
    private static final int NOOKWORKS = 0xFFE2C27A;
    private static final int OTHER = 0xFF6FA0D8;
    private static final int CELL_BACK = 0xFF4A4F57;
    private static final int KILL_BACK = 0xFF5A3434;
    private static final int SILHOUETTE = 0xFF0E0F12;
    private static final int CURRENT = 0xFF7EDC7E;
    private static final int HOVER = 0x60FFFFFF;

    private enum Mode { BOOK, MAP, PICK }

    private Mode mode = Mode.BOOK;
    private int picking;
    private int scroll;
    private int containerId = -1;
    private List<MobBook.Page> pages = List.of();
    private final Map<Item, Optional<TextureAtlasSprite>> sprites = new HashMap<>();
    private @Nullable ModeButton modeButton;
    private @Nullable SlotCover slotCover;

    @Override
    public Component title() {
        return Component.translatable("gui.nooktech.mob_data_bank.tab");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(TecItems.MOB_DATA_BANK.get());
    }

    @Override
    public void init(SpawnerControllerPages.Context context) {
        // the silhouettes' sprites looked up again: a resource pack changing the atlas left the kept ones pointing at
        // whatever sits where they were (r21 review, T12-3)
        this.sprites.clear();
        if (context.menu().containerId != this.containerId) {
            this.containerId = context.menu().containerId;
            this.mode = Mode.BOOK;
            this.scroll = 0;
        }
        this.pages = MobBook.pages();
        int left = context.left();
        int top = context.top();
        this.modeButton = context.add(new ModeButton(left + context.width() - 26, top + BAY_Y + 1));
        this.slotCover = context.add(new SlotCover(left + DataBankExtension.SLOT_X, top + DataBankExtension.SLOT_Y));
        context.add(new Grid(left + GRID_X, top + GRID_Y - 1, context.width() - 2 * GRID_X, ROWS * CELL + 1, context));
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void render(GuiGraphicsExtractor g, SpawnerControllerPages.Context context, int mouseX, int mouseY, float partialTick) {
        Font font = context.font();
        int x = context.left();
        int y = context.top();
        ContainerData data = context.data();
        DataBankNetwork.Book book = DataBankView.of(context.menu().containerId);
        boolean present = data != null && data.get(DataBankExtension.PRESENT) != 0 && book != null && book.present();
        boolean unpowered = present && data.get(DataBankExtension.POWERED) == 0;
        // the slot closed as soon as the numbers say the bank has no power, not only once its book has come too
        boolean dark = data != null && data.get(DataBankExtension.PRESENT) != 0 && data.get(DataBankExtension.POWERED) == 0;
        MachineStyle.bay(g, x + 5, y + BAY_Y, context.width() - 10, BAY_BOTTOM - BAY_Y);
        // the bay is drawn over the panel after Nookworks framed the page's slot: framed again over it - not while it has
        // no power, when the slot is covered and its page shows that alone
        if (!dark) {
            MachineStyle.slot(g, x + DataBankExtension.SLOT_X - 1, y + DataBankExtension.SLOT_Y - 1);
        }
        if (this.modeButton != null) {
            this.modeButton.setVisible(present && !unpowered);
        }
        if (this.slotCover != null) {
            this.slotCover.setVisible(dark);
        }
        hideEggSlot(dark);
        if (unpowered) {
            this.unpowered(g, context, book, mouseX, mouseY);
            return;
        }
        // the egg slot empty, on hover: what it takes, and that the egg is used up
        int sx = x + DataBankExtension.SLOT_X;
        int sy = y + DataBankExtension.SLOT_Y;
        if (!unpowered && mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16 && this.eggSlot(context).isEmpty()
                && context.menu().getCarried().isEmpty()) {
            tooltip(g, font, List.of(Component.translatable("gui.nooktech.mob_data_bank.egg.slot"),
                    Component.translatable("gui.nooktech.mob_data_bank.egg.slot.tooltip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
        if (!present) {
            Component head = Component.translatable(book == null && data != null && data.get(DataBankExtension.PRESENT) != 0
                    ? "gui.nooktech.mob_data_bank.loading" : "gui.nooktech.mob_data_bank.none");
            MachineStyle.fitText(g, font, head, x + BAR_X, y + HEAD_Y, TEXT_W - BAR_X + 8, MachineStyle.TITLE, false);
            int line = y + GRID_Y;
            for (var part : font.split(Component.translatable("gui.nooktech.mob_data_bank.none.detail"), TEXT_W - 2)) {
                g.text(font, part, x + 9, line, MachineStyle.DIM, false);
                line += LINE_H;
            }
            return;
        }
        Set<Identifier> known = DataBankView.known(book);
        int[] all = MobBook.count(this.pages, known, null);
        MachineStyle.fitText(g, font, Component.translatable("gui.nooktech.mob_data_bank.book", TecText.number(all[0]), TecText.number(all[1])),
                x + BAR_X, y + HEAD_Y, BAR_W, MachineStyle.TEXT, false);
        this.bar(g, x + BAR_X, y + BAR_Y, known);
        if (mouseX >= x + BAR_X && mouseX < x + BAR_X + BAR_W && mouseY >= y + HEAD_Y - 1 && mouseY < y + BAR_Y + 5) {
            tooltip(g, font, this.barTooltip(known), mouseX, mouseY);
        }
        MachineStyle.display(g, x + 7, y + DISPLAY_Y, context.width() - 14, DISPLAY_H, this.tone(data));
        Component first = this.firstLine(data, known);
        Component second = this.secondLine(context, data, book, known);
        int room = lineRoom(context);
        boolean cut = MachineStyle.fitText(g, font, first, x + LINE_X, y + STATUS_Y, room, MachineStyle.toneColour(this.tone(data)), false);
        cut |= MachineStyle.fitText(g, font, second, x + LINE_X, y + STATUS_Y + 9, room, MachineStyle.DIM, false);
        // the status display, on hover: both lines whole if one was cut (a mob's long name), and the rule that ten hours
        // without power wipe it all
        if (mouseX >= x + 7 && mouseX < x + context.width() - 7 && mouseY >= y + DISPLAY_Y && mouseY < y + DISPLAY_Y + DISPLAY_H) {
            List<Component> lines = new ArrayList<>();
            if (cut) {
                lines.add(first);
                lines.add(second);
            }
            lines.add(oneLine(Component.translatable("gui.nooktech.mob_data_bank.rule")).withStyle(cut ? ChatFormatting.GRAY : ChatFormatting.WHITE));
            tooltip(g, font, lines, mouseX, mouseY);
        }
    }

    /** The room of a status line: from past the display's lamp to short of its right edge. */
    private static int lineRoom(SpawnerControllerPages.Context context) {
        return context.width() - 10 - LINE_X;
    }

    /**
     * {@code lines} as a tooltip, each broken at {@link TecScreen#TOOLTIP_W} as every other screen's are: Chinese and
     * Japanese between words (TecScreen#wrap), never mid-word at the window's edge. The page's tooltips were set whole,
     * so in a narrow window its rule ran on in one line that the game cut where the window ended (the self-check of
     * 2026-11-28).
     */
    static void tooltip(GuiGraphicsExtractor g, Font font, List<Component> lines, int mouseX, int mouseY) {
        List<net.minecraft.util.FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            wrapped.addAll(TecScreen.wrap(font, line, TecScreen.TOOLTIP_W));
        }
        g.setTooltipForNextFrame(font, wrapped, mouseX, mouseY);
    }

    /** {@code text} on one line, for a tooltip: its breaks at phrase boundaries (put in for a wrapped page) taken out. */
    public static net.minecraft.network.chat.MutableComponent oneLine(Component text) {
        return Component.literal(text.getString().replace("\n", ""));
    }

    /**
     * Its page without its standing power: that it has none and what it wants, how long its data is kept still (with any
     * data in it) and the rule that ten hours without power wipe it all, bosses included - nothing more.
     */
    private void unpowered(GuiGraphicsExtractor g, SpawnerControllerPages.Context context, DataBankNetwork.Book book, int mouseX, int mouseY) {
        Font font = context.font();
        int x = context.left();
        int y = context.top();
        ContainerData data = context.data();
        int bad = MachineStyle.toneColour(MachineStatus.Tone.BAD);
        MachineStyle.fitText(g, font, Component.translatable("gui.nooktech.mob_data_bank.status.no_power.empty"), x + 9, y + HEAD_Y,
                context.width() - 18, bad, false);
        // its want (three lines at most) and the rule (two), five lines of the font between its head and the display
        int line = y + HEAD_Y + 11;
        for (var part : font.split(Component.translatable("gui.nooktech.mob_data_bank.unpowered.detail",
                TecText.number(MobDataBankBlockEntity.standingCost())), TEXT_W - 2)) {
            g.text(font, part, x + 9, line, MachineStyle.DIM, false);
            line += LINE_H;
        }
        for (var part : font.split(Component.translatable("gui.nooktech.mob_data_bank.rule"), TEXT_W - 2)) {
            g.text(font, part, x + 9, line, MachineStyle.TEXT, false);
            line += LINE_H;
        }
        boolean hasData = !book.book().isEmpty() || book.map().stream().anyMatch(mob -> !mob.isEmpty());
        MachineStyle.display(g, x + 7, y + DISPLAY_Y, context.width() - 14, DISPLAY_H, MachineStatus.Tone.BAD);
        Component left = hasData ? Component.translatable("gui.nooktech.mob_data_bank.status.no_power",
                TecText.duration(data.get(DataBankExtension.MINUTES_LEFT) * 1200L))
                : Component.translatable("gui.nooktech.mob_data_bank.status.no_power.empty");
        MachineStyle.fitText(g, font, left, x + LINE_X, y + DISPLAY_Y + (DISPLAY_H - 8) / 2, lineRoom(context), bad, false);
    }

    /** The book's bar: how much of it is held, each mod's share in its own colour, over a dark groove. */
    private void bar(GuiGraphicsExtractor g, int x, int y, Set<Identifier> known) {
        g.fill(x, y, x + BAR_W, y + 5, 0xFF1B1E23);
        int total = this.pages.size();
        if (total == 0) {
            return;
        }
        int at = x + 1;
        for (MobBook.Group group : MobBook.Group.values()) {
            int have = MobBook.count(this.pages, known, group)[0];
            int width = Math.round((BAR_W - 2) * (float) have / total);
            if (width > 0) {
                int colour = group == MobBook.Group.VANILLA ? VANILLA : group == MobBook.Group.NOOKWORKS ? NOOKWORKS : OTHER;
                g.fill(at, y + 1, at + width, y + 4, colour);
                at += width;
            }
        }
    }

    /** The book's count by mod - vanilla's, Nookworks', other mods' (each there only with a mob of its own) - and its kill-only part. */
    private List<Component> barTooltip(Set<Identifier> known) {
        List<Component> lines = new ArrayList<>();
        int[] all = MobBook.count(this.pages, known, null);
        lines.add(Component.translatable("gui.nooktech.mob_data_bank.book", TecText.number(all[0]), TecText.number(all[1])));
        int[] colours = {VANILLA, NOOKWORKS, OTHER};
        for (MobBook.Group group : MobBook.Group.values()) {
            int[] count = MobBook.count(this.pages, known, group);
            if (count[1] > 0) {
                lines.add(Component.translatable("gui.nooktech.mob_data_bank.group." + group.name().toLowerCase(java.util.Locale.ROOT),
                        TecText.number(count[0]), TecText.number(count[1])).withColor(colours[group.ordinal()] & 0xFFFFFF));
            }
        }
        int have = 0;
        int of = 0;
        for (MobBook.Page page : this.pages) {
            if (!page.kind().spawnable()) {
                of++;
                have += known.contains(page.id()) ? 1 : 0;
            }
        }
        if (of > 0) {
            lines.add(Component.translatable("gui.nooktech.mob_data_bank.group.kill_only", TecText.number(have), TecText.number(of))
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private MachineStatus.Tone tone(@Nullable ContainerData data) {
        if (data == null) {
            return MachineStatus.Tone.QUIET;
        }
        return data.get(DataBankExtension.POWERED) != 0 ? MachineStatus.Tone.GOOD : MachineStatus.Tone.BAD;
    }

    /** Its power: linked spawners and its draw, or how long its data is kept without power. */
    private Component firstLine(@Nullable ContainerData data, Set<Identifier> known) {
        if (data == null) {
            return Component.empty();
        }
        if (data.get(DataBankExtension.POWERED) != 0) {
            // one spawner said as one ("1 spawner"), each language its own way, as Nookworks' controller says it
            int linked = data.get(DataBankExtension.LINKED);
            return Component.translatable("gui.nooktech.mob_data_bank.status.running" + (linked == 1 ? ".one" : ""), TecText.number(linked),
                    TecText.number(MobDataBankBlockEntity.standingCost()));
        }
        return known.isEmpty() ? Component.translatable("gui.nooktech.mob_data_bank.status.no_power.empty")
                : Component.translatable("gui.nooktech.mob_data_bank.status.no_power",
                        TecText.duration(data.get(DataBankExtension.MINUTES_LEFT) * 1200L));
    }

    /** What the last click did, for a few seconds; else what to do next, or what the spawners are on. */
    private Component secondLine(SpawnerControllerPages.Context context, @Nullable ContainerData data, DataBankNetwork.Book book,
            Set<Identifier> known) {
        if (this.mode == Mode.PICK) {
            return Component.translatable("gui.nooktech.mob_data_bank.pick", this.picking);
        }
        if (data != null && data.get(DataBankExtension.RESULT_AGE) < 80) {
            Component said = this.result(data, book);
            if (said != null) {
                return said;
            }
        }
        ItemStack egg = context.menu().slots.isEmpty() ? ItemStack.EMPTY : this.eggSlot(context);
        if (!egg.isEmpty()) {
            var type = MobBook.registers(egg);
            if (type != null && known.contains(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type))) {
                return Component.translatable("gui.nooktech.mob_data_bank.egg.known");
            }
        }
        if (this.mode == Mode.MAP) {
            return Component.translatable("gui.nooktech.mob_data_bank.map.hint");
        }
        if (data != null && data.get(DataBankExtension.COOLDOWN) > 0) {
            return Component.translatable("gui.nooktech.mob_data_bank.cooldown", TecText.duration(data.get(DataBankExtension.COOLDOWN)));
        }
        if (book.lastMob().isPresent() && data != null && data.get(DataBankExtension.SINCE_SWITCH) > 0) {
            return Component.translatable("gui.nooktech.mob_data_bank.last", name(book.lastMob().get()),
                    TecText.duration((data.get(DataBankExtension.SINCE_SWITCH) - 1) * 1200L));
        }
        return Component.translatable(known.isEmpty() ? "gui.nooktech.mob_data_bank.hint.empty" : "gui.nooktech.mob_data_bank.hint.click");
    }

    private ItemStack eggSlot(SpawnerControllerPages.Context context) {
        for (var slot : context.menu().slots) {
            if (slot.isActive() && !(slot.container instanceof net.minecraft.world.entity.player.Inventory)) {
                return slot.getItem();
            }
        }
        return ItemStack.EMPTY;
    }

    private @Nullable Component result(ContainerData data, DataBankNetwork.Book book) {
        String k = "gui.nooktech.mob_data_bank.result.";
        return switch (MobDataBankBlockEntity.Result.byId(data.get(DataBankExtension.RESULT))) {
            case SWITCHED -> book.lastMob().map(mob -> (Component) Component.translatable(k + "switched", name(mob))).orElse(null);
            case ALREADY -> book.lastMob().map(mob -> (Component) Component.translatable(k + "already", name(mob))).orElse(null);
            case NOT_KNOWN -> Component.translatable(k + "not_known");
            case NOT_SPAWNABLE -> Component.translatable(k + "not_spawnable");
            case NO_POWER -> Component.translatable(k + "no_power");
            case NO_POWER_TO_SWITCH -> Component.translatable(k + "no_power_to_switch", TecText.number(MobDataBankBlockEntity.switchCost()));
            case COOLDOWN -> Component.translatable(k + "cooldown");
            case NO_SPAWNERS -> Component.translatable(k + "no_spawners");
            case REGISTERED -> Component.translatable(k + "registered");
            case MAPPED -> Component.translatable(k + "mapped");
            case NONE -> null;
        };
    }

    // ---------------------------------------------------------------- the mobs

    static Component name(Identifier mob) {
        MobBook.Page page = MobBook.page(mob);
        return page == null ? Component.literal(mob.toString()) : page.type().getDescription();
    }

    /** The spawn egg of {@code page}'s mob, or a skull for one with none (a boss of another mod may have none). */
    private static ItemStack egg(MobBook.Page page) {
        return dev.nooktech.databank.MobBook.egg(page.type()).map(item -> new ItemStack(item.value())).orElseGet(() -> new ItemStack(Items.SKELETON_SKULL));
    }

    /** The picture of {@code stack}'s item model (its particle: an egg's own texture), for its silhouette; empty with none. */
    private Optional<TextureAtlasSprite> sprite(ItemStack stack) {
        return this.sprites.computeIfAbsent(stack.getItem(), item -> {
            Minecraft mc = Minecraft.getInstance();
            ItemStackRenderState state = new ItemStackRenderState();
            mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, mc.level, null, 0);
            Material.Baked baked = state.pickParticleMaterial(RandomSource.create(0L));
            return Optional.ofNullable(baked == null ? null : baked.sprite());
        });
    }

    /** Draws {@code page}'s mob at {@code x}, {@code y} at {@code size} pixels: its egg if registered, a black silhouette of it if not. */
    private void mob(GuiGraphicsExtractor g, MobBook.Page page, boolean registered, int x, int y, int size) {
        ItemStack egg = egg(page);
        if (registered) {
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(size / 16.0F, size / 16.0F);
            g.item(egg, 0, 0);
            g.pose().popMatrix();
            return;
        }
        Optional<TextureAtlasSprite> sprite = this.sprite(egg);
        if (sprite.isPresent()) {
            g.blitSprite(GuiPipeline.TEXTURED, sprite.get(), x, y, size, size, SILHOUETTE);
        } else {
            g.fill(x + size / 4, y + size / 4, x + size - size / 4, y + size - size / 4, SILHOUETTE);
        }
    }

    /** The book's pages the grid shows: all, or picking a mob for a strength only those a spawner can be set to and held. */
    private List<MobBook.Page> shown(Set<Identifier> known) {
        if (this.mode != Mode.PICK) {
            return this.pages;
        }
        List<MobBook.Page> held = new ArrayList<>();
        for (MobBook.Page page : this.pages) {
            if (page.kind().spawnable() && known.contains(page.id())) {
                held.add(page);
            }
        }
        return held;
    }

    private List<Component> tooltip(MobBook.Page page, boolean registered, DataBankNetwork.@Nullable Book book) {
        List<Component> lines = new ArrayList<>();
        if (!registered) {
            lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.unknown"));
            lines.add(Component.translatable(page.kind().spawnable() ? "gui.nooktech.mob_data_bank.mob.unknown.egg"
                    : "gui.nooktech.mob_data_bank.mob.unknown.kill").withStyle(ChatFormatting.GRAY));
            return lines;
        }
        lines.add(page.type().getDescription());
        lines.add(Component.literal(ModList.get().getModContainerById(page.id().getNamespace())
                .map(c -> c.getModInfo().getDisplayName()).orElse(page.id().getNamespace())).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        switch (page.kind()) {
            case BOSS -> lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.boss").withStyle(ChatFormatting.RED));
            case RARE -> lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.rare").withStyle(ChatFormatting.RED));
            case DANGER -> {
                lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.danger").withStyle(ChatFormatting.RED));
                lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.danger.detail").withStyle(ChatFormatting.GRAY));
            }
            case SPAWNABLE -> {
                if (this.mode == Mode.PICK) {
                    lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.pick", this.picking).withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable("gui.nooktech.mob_data_bank.pick.back").withStyle(ChatFormatting.GRAY));
                } else if (book != null && book.lastMob().filter(page.id()::equals).isPresent()) {
                    lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.current").withStyle(ChatFormatting.GREEN));
                } else {
                    lines.add(Component.translatable("gui.nooktech.mob_data_bank.mob.click", TecText.number(MobDataBankBlockEntity.switchCost()))
                            .withStyle(ChatFormatting.GRAY));
                }
            }
        }
        return lines;
    }

    /**
     * For {@link DataBankExtension#clientDark}: on the client's own thread, whether its open Spawner Controller screen has
     * a bank without its power (the bank's numbers, as the page reads them). Elsewhere false - the integrated server's
     * thread asks the bank itself.
     */
    public static boolean dark() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || minecraft.player == null
                || !(minecraft.player.containerMenu instanceof dev.nookworks.spawner.SpawnerControllerMenu menu)) {
            return false;
        }
        ContainerData data = menu.extensionData(DataBankExtension.ID);
        return data != null && data.get(DataBankExtension.PRESENT) != 0 && data.get(DataBankExtension.POWERED) == 0;
    }

    // ---------------------------------------------------------------- its widgets

    /**
     * Turns the wheel over the page's grid. Nookworks' controller screen is a container screen, whose wheel goes only to a
     * slot's item (vanilla's AbstractContainerScreen#mouseScrolled never asks its widgets), so the grid never scrolled
     * (0.3.0's check): the screen's wheel event is taken first, for the grid under the pointer.
     */
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        for (var child : event.getScreen().children()) {
            if (child instanceof Grid grid && grid.isVisible() && grid.isMouseOver(event.getMouseX(), event.getMouseY())
                    && grid.mouseScrolled(event.getMouseX(), event.getMouseY(), event.getScrollDeltaX(), event.getScrollDeltaY())) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** The book's mobs, or the redstone map's sixteen strengths: drawn, clicked, scrolled by the wheel or its mark dragged. */
    private final class Grid extends AbstractWidget {
        private static final int TRACK = ROWS * CELL - 1;
        private final SpawnerControllerPages.Context context;
        /** Whether the scroll mark is held, dragged since a click on it. */
        private boolean dragging;

        Grid(int x, int y, int width, int height, SpawnerControllerPages.Context context) {
            super(x, y, width, height, Component.translatable("gui.nooktech.mob_data_bank.tab"));
            this.context = context;
        }

        /** The book to show and click through: none while there is no bank, or it has no power (its page does not open). */
        private DataBankNetwork.@Nullable Book book() {
            DataBankNetwork.Book book = DataBankView.of(this.context.menu().containerId);
            ContainerData data = this.context.data();
            return book != null && book.present() && data != null && data.get(DataBankExtension.PRESENT) != 0
                    && data.get(DataBankExtension.POWERED) != 0 ? book : null;
        }

        /** The furthest the shown list scrolls, in rows (0: no scroll mark), or -1 on the map, which does not scroll. */
        private int maxScroll() {
            DataBankNetwork.Book book = this.book();
            if (book == null || DataBankPage.this.mode == Mode.MAP) {
                return -1;
            }
            return GridScroll.max(DataBankPage.this.shown(DataBankView.known(book)).size(), COLUMNS, ROWS);
        }

        /** The scroll mark's left edge. */
        private int markX() {
            return this.getX() + COLUMNS * CELL + 2;
        }

        /** The knob's height, for a list of {@code count}. */
        private int knob(int count) {
            return GridScroll.knob(TRACK, ROWS, GridScroll.rows(count, COLUMNS));
        }

        /** Scrolls to where the mark held at height {@code mouseY} stands. */
        private void dragTo(double mouseY) {
            DataBankNetwork.Book book = this.book();
            int max = this.maxScroll();
            if (book == null || max <= 0) {
                return;
            }
            int knob = this.knob(DataBankPage.this.shown(DataBankView.known(book)).size());
            DataBankPage.this.scroll = GridScroll.fromKnob(mouseY - (this.getY() + 1), TRACK, knob, max);
        }

        /** The index in the grid's list under the mouse, or -1. */
        private int at(double mouseX, double mouseY, int count) {
            int cx = (int) Math.floor((mouseX - this.getX()) / CELL);
            int cy = (int) Math.floor((mouseY - this.getY() - 1) / CELL);
            if (cx < 0 || cx >= COLUMNS || cy < 0 || cy >= ROWS) {
                return -1;
            }
            int index = (DataBankPage.this.scroll + cy) * COLUMNS + cx;
            return index < count ? index : -1;
        }

        /** The strength under the mouse on the map, or -1. */
        private int strengthAt(double mouseX, double mouseY) {
            int cx = (int) Math.floor((mouseX - this.getX()) / MAP_CELL);
            int cy = (int) Math.floor((mouseY - this.getY() - 1) / MAP_CELL);
            return cx >= 0 && cx < 8 && cy >= 0 && cy < 2 ? cy * 8 + cx : -1;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
            int mouseX = g.mouseX();
            int mouseY = g.mouseY();
            DataBankNetwork.Book book = this.book();
            if (book == null) {
                return;
            }
            Set<Identifier> known = DataBankView.known(book);
            if (DataBankPage.this.mode == Mode.MAP) {
                this.map(g, book, mouseX, mouseY);
                return;
            }
            List<MobBook.Page> list = DataBankPage.this.shown(known);
            int maxScroll = GridScroll.max(list.size(), COLUMNS, ROWS);
            DataBankPage.this.scroll = GridScroll.clamp(DataBankPage.this.scroll, maxScroll);
            int hovered = this.isHovered() ? this.at(mouseX, mouseY, list.size()) : -1;
            for (int row = 0; row < ROWS; row++) {
                for (int col = 0; col < COLUMNS; col++) {
                    int index = (DataBankPage.this.scroll + row) * COLUMNS + col;
                    if (index >= list.size()) {
                        continue;
                    }
                    MobBook.Page page = list.get(index);
                    int cx = this.getX() + col * CELL;
                    int cy = this.getY() + 1 + row * CELL;
                    boolean registered = known.contains(page.id());
                    g.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, page.kind().spawnable() ? CELL_BACK : KILL_BACK);
                    DataBankPage.this.mob(g, page, registered, cx, cy, CELL - 1);
                    if (registered && book.lastMob().filter(page.id()::equals).isPresent()) {
                        outline(g, cx - 1, cy - 1, CELL + 1, CURRENT);
                    }
                    if (index == hovered) {
                        g.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, HOVER);
                    }
                }
            }
            if (maxScroll > 0) {
                // a slim scroll mark down the right, its knob lit while held or pointed at
                int x = this.markX();
                g.fill(x, this.getY() + 1, x + 3, this.getY() + 1 + TRACK, 0xFF1B1E23);
                int knob = this.knob(list.size());
                int y = this.getY() + 1 + GridScroll.knobTop(TRACK, knob, DataBankPage.this.scroll, maxScroll);
                boolean lit = this.dragging || this.isHovered() && mouseX >= x - 1 && mouseX < x + 4;
                g.fill(x, y, x + 3, y + knob, lit ? MachineStyle.TEXT : MachineStyle.DIM);
            }
            if (hovered >= 0) {
                MobBook.Page page = list.get(hovered);
                DataBankPage.tooltip(g, Minecraft.getInstance().font, DataBankPage.this.tooltip(page, known.contains(page.id()), book), mouseX, mouseY);
            } else if (DataBankPage.this.mode == Mode.PICK && list.isEmpty()) {
                g.text(Minecraft.getInstance().font, Component.translatable("gui.nooktech.mob_data_bank.pick.none"), this.getX() + 1,
                        this.getY() + 4, MachineStyle.DIM, false);
            }
        }

        /** The redstone map: sixteen strengths, two rows of eight, each its number and the egg of the mob it picks. */
        private void map(GuiGraphicsExtractor g, DataBankNetwork.Book book, int mouseX, int mouseY) {
            Font font = Minecraft.getInstance().font;
            int hovered = this.isHovered() ? this.strengthAt(mouseX, mouseY) : -1;
            for (int s = 0; s < MobDataBankBlockEntity.STRENGTHS; s++) {
                int cx = this.getX() + (s % 8) * MAP_CELL;
                int cy = this.getY() + 1 + (s / 8) * MAP_CELL;
                MachineStyle.slot(g, cx, cy);
                Identifier mob = DataBankView.mapped(book, s);
                MobBook.Page page = mob == null ? null : MobBook.page(mob);
                if (page != null) {
                    DataBankPage.this.mob(g, page, true, cx + 1, cy + 1, 16);
                }
                g.pose().pushMatrix();
                g.pose().translate(cx + 2, cy + 2);
                g.pose().scale(0.5F, 0.5F);
                g.text(font, String.valueOf(s), 0, 0, 0xFFE0352B, true);
                g.pose().popMatrix();
                if (s == hovered) {
                    g.fill(cx + 1, cy + 1, cx + 17, cy + 17, HOVER);
                }
            }
            if (hovered >= 0) {
                Identifier mob = DataBankView.mapped(book, hovered);
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable("gui.nooktech.mob_data_bank.map.cell", hovered));
                lines.add(mob == null ? Component.translatable("gui.nooktech.mob_data_bank.map.cell.empty").withStyle(ChatFormatting.GRAY)
                        : name(mob).copy().withStyle(ChatFormatting.WHITE));
                // a click picks its mob, as the page's second line says; only the right-click that clears one is told
                if (mob != null) {
                    lines.add(Component.translatable("gui.nooktech.mob_data_bank.map.cell.click").withStyle(ChatFormatting.GRAY));
                }
                DataBankPage.tooltip(g, font, lines, mouseX, mouseY);
            }
        }

        private static void outline(GuiGraphicsExtractor g, int x, int y, int size, int colour) {
            g.fill(x, y, x + size, y + 1, colour);
            g.fill(x, y + size - 1, x + size, y + size, colour);
            g.fill(x, y, x + 1, y + size, colour);
            g.fill(x + size - 1, y, x + size, y + size, colour);
        }

        @Override
        protected boolean isValidClickButton(MouseButtonInfo button) {
            return button.button() == InputConstants.MOUSE_BUTTON_LEFT || button.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        }

        /**
         * Silent as it is pressed: {@link #onClick} clicks only where a click does something (the sound check of
         * 2026-11-14: an empty cell, a mob not known or not to be spawned, a right click on the book all clicked).
         */
        @Override
        public void playDownSound(net.minecraft.client.sounds.SoundManager sounds) {}

        /** The button's click, for a press that did something. */
        private void clicked() {
            AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            DataBankNetwork.Book book = this.book();
            if (book == null) {
                return;
            }
            boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
            int id = this.context.menu().containerId;
            // the scroll mark taken hold of: the list follows it while the button is held
            if (!right && this.maxScroll() > 0 && event.x() >= this.markX() - 1 && event.x() < this.markX() + 4) {
                this.dragging = true;
                this.dragTo(event.y());
                return;
            }
            if (DataBankPage.this.mode == Mode.MAP) {
                int s = this.strengthAt(event.x(), event.y());
                if (s < 0) {
                    return;
                }
                if (right) {
                    // a strength with no mob on it has nothing to clear: no click
                    if (DataBankView.mapped(book, s) != null) {
                        this.clicked();
                    }
                    this.context.press(DataBankExtension.CLEAR_MAP + s);
                } else {
                    this.clicked();
                    DataBankPage.this.picking = s;
                    DataBankPage.this.mode = Mode.PICK;
                    DataBankPage.this.scroll = 0;
                }
                return;
            }
            if (right) {
                if (DataBankPage.this.mode == Mode.PICK) {
                    this.clicked();
                    DataBankPage.this.mode = Mode.MAP;
                }
                return;
            }
            Set<Identifier> known = DataBankView.known(book);
            List<MobBook.Page> list = DataBankPage.this.shown(known);
            int index = this.at(event.x(), event.y(), list.size());
            if (index < 0) {
                return;
            }
            MobBook.Page page = list.get(index);
            if (!known.contains(page.id()) || !page.kind().spawnable()) {
                return;
            }
            this.clicked();
            if (DataBankPage.this.mode == Mode.PICK) {
                ClientPacketDistributor.sendToServer(new DataBankNetwork.Action(id, DataBankNetwork.Action.MAP, page.id(), DataBankPage.this.picking));
                DataBankPage.this.mode = Mode.MAP;
            } else {
                ClientPacketDistributor.sendToServer(new DataBankNetwork.Action(id, DataBankNetwork.Action.SWITCH, page.id(), 0));
            }
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            if (this.dragging) {
                this.dragTo(event.y());
            }
        }

        @Override
        public void onRelease(MouseButtonEvent event) {
            this.dragging = false;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            int max = this.maxScroll();
            if (!this.isMouseOver(mouseX, mouseY) || max < 0) {
                return false;
            }
            DataBankPage.this.scroll = GridScroll.wheel(DataBankPage.this.scroll, scrollY, max);
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    /**
     * The egg slot's own widget hidden while the bank has no power, shown again with it. 26.4's container screen clicks
     * the slot under the pointer even after a widget took the click (AbstractContainerScreen#mouseClicked asks its hovered
     * slot widget last), so the cover alone let an egg dropped there go into the hidden slot and out again as the server
     * refused it - a flicker (the 26.4 review, 2026-12-09; the user: 「直して」). A hidden widget is neither drawn, lit,
     * hovered, clicked nor dragged over. The slot is found as the page's one: the open page's slots alone are active on
     * Nookworks' controller screen, and the player's inventory is not one of them.
     */
    private static void hideEggSlot(boolean hidden) {
        if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof SlotGroup group) {
                for (SlotWidget widget : group.children()) {
                    Slot slot = widget.slot();
                    if (slot.isActive() && !(slot.container instanceof Inventory) && slot.x == DataBankExtension.SLOT_X
                            && slot.y == DataBankExtension.SLOT_Y) {
                        widget.setVisible(!hidden);
                    }
                }
            }
        }
    }

    /** The top right button: the redstone map from the book, the book from the map. */
    /**
     * Over the egg slot while the bank has no power: takes the clicks the hidden slot would, so nothing goes in or comes
     * out unseen (the server refuses an egg then too: DataBankExtension.BankSlot), and draws nothing.
     */
    private static final class SlotCover extends AbstractWidget {
        SlotCover(int x, int y) {
            super(x, y, 16, 16, Component.translatable("gui.nooktech.mob_data_bank.status.no_power.empty"));
            this.setVisible(false);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {}

        /** Nothing done, nothing heard (the sound check of 2026-11-14). */
        @Override
        public void playDownSound(net.minecraft.client.sounds.SoundManager sounds) {}

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g) {}

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {}
    }

    private final class ModeButton extends AbstractButton {
        ModeButton(int x, int y) {
            super(x, y, 18, 18, Component.translatable("gui.nooktech.mob_data_bank.map.button"));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            DataBankPage.this.mode = DataBankPage.this.mode == Mode.BOOK ? Mode.MAP : Mode.BOOK;
            DataBankPage.this.scroll = 0;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g) {
            int mouseX = g.mouseX();
            int mouseY = g.mouseY();
            MachineStyle.button(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), (this.isHovered() || this.isFocused()), true);
            boolean toMap = DataBankPage.this.mode == Mode.BOOK;
            g.item(new ItemStack(toMap ? Items.REDSTONE : Items.BOOK), this.getX() + 1, this.getY() + 1);
            if (this.isHovered()) {
                DataBankPage.tooltip(g, Minecraft.getInstance().font, List.of(
                        Component.translatable(toMap ? "gui.nooktech.mob_data_bank.map.button" : "gui.nooktech.mob_data_bank.book.button"),
                        Component.translatable(toMap ? "gui.nooktech.mob_data_bank.map.button.tooltip" : "gui.nooktech.mob_data_bank.book.button.tooltip")
                                .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
