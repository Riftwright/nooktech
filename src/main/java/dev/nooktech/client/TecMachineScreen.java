package dev.nooktech.client;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.nooktech.automation.BlockBreakerBlockEntity;
import dev.nooktech.automation.BlockPlacerBlockEntity;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.farm.FeederBlockEntity;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecTanks;
import dev.nooktech.machine.TecText;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.BatteryFaceMap;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.registry.TecItems;
import dev.nooktech.steel.DesulfurizerBlockEntity;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.UpgradeMenu;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.client.gui.MachineHints;
import dev.nookworks.client.gui.MachineStyle;
import dev.nookworks.client.gui.StepSlider;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

/**
 * The screen of every machine of the add-on, drawn from its {@link TecLayout} in Nookworks' machine look: power down the
 * left, the work in the middle (an arrow, a flame, a battery's charge with its faces beside it), its tanks on the right,
 * each gauge headed by its icon; the status display under the bay; and on its right edge Nookworks' machine tabs, as its
 * own screens have them (the user's design of 2026-11-08): Settings with the redstone mode and a heat machine's power
 * slider, Liquid where it has tanks (a bucket or bottle filled from it or poured into it by hand: TecTanks), Add-on with
 * the parts fitted to it (a speed gear, the Dye Works' copper). It reads as Nookworks' own screens do, in their words: the power gauge
 * coloured by whether there is power for the work (not by the status), what each gauge and empty slot is on hover, and
 * the status's detail - what is missing - under its line. A machine that works on something it does not hold shows it
 * through a window where an input would stand, so its arrow comes from something: the Block Breaker the block in front
 * of it, the Desulfurizer the Generator under it (and with none there, its status says so). The Block Placer's window
 * stands where a result would, so its arrow goes somewhere: the space in front of it, where its blocks go.
 */
public class TecMachineScreen<M extends TecMachineMenu> extends TecScreen<M> implements TabbedScreen {
    private static final int ENERGY_X = 8;
    private static final int ICON_Y = TecLayout.BAY_TOP + 3;
    private static final int GAUGE_Y = TecLayout.GAUGE_TOP;
    private static final int TANK_W = 14;
    /**
     * The panel's steel (Nookworks' MachineStyle): its face, its lit and shaded edges. The window's glass a dark blue-grey,
     * darker in a ring at its rim, so a dark block in it keeps its outline (on near-black glass the Generator's shaded
     * faces sank into it and only its lit edges showed).
     */
    private static final int FACE = 0xFF3B4048;
    private static final int FACE_LIT = 0xFF4A5059;
    private static final int FACE_DARK = 0xFF2B2F35;
    private static final int GLASS = 0xFF1A2028;
    private static final int GLASS_RIM = 0xFF0C0E11;
    private static final int GLINT = 0x55FFFFFF;
    /**
     * The window's glass, row by row: how far in from each side of the plate it starts - a disc sixteen pixels across,
     * the plate's corners round it (where its rivets go). Its rows 2 to 13 are all twelve or more wide, so what is seen,
     * drawn twelve pixels square in the middle, is never cut.
     */
    private static final int[] PORT = {5, 3, 2, 1, 1, 0, 0, 0, 0, 0, 0, 1, 1, 2, 3, 5};
    /** What is seen: three quarters of an item's size, two pixels in, so bare glass shows all round it. */
    private static final float SEEN_SCALE = 0.75F;
    private static final int SEEN_INSET = 2;
    /** The glint: an arc of light round the glass's top left, between its rim and what is seen. */
    private static final int[][] GLINT_ARC = {{5, 1}, {4, 1}, {3, 2}, {2, 3}, {1, 4}, {1, 5}};
    /** The height of the Enchanter's level figure over its arrow, with its gap. */
    private static final int LEVEL_H = 10;
    /** A battery's lines under its bar, down from the bar's top: its charge, then what came in and what went out. */
    private static final int CHARGE_LINE = 21;
    private static final int IN_LINE = 32;
    private static final int OUT_LINE = 43;
    private @Nullable StepSlider slider;
    private final UpgradeScreenParts.SliderTooltip sliderTooltip = new UpgradeScreenParts.SliderTooltip();

    public TecMachineScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TecLayout.WIDTH, menu.layout().height(), menu.layout().bayBottom(), menu.layout().statusY(),
                menu.layout().inventoryY());
    }

    /** Nookworks' machine tabs: Settings, and the Liquid and Add-on tabs where the machine has tanks or parts. */
    @Override
    protected ScreenTabs makeTabs() {
        ScreenTabs tabs = new ScreenTabs(this, this.menu.tabs());
        tabs.liquidChoices(new ScreenTabs.LiquidChoices() {
            @Override
            public void icon(GuiGraphicsExtractor g, int tank, int x, int y) {
                TecIcons.tank(g, TecMachineScreen.this.menu.tankKind(tank), x, y, false);
            }

            @Override
            public Component name(int tank) {
                return Component.translatable(TecMachineScreen.this.menu.tankKind(tank).translationKey());
            }

            @Override
            public ItemStack drawHint() {
                return MachineHints.emptyContainer();
            }

            @Override
            public ItemStack pourHint() {
                return TecMachineScreen.this.filledHint();
            }
        });
        return tabs;
    }

    @Override
    public ScreenTabs tabs() {
        return this.screenTabs();
    }

    @Override
    protected void init() {
        super.init();
        this.slider = null;
        if (this.layout().powerSetting()) {
            // a heat machine's power, in the Settings tab under the redstone mode, its step named beside it
            this.slider = this.addRenderableWidget(new StepSlider(0, 0, UpgradeScreenParts.SLIDER_W, Upgrades.POWER_SPEED.length,
                    Component.translatable("gui.nooktech.power"), this.menu::powerStep, step -> {
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, UpgradeMenu.POWER_BUTTON + step);
                        this.menu.predictPowerStep(step);
                    }));
            StepSlider shown = this.slider;
            this.screenTabs().addSetting(shown, () -> UpgradeScreenParts.label(shown.shown()));
        }
    }

    /**
     * The Liquid tab's bottom slot's hint: a bottle and a bucket of each liquid it pours into a tank (a tank shown flowing
     * in), in turn, as Nookworks' own Liquid tabs fade them (its MachineHints); empty for a machine that takes none (the
     * slot is not shown then).
     */
    private ItemStack filledHint() {
        List<Fluid> taken = new java.util.ArrayList<>();
        for (int i = 0; i < this.layout().shownTanks().size(); i++) {
            if (this.layout().shownTanks().get(i).flow() == TecLayout.Flow.IN) {
                taken.add(TecTanks.liquid(this.menu.tankKind(i)));
            }
        }
        return MachineHints.filledContainer(taken);
    }

    /** Whether the bay shows the machine's work (its gauges, arrow and slots): false on a page of a screen's own. */
    protected boolean workShown() {
        return true;
    }

    /** Whether its arrow is on the screen now, for JEI's click on it: only on the machine's own page. */
    public boolean arrowShown() {
        return this.workShown();
    }

    protected TecLayout layout() {
        return this.menu.layout();
    }

    /** The power gauge's and the tanks' height: down to the bay's foot, in whole cells (TecLayout#gaugeBottom). */
    private int gaugeH() {
        return this.layout().gaugeHeight();
    }

    /** The battery this screen is of, as the client sees it (its faces are block state, sent as any block's are). */
    private BlockState battery() {
        BlockPos pos = this.menu.pos();
        return pos == null || this.minecraft == null || this.minecraft.level == null ? Blocks.AIR.defaultBlockState()
                : this.minecraft.level.getBlockState(pos);
    }

    /** A Large Battery's upper half, over {@code battery} (its lower, where the screen was opened for); null for any other. */
    private @Nullable BlockState upperHalf(BlockState battery) {
        BlockPos pos = this.menu.pos();
        if (!(battery.getBlock() instanceof LargeBatteryBlock) || pos == null || this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        BlockState above = this.minecraft.level.getBlockState(pos.above());
        return above.is(battery.getBlock()) ? above : null;
    }

    @Override
    protected RedstoneMode redstoneMode() {
        return this.menu.redstoneMode();
    }

    @Override
    protected int redstoneButton() {
        return TecMachineMenu.BUTTON_REDSTONE;
    }

    @Override
    protected Component statusLine() {
        String missing = this.missing();
        return missing != null ? Component.translatable(missing)
                : this.menu.status().line(this.layout(), this.menu.progress(), this.menu.progressMax(), this.menu.energyRate());
    }

    @Override
    protected MachineStatus.Tone tone() {
        return this.missing() != null ? MachineStatus.Tone.WARN : this.menu.status().tone;
    }

    /** What its window looks for and does not find, said in place of its status (TecLayout#missingLine); null for none. */
    private @Nullable String missing() {
        return this.layout() == TecLayout.DESULFURIZER ? this.layout().missingLine(this.menu.status(), this.generatorBelow()) : null;
    }

    /**
     * What is missing or in the way, in figures where it has them: the power a tick it wants (Nookworks' own line), the
     * experience and lapis the Enchanter's next job takes and the level it works at, how many of a kind the Feeder feeds
     * up to and how far it looks for them, where a brick furnace is not built whole and how much of a Tar Still's tower
     * stands. Other statuses with more to say have a {@code .detail} line of their own (or of their layout's).
     */
    @Override
    protected @Nullable Component statusDetail() {
        String missing = this.missing();
        if (missing != null) {
            return Component.translatable(missing + ".hint");
        }
        TecStatus status = this.menu.status();
        String own = "gui.nooktech.status." + status.name().toLowerCase(Locale.ROOT) + ".detail";
        return switch (status) {
            // a machine paying by the piece (the Baler, by the stack) has its layout's own words, with no figure a tick
            case NO_POWER -> this.perTick() > 0
                    ? Component.translatable("gui.nookworks.machine.status.no_power.detail", number(this.perTick())) : this.detail(status, own);
            case NO_EXPERIENCE -> Component.translatable(own, number(this.menu.extra()));
            case NO_LAPIS -> Component.translatable(own, EnchanterBlockEntity.LAPIS_COST);
            case NO_ENCHANTMENT -> Component.translatable(own, this.menu.level());
            case CROWDED -> Component.translatable(own, FeederBlockEntity.CROWD);
            case NO_ANIMALS -> Component.translatable(own, FeederBlockEntity.REACH);
            case NOT_FORMED -> {
                // where, as the client's world has it; the layout's shape where it finds nothing wrong (or cannot look)
                BlockPos pos = this.menu.pos();
                var level = this.minecraft == null ? null : this.minecraft.level;
                Component unbuilt = pos == null || level == null ? null : TecStatus.unbuilt(level, pos, this.layout());
                yield unbuilt != null ? unbuilt : this.detail(status, own);
            }
            default -> this.detail(status, own);
        };
    }

    /**
     * The power a tick it uses at work (TecLayout#perTick): its energy figure, but the Block Placer's, FE a block, spread
     * over its beat. Its power gauge's colour and its arrow's pace stay on the figure itself: it sets no block on less.
     */
    private int perTick() {
        return this.layout().perTick(this.menu.energyRate());
    }

    /** A status's {@code .detail} line: its layout's own if it has one, else the status's, else none. */
    private @Nullable Component detail(TecStatus status, String own) {
        String layout = "gui.nooktech.status." + this.layout().name() + "." + status.name().toLowerCase(Locale.ROOT) + ".detail";
        return Language.getInstance().has(layout) ? Component.translatable(layout)
                : Language.getInstance().has(own) ? Component.translatable(own) : null;
    }

    @Override
    protected boolean isFitting(Slot slot) {
        return slot.index < this.layout().slotCount() && this.layout().spots().get(slot.index).fitting();
    }

    /** The Block Placer's next block, as its extra figure says (BlockPlacerBlockEntity#guiExtra). */
    @Override
    protected int nextSlot() {
        return this.layout() == TecLayout.BLOCK_PLACER ? this.menu.extra() : -1;
    }

    @Override
    protected ItemStack hint(Slot slot) {
        return slot.index < this.layout().slotCount() ? TecHints.hint(this.layout(), slot.index, this.menu) : ItemStack.EMPTY;
    }

    /** A gear's fitting takes any speed gear, not only the gold one shown faded in it. */
    @Override
    protected Component takes(Slot slot, ItemStack hint) {
        return SpeedGear.of(hint) != null ? UpgradeScreenParts.takes(Upgrades.Kind.GEAR) : super.takes(slot, hint);
    }

    /**
     * The power gauge's colour, as Nookworks' screens work it out: green while there is power for the work, amber when it
     * runs low, red when there is not enough for a tick of it; a generator's green with any in it. Not the status's:
     * a machine standing idle on a full store is not short of power.
     */
    private MachineStatus.Tone energyTone() {
        int energy = this.menu.energy();
        if (this.layout().generates()) {
            return energy > 0 ? MachineStatus.Tone.GOOD : MachineStatus.Tone.WARN;
        }
        if (energy < Math.max(1, this.menu.energyRate())) {
            return MachineStatus.Tone.BAD;
        }
        return energy < this.menu.energyCapacity() / 5 ? MachineStatus.Tone.WARN : MachineStatus.Tone.GOOD;
    }

    @Override
    protected void extractBay(GuiGraphicsExtractor g, int x, int y) {
        TecLayout layout = this.layout();
        if (this.menu.energyCapacity() > 0 && layout.gauge() != TecLayout.Gauge.CHARGE) {
            MachineStyle.icon(g, MachineStyle.Icon.ENERGY, x + ENERGY_X + 1, y + ICON_Y, this.menu.energy() <= 0);
            MachineStyle.energy(g, x + ENERGY_X, y + GAUGE_Y, this.gaugeH(), this.menu.energy(), this.menu.energyCapacity(), this.energyTone());
        }
        int gx = x + layout.gaugeX();
        int gy = y + layout.gaugeY();
        float done = layout == TecLayout.BLOCK_PLACER ? this.stroke()
                : this.menu.progressMax() > 0 ? Math.min(1.0F, (float) this.menu.progress() / this.menu.progressMax()) : 0.0F;
        switch (layout.gauge()) {
            case ARROW -> MachineStyle.arrow(g, gx, gy, done);
            case FLAME -> MachineStyle.flame(g, gx, gy, done);
            case CHARGE -> {
                // a battery's charge: green with any in it, amber empty - its status says the rest; its faces beside it
                MachineStyle.icon(g, MachineStyle.Icon.ENERGY, gx - 12, gy + 4, this.menu.energy() <= 0);
                MachineStyle.energyBar(g, gx, gy, BatteryFaceMap.room(layout.gaugeX()), 16, this.menu.energy(), this.menu.energyCapacity(),
                        this.menu.energy() > 0 ? MachineStatus.Tone.GOOD : MachineStatus.Tone.WARN);
                BlockState battery = this.battery();
                if (battery.getBlock() instanceof BatteryBlock) {
                    BatteryFaceCells.draw(g, x, y, battery, this.upperHalf(battery));
                }
            }
            case NONE -> {}
        }
        for (int i = 0; i < layout.shownTanks().size(); i++) {
            TecLayout.TankSpot spot = layout.shownTanks().get(i);
            TankKind kind = this.menu.tankKind(i);
            int amount = this.menu.tankAmount(i);
            TecIcons.tank(g, kind, x + spot.x() + 1, y + ICON_Y, amount <= 0);
            MachineStyle.flowMark(g, x + spot.x() + 10, y + ICON_Y + 1, flow(spot.flow()));
            MachineStyle.tank(g, x + spot.x(), y + GAUGE_Y, this.gaugeH(), amount, this.menu.tankCapacity(i), TecIcons.colour(kind),
                    TecIcons.lit(kind));
        }
        if (layout.belowX() >= 0) {
            MachineStyle.below(g, x + layout.belowX(), y + layout.belowY());
        }
        if (layout.hasView()) {
            this.view(g, x + layout.viewX(), y + layout.gaugeY());
        }
    }

    /**
     * How far the Block Placer's arrow has filled: across over the beat after each block it sets (its block entity's
     * rammedAt, on this client's clock), so it sweeps on and on while it works and once a pulse, and stands empty
     * between. It has no job to be part way through.
     */
    private float stroke() {
        BlockPos pos = this.menu.pos();
        var level = this.minecraft == null ? null : this.minecraft.level;
        if (pos == null || level == null || !(level.getBlockEntity(pos) instanceof BlockPlacerBlockEntity placer)) {
            return 0.0F;
        }
        long since = level.getGameTime() - placer.rammedAt();
        return since >= 0 && since < BlockPlacerBlockEntity.INTERVAL ? (since + 1.0F) / BlockPlacerBlockEntity.INTERVAL : 0.0F;
    }

    // ---------------------------------------------------------------- the window onto what it works on

    /**
     * What the window shows - empty for nothing, the glass bare (what belongs there is said on hover and in the status,
     * not shown faded as a slot's part is) - and its hover lines.
     */
    private record Seen(ItemStack stack, List<Component> lines) {}

    /** Whether a Generator stands under the Desulfurizer, as the client's world has it. */
    private boolean generatorBelow() {
        BlockPos pos = this.menu.pos();
        var level = this.minecraft == null ? null : this.minecraft.level;
        return pos != null && level != null && level.getBlockState(pos.below()).is(ModBlocks.GENERATOR.get());
    }

    private Seen seen() {
        BlockPos pos = this.menu.pos();
        var level = this.minecraft == null ? null : this.minecraft.level;
        if (this.layout() == TecLayout.DESULFURIZER) {
            ItemStack stack = new ItemStack(ModItems.GENERATOR.get());
            return this.generatorBelow() ? new Seen(stack, List.of(stack.getHoverName(), grey("gui.nooktech.desulfurizer.generator")))
                    : new Seen(ItemStack.EMPTY, List.of(Component.translatable("gui.nooktech.desulfurizer.no_generator"),
                            grey("gui.nooktech.desulfurizer.no_generator.hint")));
        }
        if (this.layout() == TecLayout.WATER_PUMP) {
            // the water under it, as the client's world has it and as the pump looks (a source block, not a waterlogged
            // one): a bucket of it, water having no item of its own; with none, the glass bare and the status's words
            boolean source = pos != null && level != null && level.getBlockState(pos.below()).is(Blocks.WATER)
                    && level.getFluidState(pos.below()).isSource();
            return source ? new Seen(new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET),
                    List.of(Component.translatable("gui.nooktech.water_pump.source"), grey("gui.nooktech.water_pump.source.hint")))
                    : new Seen(ItemStack.EMPTY, List.of(Component.translatable("gui.nookworks.machine.status.no_water"),
                            grey("gui.nooktech.status.water_pump.no_source.detail")));
        }
        if (this.layout() == TecLayout.BLOCK_PLACER) {
            // the space in front of it, as the client's world has it: bare glass while a block could go there by hand
            // (air, water, grass - its machine's own test), else what stands in the way, the last block it set among them
            if (pos == null || level == null) {
                return new Seen(ItemStack.EMPTY, List.of(grey("gui.nooktech.block_placer.window")));
            }
            BlockState there = level.getBlockState(pos.relative(TecMachineBlock.front(level.getBlockState(pos))));
            return there.canBeReplaced()
                    ? new Seen(ItemStack.EMPTY, List.of(Component.translatable("gui.nooktech.block_placer.window"),
                            grey("gui.nooktech.status.front_taken.detail")))
                    : new Seen(new ItemStack(there.getBlock().asItem()), List.of(there.getBlock().getName(), grey("gui.nooktech.status.front_taken")));
        }
        // the Block Breaker: the block in front of it, as the client's world has it
        if (pos == null || level == null) {
            return new Seen(ItemStack.EMPTY, List.of(grey("gui.nooktech.block_breaker.target")));
        }
        BlockPos at = pos.relative(TecMachineBlock.front(level.getBlockState(pos)));
        BlockState there = level.getBlockState(at);
        boolean breakable = BlockBreakerBlockEntity.breakable(level, at, there);
        if (!breakable && (there.isAir() || !there.getFluidState().isEmpty())) {
            return new Seen(ItemStack.EMPTY, List.of(Component.translatable("gui.nooktech.status.nothing_to_break"),
                    grey("gui.nooktech.block_breaker.target")));
        }
        // a block with no item of its own (fire, a portal) is only named
        return new Seen(new ItemStack(there.getBlock().asItem()), List.of(there.getBlock().getName(),
                grey(breakable ? "gui.nooktech.block_breaker.target" : "gui.nooktech.status.cannot_break")));
    }

    private static Component grey(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    /**
     * The window: a riveted porthole a slot's size, so it never reads as one (a slot is square, sunken and dark; a
     * fitting's is edged in brass and shows its part faded). A raised plate of the panel's dark steel, lit along its top
     * and left, its corners left off; round dark glass sunk in it - the plate's edge in shadow over the glass's top left
     * and catching the light under its bottom right; a rivet in each of the plate's corners. In it the thing, at three
     * quarters of its size so a ring of bare glass shows round it, and an arc of light on that glass.
     */
    private void view(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y - 1, x + 16, y, FACE_LIT);
        g.fill(x - 1, y, x, y + 16, FACE_LIT);
        g.fill(x, y + 16, x + 16, y + 17, FACE_DARK);
        g.fill(x + 16, y, x + 17, y + 16, FACE_DARK);
        g.fill(x, y, x + 16, y + 16, FACE);
        for (int r = 0; r < 16; r++) {
            // its rim a pixel wide: each row's glass, then inside it all but its ends and what borders the rows over and
            // under it (rows 0 and 15 are all rim)
            g.fill(x + PORT[r], y + r, x + 16 - PORT[r], y + r + 1, GLASS_RIM);
            int in = r == 0 || r == 15 ? 8 : Math.max(PORT[r] + 1, Math.max(PORT[r - 1], PORT[r + 1]));
            g.fill(x + in, y + r, x + 16 - in, y + r + 1, GLASS);
        }
        ItemStack seen = this.seen().stack();
        if (!seen.isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(x + SEEN_INSET, y + SEEN_INSET);
            g.pose().scale(SEEN_SCALE, SEEN_SCALE);
            g.fakeItem(seen, 0, 0);
            g.pose().popMatrix();
        }
        // a stratum up, over the item: in the same one a fill is drawn under it (MachineStyle#ghost)
        g.nextStratum();
        // the glass sunk in the plate: the plate's edge round its upper left half in shadow, round its lower right lit
        for (int r = 0; r < 8; r++) {
            if (PORT[r] > 0) {
                g.fill(x + PORT[r] - 1, y + r, x + PORT[r], y + r + 1, FACE_DARK);
            }
            if (r > 0) {
                g.fill(x + PORT[r], y + r - 1, x + PORT[r - 1], y + r, FACE_DARK);
            }
            int b = 15 - r;
            if (PORT[b] > 0) {
                g.fill(x + 16 - PORT[b], y + b, x + 17 - PORT[b], y + b + 1, FACE_LIT);
            }
            if (b < 15) {
                g.fill(x + 16 - PORT[b + 1], y + b + 1, x + 16 - PORT[b], y + b + 2, FACE_LIT);
            }
        }
        for (int[] p : GLINT_ARC) {
            g.fill(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 1, GLINT);
        }
        for (int[] corner : new int[][] {{0, 0}, {14, 0}, {0, 14}, {14, 14}}) {
            MachineStyle.rivet(g, x + corner[0], y + corner[1]);
        }
    }

    private static MachineLayout.Flow flow(TecLayout.Flow flow) {
        return switch (flow) {
            case IN -> MachineLayout.Flow.IN;
            case OUT -> MachineLayout.Flow.OUT;
            case NONE -> MachineLayout.Flow.NONE;
        };
    }

    /**
     * Nookworks' Baler, with the add-on: beside its wire, whether a Ropeway Station stands beside it (amber where none
     * does: nothing for it to do) and what powers it - a cable, the station, both, or nothing yet (its extra figure,
     * packing.BalerBlockEntity#guiExtra).
     */
    private void balerLines(GuiGraphicsExtractor g) {
        int x = TecLayout.INPUT_X + 24;
        int room = TecLayout.WIDTH - 8 - x;
        net.minecraft.world.level.Level level = net.minecraft.client.Minecraft.getInstance().level;
        boolean station = level != null && this.menu.pos() != null
                && dev.nooktech.packing.BalerBlockEntity.stationBeside(level, this.menu.pos()) != null;
        MachineStyle.fitText(g, this.font, Component.translatable(station ? "gui.nooktech.baler.station" : "gui.nooktech.baler.no_station"),
                x, 31, room, station ? MachineStyle.DIM : TecText.WARN, false);
        MachineStyle.fitText(g, this.font, Component.translatable(dev.nooktech.packing.BalerBlockEntity.sourceKey(this.menu.extra())),
                x, 45, room, MachineStyle.DIM, false);
    }

    /** A 3x3 grid's name, centred over it at {@code x} (its first slot's), in the line above its frames. */
    private void gridLabel(GuiGraphicsExtractor g, Component label, int x) {
        int room = 3 * 18 - 2;
        int width = Math.min(room, this.font.width(label));
        MachineStyle.fitText(g, this.font, label, x - 1 + (3 * 18 - width) / 2, TecLayout.ROPEWAY_GRID_Y - 10, room, MachineStyle.DIM, false);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        super.extractLabels(g, xm, ym);
        if (this.slider != null) {
            this.slider.setTooltip(this.sliderTooltip.at(this.slider.shown()));
        }
        if (this.layout() == TecLayout.ROPEWAY_STATION) {
            // over its two grids, what each holds: the cargo to send, what came in (0.3.0's check: two grids, unnamed)
            this.gridLabel(g, Component.translatable("gui.nooktech.ropeway_station.send"), TecLayout.INPUT_X);
            this.gridLabel(g, Component.translatable("gui.nooktech.ropeway_station.received"), TecLayout.ROPEWAY_RECEIVED_X);
        }
        if (this.layout() == TecLayout.ENCHANTER && this.menu.level() > 0 && this.workShown()) {
            // the level its next job works at over its arrow, green as an enchanting table's choice shows it
            Component level = Component.literal(String.valueOf(this.menu.level()));
            g.text(this.font, level, this.layout().gaugeX() + (MachineStyle.ARROW_W - this.font.width(level)) / 2, this.layout().gaugeY() - LEVEL_H,
                    MachineStyle.EXPERIENCE_LIT, true);
        }
        if (this.layout() == TecLayout.BALER) {
            this.balerLines(g);
        }
        if (this.layout().gauge() == TecLayout.Gauge.CHARGE) {
            // under the bar, in the room left of its faces: its charge, in full while it fits and past that (a billion
            // and more) in short, the full figures on hover; then what came in and what went out last tick, a line each -
            // the battery sends what it gave out as its extra figure, so a full one passing power on shows both
            int gx = this.layout().gaugeX();
            int room = BatteryFaceMap.room(gx);
            Component charge = Component.translatable("gui.nooktech.battery.charge", number(this.menu.energy()), number(this.menu.energyCapacity()));
            if (this.font.width(charge) > room) {
                charge = Component.translatable("gui.nooktech.battery.charge", shortNumber(this.menu.energy()), shortNumber(this.menu.energyCapacity()));
            }
            int out = this.menu.extra();
            int in = this.menu.energyRate() + out;
            MachineStyle.fitText(g, this.font, charge, gx, this.layout().gaugeY() + CHARGE_LINE, room, MachineStyle.TEXT, false);
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.battery.in", number(in)), gx, this.layout().gaugeY() + IN_LINE,
                    room, MachineStyle.DIM, false);
            MachineStyle.fitText(g, this.font, Component.translatable("gui.nooktech.battery.out", number(out)), gx, this.layout().gaugeY() + OUT_LINE,
                    room, MachineStyle.DIM, false);
        }
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (!this.workShown()) {
            return; // the bay's gauges are hidden under a page of the screen's own: so are their tooltips (a "0%" over a list)
        }
        TecLayout layout = this.layout();
        String k = "gui.nookworks.machine.";
        if (layout.gauge() == TecLayout.Gauge.CHARGE) {
            if (this.isHovering(layout.gaugeX(), layout.gaugeY(), BatteryFaceMap.room(layout.gaugeX()), CHARGE_LINE + 10, mouseX, mouseY)) {
                lines.add(Component.translatable("gui.nooktech.battery.charge", number(this.menu.energy()), number(this.menu.energyCapacity())));
                Component until = TecText.chargeTime(this.menu.energy(), this.menu.energyCapacity(), this.menu.energyRate());
                if (until != null) {
                    lines.add(until.copy().withStyle(ChatFormatting.GRAY));
                }
                return;
            }
            BlockState battery = this.battery();
            BlockState upper = this.upperHalf(battery);
            BatteryFaceMap.Cell cell = BatteryFaceCells.at(mouseX - this.leftPos, mouseY - this.topPos, upper != null);
            if (cell != null && battery.getBlock() instanceof BatteryBlock) {
                BatteryFaceCells.tooltip(lines, BatteryFaceCells.halfOf(cell, battery, upper), cell);
                return;
            }
        }
        if (this.menu.energyCapacity() > 0 && layout.gauge() != TecLayout.Gauge.CHARGE
                && this.isHovering(ENERGY_X, ICON_Y, 10, GAUGE_Y + this.gaugeH() - ICON_Y, mouseX, mouseY)) {
            lines.add(Component.translatable(k + "energy", number(this.menu.energy()), number(this.menu.energyCapacity())));
            int rate = this.perTick();
            if (rate < 0 || layout.generates()) {
                lines.add(Component.translatable(k + "makes", number(Math.abs(rate))).withStyle(ChatFormatting.GRAY));
            } else if (rate > 0) {
                lines.add(Component.translatable(k + "uses", number(rate)).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable(k + "lasts", number(this.menu.energy() / rate / 20)).withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        if (layout.hasView() && this.isHovering(layout.viewX(), layout.gaugeY(), 16, 16, mouseX, mouseY)) {
            lines.addAll(this.seen().lines());
            return;
        }
        boolean level = layout == TecLayout.ENCHANTER && this.menu.level() > 0;
        int over = level ? LEVEL_H : 0;
        if (layout.gauge() == TecLayout.Gauge.ARROW
                && this.isHovering(layout.gaugeX(), layout.gaugeY() - over, MachineStyle.ARROW_W, MachineStyle.ARROW_H + over, mouseX, mouseY)) {
            if (layout == TecLayout.DESULFURIZER) {
                // no progress of its own: a dust comes, or not, as each coal is lit under it
                lines.add(Component.translatable("gui.nooktech.desulfurizer.chance", DesulfurizerBlockEntity.COAL_PER_DUST));
                return;
            }
            if (layout == TecLayout.BLOCK_PLACER) {
                // no job to be part way through: how fast it sets blocks at most (a second's twenty ticks) and what each
                // takes (its energy figure, the server's setting on it)
                lines.add(Component.translatable("gui.nooktech.block_placer.pace", 20 / BlockPlacerBlockEntity.INTERVAL,
                        number(this.menu.energyRate())));
                return;
            }
            lines.add(Component.translatable(k + "progress", TecText.percent(this.menu.progress(), Math.max(1, this.menu.progressMax()))));
            if (layout == TecLayout.CENTRIFUGE) {
                // the Velarium Dust built up in it toward the next whole one (its extra figure, in eighteenths)
                lines.add(Component.translatable("gui.nooktech.centrifuge.velarium", this.menu.extra(),
                        dev.nooktech.centrifuge.Spin.VELARIUM_WHOLE).withStyle(ChatFormatting.GRAY));
            }
            if (layout == TecLayout.FISHING_MACHINE && this.menu.status() != TecStatus.NO_WATER) {
                // whether its line goes into open water, the only water treasure comes out of (its extra figure) - only
                // with water to cast into, as its Jade line: with none, its status says what water it wants
                lines.add(this.menu.extra() != 0 ? Component.translatable("gui.nooktech.fishing.open_water").withColor(TecText.GOOD)
                        : Component.translatable("gui.nooktech.fishing.not_open_water").withColor(TecText.QUIET));
            }
            if (level) {
                // the Enchanter's next job: the level it works at, and what it takes
                lines.add(Component.translatable("gui.nooktech.enchanter.level", this.menu.level())
                        .withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("gui.nooktech.enchanter.cost", EnchanterBlockEntity.LAPIS_COST, number(this.menu.extra()))
                        .withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        for (int i = 0; i < layout.shownTanks().size(); i++) {
            TecLayout.TankSpot spot = layout.shownTanks().get(i);
            if (this.isHovering(spot.x(), ICON_Y, TANK_W, GAUGE_Y + this.gaugeH() - ICON_Y, mouseX, mouseY)) {
                lines.add(Component.translatable(k + "tank", Component.translatable(this.menu.tankKind(i).translationKey()),
                        number(this.menu.tankAmount(i)), number(this.menu.tankCapacity(i))));
                if (spot.flow() != TecLayout.Flow.NONE) {
                    lines.add(Component.translatable(k + "flow." + spot.flow().name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY));
                }
                // what the Liquid tab does with it (TecTanks): a tank flowing in fills and empties buckets and bottles, in
                // Nookworks' own words as on its gauges; one flowing out only fills them
                if (spot.flow() != TecLayout.Flow.NONE) {
                    lines.add(Component.translatable(spot.flow() == TecLayout.Flow.IN ? k + "pour" : "gui.nooktech.tank.draw_out")
                            .withStyle(ChatFormatting.GRAY));
                }
                // where it comes from or goes, as Nookworks' screens say it: only where there is a line for it
                String hint = "gui.nooktech.hint." + layout.name() + "." + i;
                if (Language.getInstance().has(hint)) {
                    lines.add(Component.translatable(hint).withStyle(ChatFormatting.GRAY));
                }
                // the Tar Still's cut held back from a tank or pipe it would share with its sides or its tar inlet, in
                // amber, as its extra figure says (TarStillBlockEntity#heldBackKey) - why nothing comes out there
                String held = layout == TecLayout.TAR_STILL ? dev.nooktech.tar.TarStillBlockEntity.heldBackKey(i, this.menu.extra()) : null;
                if (held != null) {
                    lines.add(Component.translatable(held).withColor(TecText.WARN));
                }
                return;
            }
        }
        if (layout.belowX() >= 0 && this.isHovering(layout.belowX() - 4, layout.belowY() - 2, 15, 9, mouseX, mouseY)) {
            lines.add(Component.translatable(layout.keepsResults() ? "gui.nooktech.below" : k + "below"));
        }
    }

    static Component number(long n) {
        return TecText.number(n);
    }

    /** {@code n} in three figures and an SI prefix (TecText#shortNumber). */
    static Component shortNumber(long n) {
        return TecText.shortNumber(n);
    }

    /** For the hint on an empty electrode slot elsewhere: the iron one. */
    static ItemStack ironElectrode() {
        return new ItemStack(TecItems.IRON_ELECTRODE.get());
    }
}
