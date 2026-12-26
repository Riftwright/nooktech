package dev.nooktech.machine;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.automation.BlockPlacerBlockEntity;

/**
 * Where everything sits on one of the add-on's machine screens, as Nookworks' MachineLayout does for its own: the
 * energy gauge down the left, the work's gauge, the slots, the tanks on the right. One screen size for all, Nookworks'
 * (176 x 186, the bay from y 16 to 76, the status under it), but for those with no inventory to show, which end under
 * their status ({@link #hasInventory}). Its {@code name} keys its texts: a tank's hint is
 * {@code gui.nooktech.hint.<name>.<tank>}, a status of its own {@code gui.nooktech.status.<name>.<status>.detail}. Slot
 * {@code i} of the screen is slot {@code i} of the machine's container, so the spots are listed in the machine's order.
 * A part fitted to make it work faster or do more - a speed gear, the Dye Works' copper catalyst - goes in the screen's
 * Add-on tab ({@link Spot#addon}, placed by Nookworks' MenuTabs, as the add-on's parts on Nookworks' machines are), not in
 * the bay; a heat machine's {@code powerSetting} is a slider in its Settings tab, beside the redstone mode (the user's
 * design of 2026-11-08: Settings, Liquid and Add-on tabs on every machine screen's right edge). What it works with
 * stays in the bay: the Electric Sifter's mesh, the Fishing Machine's rod, the Arc Furnace's electrode it wears away,
 * the Quarry's books. A machine with more slots than the bay holds has it {@code extra} pixels deeper (the Auto Crafter's row of stock),
 * the status and the inventory that much lower; its power gauge and tanks run down to the deeper bay's foot, unless
 * something stands under them ({@link #gaugeBottom}). Every arrow keeps at least seven pixels clear of the slot frames
 * either side of it, as Nookworks' layouts do (the Auto Crafter's too, since its gear went into the Add-on tab and left
 * its results the room).
 * <p>
 * A machine that hands its results down (into the container below, or out of it with none there) has Nookworks' mark
 * for it under them ({@code belowX}, {@code belowY}: four pixels in from a lone result's left edge or centred under a
 * pair, three pixels under the lowest one's frame); -1 for none - one that hands nothing down, or whose results have
 * no room under them (the Electric Sifter's and the Block Breaker's grids of nine fill the bay to its foot, as the
 * Enchantment Extractor's row does; the Fishing Machine's bay is deeper by the mark's room).
 */
public record TecLayout(String name, Gauge gauge, int gaugeX, int gaugeY, int belowX, int belowY, List<Spot> spots, List<TankSpot> tanks,
        boolean generates, boolean powerSetting, int extra) {
    public static final int WIDTH = 176;
    public static final int HEIGHT = 186;
    /** The least height the game lays a screen out for (its window of 854 x 480 at scale 2): no screen is taller. */
    public static final int LEAST_WINDOW = 240;
    public static final int INVENTORY_Y = 104;
    public static final int BAY_TOP = 16;
    public static final int BAY_BOTTOM = 76;
    public static final int STATUS_Y = 79;
    /** Where the power gauge and the tanks begin, under their icons (TecMachineScreen). */
    public static final int GAUGE_TOP = BAY_TOP + 13;
    /** The column of a screen's right-hand tank, by the bay's right wall, where Nookworks' machines have theirs. */
    public static final int TANK_X = 152;
    /** The column of the inputs at a screen's left, beside the power gauge, where Nookworks' machines have theirs. */
    public static final int INPUT_X = 30;
    /** An arrow's width (Nookworks' MachineStyle#ARROW_W), for where a window stands beside it. */
    private static final int ARROW_W = 24;
    /** The pixels every arrow keeps clear of the frames either side of it; a slot's frame runs a pixel round its sixteen. */
    private static final int ARROW_CLEAR = 7;

    /** What shows the machine's work. */
    public enum Gauge {
        NONE, ARROW, FLAME, CHARGE
    }

    /** Which way a tank's contents move. */
    public enum Flow {
        IN, OUT, NONE
    }

    /**
     * A slot: {@code output} only taken from; a {@code fitting} holds one part (a gear, a mesh, a rod) in a brass frame;
     * {@code single} holds one thing at a time, as a brewing stand's bottle place does; an {@code addon} fitting stands in
     * the screen's Add-on tab, where MenuTabs places it (its x and y are not used), shown and clicked only while the tab
     * is open.
     */
    public record Spot(int x, int y, boolean output, boolean fitting, boolean single, boolean addon) {
        public Spot(int x, int y, boolean output, boolean fitting, boolean single) {
            this(x, y, output, fitting, single, false);
        }
    }

    public record TankSpot(int x, Flow flow) {}

    /** A layout whose bay is the usual depth. */
    public TecLayout(String name, Gauge gauge, int gaugeX, int gaugeY, int belowX, int belowY, List<Spot> spots, List<TankSpot> tanks,
            boolean generates, boolean powerSetting) {
        this(name, gauge, gaugeX, gaugeY, belowX, belowY, spots, tanks, generates, powerSetting, 0);
    }

    // The Electric Sifter: its input, the mesh fitted under it, the nine results, as Nookworks' Sifter lays them out; the
    // speed gear in the Add-on tab.
    public static final TecLayout ELECTRIC_SIFTER = new TecLayout("electric_sifter", Gauge.ARROW, 54, 36, -1, -1,
            concat(List.of(in(30, 27), fitting(30, 49)), grid(86, 20, 3, 3, true), List.of(part())), List.of(), false, false);
    // The Fishing Machine: its rod, the nine catches; the experience they gave. No gear: fish bite no sooner for one
    // (DECISIONS: gears only where gears make sense). Its bay five pixels deeper than the usual, for the mark under its
    // catches (the user, 2026-12-22: its nine places stood empty, the fish lay on the machine, and nothing on its screen
    // said they are handed down).
    public static final TecLayout FISHING_MACHINE = new TecLayout("fishing_machine", Gauge.ARROW, 54, 36, 108, 76,
            concat(List.of(fitting(30, 36)), grid(86, 20, 3, 3, true)), List.of(tank(TANK_X, Flow.OUT)), false, false, 5);
    // The Auto Brewer (the user's mock-up, 2026-10-26): its three bottles (slots 0-2), one each, at the right; the column
    // of four ingredient places (3-6) at the left, listed from the bottom up as they are used (the user, 2026-10-28), each
    // numbered beside it and closed by a click (AutoBrewerScreen); the arrow between, seven pixels before the bottles;
    // finished bottles into the container below; its water tank, for empty glass bottles, at the right. A heat machine:
    // the power slider, no gear. The column makes the bay a slot deeper.
    public static final TecLayout AUTO_BREWER = new TecLayout("auto_brewer", Gauge.ARROW, 62, 47, 116, 67,
            List.of(one(94, 47), one(112, 47), one(130, 47), in(30, 74), in(30, 56), in(30, 38), in(30, 20)), List.of(tank(TANK_X, Flow.IN)),
            false, true, 18);
    // The Enchanter: the item, the lapis under it, the arrow, the result (into the container below); its liquid
    // experience. No gear: nothing in it turns.
    public static final TecLayout ENCHANTER = new TecLayout("enchanter", Gauge.ARROW, 54, 36, 90, 56,
            List.of(in(30, 27), in(30, 49), out(86, 36)), List.of(tank(TANK_X, Flow.IN)), false, false);
    // The Enchantment Extractor: the enchanted item at the top left, beside it the list of its enchantments to choose from
    // (EnchantmentExtractorScreen, over the bay's upper part); along the foot of a deeper bay the plain books, the arrow and
    // its two results, the book and the item (into the container below); its liquid experience. Its item and books in the
    // inputs' column, as every screen's. No mark under the results: the bay's floor is two pixels under their frames, no
    // room for one. No gear: nothing in it turns.
    public static final TecLayout ENCHANTMENT_EXTRACTOR = new TecLayout("enchantment_extractor", Gauge.ARROW, 54, 75, -1, -1,
            List.of(in(INPUT_X, 22), in(INPUT_X, 74), out(86, 74), out(104, 74)), List.of(tank(TANK_X, Flow.IN)), false, false, 18);
    // The Wire Drawer: the ingot, the arrow, the wire it draws (into the container below), as Nookworks' Crusher lays out its
    // own; the speed gear in the Add-on tab.
    public static final TecLayout WIRE_DRAWER = new TecLayout("wire_drawer", Gauge.ARROW, 72, 36, 108, 56,
            List.of(in(48, 36), out(104, 36), part()), List.of(), false, false);
    // The Pumpkin Carver: the pumpkin, the arrow, the Carved Pumpkin over its seeds (into the container below), as the
    // Converter lays out its steel over its slag; the speed gear in the Add-on tab.
    public static final TecLayout PUMPKIN_CARVER = new TecLayout("pumpkin_carver", Gauge.ARROW, 72, 36, 108, 65,
            List.of(in(48, 36), out(104, 27), out(104, 45), part()), List.of(), false, false);
    // The Centrifuge: what it spins in the inputs' column, level with the arrow, its two results (into the container
    // below) - as the Arc Furnace lays out its scrap and results, the speed gear that stood under its input now in the
    // Add-on tab; its vegetable oil out at the right edge.
    public static final TecLayout CENTRIFUGE = new TecLayout("centrifuge", Gauge.ARROW, 54, 36, 90, 65,
            List.of(in(30, 36), part(), out(86, 27), out(86, 45)), List.of(tank(TANK_X, Flow.OUT)), false, false);
    // The Ropeway Station: its nine cargo slots to send at the left, where inputs stand, and the nine it received at the
    // right (handed down into the container below, taken by a hopper there), each grid named over it in a bay made that
    // much deeper (client/TecMachineScreen); no arrow - its work is out on the line.
    public static final int ROPEWAY_GRID_Y = 20 + 10;
    public static final int ROPEWAY_RECEIVED_X = 98;
    public static final TecLayout ROPEWAY_STATION = new TecLayout("ropeway_station", Gauge.NONE, 0, 0, -1, -1,
            concat(grid(INPUT_X, ROPEWAY_GRID_Y, 3, 3, false), grid(ROPEWAY_RECEIVED_X, ROPEWAY_GRID_Y, 3, 3, true)), List.of(), false, false, 10);
    // The Auto Crafter: its nine stock slots in a row under the bay, on the panel's steel as the inventory's rows are (nine
    // across fill the bay wall to wall), each the stock of the pattern's cell of its number, in the order the cells are read (the pattern itself, ghosts in the menu's own slots, stands 3x3
    // at the left: AutoCrafterMenu); the arrow from the pattern to its four result slots, 2x2 as Nookworks' Distiller's
    // (what it makes and what a recipe leaves side by side, into the container below) - the first before the speed gear,
    // the other three after it (AutoCrafterBlockEntity.RESULTS); the gear in the Add-on tab.
    // Its arrow and results stand seven pixels clear of each other and of the pattern, as every machine's: the gear's
    // fitting that stood right of the results is in the Add-on tab, which left them the room.
    public static final TecLayout AUTO_CRAFTER = new TecLayout("auto_crafter", Gauge.ARROW, 85, 37, 131, 66,
            concat(grid(8, BAY_BOTTOM + 5, 9, 1, false), List.of(out(117, 28), part(), out(135, 28), out(117, 46), out(135, 46))),
            List.of(), false, false, 24);
    // Nookworks' Baler, with the add-on: its Iron Wire in the inputs' column, beside the power gauge; what is beside it
    // and what powers it in the bay beside the wire (client/TecMachineScreen); no arrow - its work is the station's
    // loading. No gear: nothing in it to speed up.
    public static final TecLayout BALER = new TecLayout("baler", Gauge.NONE, 0, 0, -1, -1, List.of(in(INPUT_X, 36)), List.of(), false, false);
    // The Chunk Loader: its chunk map, 11 x 11 cells of seven pixels, fills a deeper bay beside its power, its figures at
    // the right (ChunkLoaderScreen). It takes no part (a speed gear set its reach until 2026-12-26).
    public static final TecLayout CHUNK_LOADER = new TecLayout("chunk_loader", Gauge.NONE, 0, 0, -1, -1, List.of(), List.of(),
            false, false, 24);
    // The Quarry: its chunk map as the Chunk Loader's (QuarryScreen), and at the right how its drops are worked out over its
    // discard filter's six ghosts (QuarryMenu, the menu's own slots); the unit that sets its drops and its speed gear in
    // the Add-on tab (enchanted books in the bay until 2026-12-20). Its bay is deep enough that the filter's
    // foot, the map's and the power gauge's end on one line, two pixels over the bay's floor as every slot's.
    public static final TecLayout QUARRY = new TecLayout("quarry", Gauge.NONE, 0, 0, -1, -1,
            List.of(part(), part()), List.of(), false, false, 20);
    // The Large Quarry (a prototype): its 65 x 65 chunk map beside its power (LargeQuarryScreen), how its drops are set
    // written under the map (its settings tab sets them), its discard filter's six ghosts two by three at the
    // right (LargeQuarryMenu). Its bay no deeper than leaves the screen whole in the smallest window (240 high).
    public static final TecLayout LARGE_QUARRY = new TecLayout("large_quarry", Gauge.NONE, 0, 0, -1, -1,
            List.of(), List.of(), false, false, 54);
    // The Block Breaker: the block in front of it, shown in a window where an input would stand (TecMachineScreen), the
    // arrow of its breaking, what it broke in nine result slots (into the container below, as the Fishing Machine lays out
    // its catch). Nothing goes in: it digs for power alone, as the Quarry.
    public static final TecLayout BLOCK_BREAKER = new TecLayout("block_breaker", Gauge.ARROW, 54, 36, -1, -1, grid(86, 20, 3, 3, true),
            List.of(), false, false);
    // The Block Placer, the Block Breaker's mirror: nine slots of blocks to set down, as a dispenser's, where inputs stand;
    // the arrow of its setting one down, filling with each block's stroke (TecMachineScreen); the space in front of it
    // shown in a window where a result would stand, the block it set there or one in its way, bare glass while there is
    // room. The slot it sets from next framed in brass (its guiExtra).
    public static final TecLayout BLOCK_PLACER = new TecLayout("block_placer", Gauge.ARROW, 90, 36, -1, -1, grid(INPUT_X, 20, 3, 3, false),
            List.of(), false, false);
    // The Power Meter: no slots and no store shown; its readings across the bay and its comparator's scale under them
    // (PowerMeterScreen).
    public static final TecLayout POWER_METER = new TecLayout("power_meter", Gauge.NONE, 0, 0, -1, -1, List.of(), List.of(), false, false);
    // The Animal Feeder: nine slots of feed; no power.
    public static final TecLayout FEEDER = new TecLayout("feeder", Gauge.NONE, 0, 0, -1, -1, grid(62, 20, 3, 3, false), List.of(), false,
            false);
    // A battery: no slots; its charge across the bay, its figures under it, its faces beside them (BatteryFaceMap).
    public static final TecLayout BATTERY = new TecLayout("battery", Gauge.CHARGE, 30, 20, -1, -1, List.of(), List.of(), false, false);
    // The Coke Oven: the coal, the arrow, the coke and the sulfur its gas is scrubbed of (into the container below, or
    // with none there kept for a hopper at its bricks: BrickFurnaceBlockEntity); the coal tar it drives off. No power:
    // its gas heats it.
    public static final TecLayout COKE_OVEN = new TecLayout("coke_oven", Gauge.ARROW, 54, 36, 100, 56,
            List.of(in(30, 36), out(86, 36), out(104, 36)), List.of(tank(TANK_X, Flow.OUT)), false, false);
    // The Blast Furnace: its charge - iron, coke, flux - down the left, the arrow, the pig iron and the slag (handed down
    // as the Coke Oven's). No power.
    public static final TecLayout BLAST_FURNACE = new TecLayout("blast_furnace", Gauge.ARROW, 58, 38, 108, 58,
            List.of(in(30, 20), in(30, 38), in(30, 56), out(94, 38), out(112, 38)), List.of(), false, false);
    // The Sinter Machine: iron dust over limestone powder over the coke breeze that makes a third sinter, in a column as
    // the Blast Furnace's charge, the arrow, the sinter (into the container below) - in the Converter's and Wire Drawer's
    // columns, its result in line with theirs (it all stood in the bay's left half: r21 review, L-gui14-4). A heat machine:
    // the power slider. The breeze is the container's fourth slot, after the result, so it is listed last.
    public static final TecLayout SINTER_MACHINE = new TecLayout("sinter_machine", Gauge.ARROW, 72, 38, 108, 58,
            List.of(in(48, 20), in(48, 38), out(104, 38), in(48, 56)), List.of(), false, true);
    // The Lime Kiln: the limestone lump, the arrow, the quicklime (into the container below), in the Converter's columns.
    // A heat machine: the power slider. Its gas goes out by duct, not shown here.
    public static final TecLayout LIME_KILN = new TecLayout("lime_kiln", Gauge.ARROW, 72, 36, 108, 56,
            List.of(in(48, 36), out(104, 36)), List.of(), false, true);
    // The Converter: the pig iron, the arrow, the steel over the slag (into the container below); its blower's speed gear
    // in the Add-on tab.
    public static final TecLayout CONVERTER = new TecLayout("converter", Gauge.ARROW, 72, 36, 108, 65,
            List.of(in(48, 36), out(104, 27), out(104, 45), part()), List.of(), false, false);
    // The Arc Furnace: the scrap over its electrode's fitting, the arrow, the steel over the slag (into the container
    // below). A heat machine.
    public static final TecLayout ARC_FURNACE = new TecLayout("arc_furnace", Gauge.ARROW, 54, 36, 90, 65,
            List.of(in(30, 27), fitting(30, 49), out(86, 27), out(86, 45)), List.of(tank(TANK_X, Flow.OUT)), false, true);
    // The Desulfurizer: the Generator under it shown in a window where an input would stand (TecMachineScreen), the arrow,
    // the sulfur dust it scrubs out of the generator's smoke - laid out as the Wire Drawer's ingot, arrow and wire. No
    // progress of its own (a dust comes as a coal is lit), so its arrow stands empty. Its dust is puffed out of its flue,
    // not handed down: no mark under it.
    public static final TecLayout DESULFURIZER = new TecLayout("desulfurizer", Gauge.ARROW, 72, 36, -1, -1, List.of(out(104, 36)), List.of(),
            false, false);
    // The Tar Still, read left to right as every machine is: its coal tar in where inputs stand, the arrow, then its cuts
    // heaviest to lightest - the pitch (into the container below), its creosote oil, and its benzene out at the right
    // edge, the two tanks a gauge apart as Nookworks' are (17 pixels). A heat machine.
    public static final TecLayout TAR_STILL = new TecLayout("tar_still", Gauge.ARROW, 51, 36, 87, 56, List.of(out(83, 36)),
            List.of(tank(30, Flow.IN), tank(TANK_X - 17, Flow.OUT), tank(TANK_X, Flow.OUT)), false, true);
    // The Dye Works: its gunpowder, iron and methanol bottles down the inputs' column, each level with a row of colours
    // (its Block of Copper's catalyst, which stood under them, in the Add-on tab); its twelve colours in its turn's order (dye.Dye: the rainbow's, then brown), four across and
    // three down, each a switch over its own result slot (client/DyeWorksScreen) - the switch of the colour in work fills
    // as the dye is made, so it has no arrow, its four columns and the inputs' standing between the power gauge and its two
    // tanks with no room for one; its benzene and methanol in at the right, a gauge apart as the Tar Still's. A heat
    // machine: the power slider. The bay made deeper for the switches over each row, its results' mark under the last.
    public static final int DYE_X = 56;
    public static final int DYE_Y = 26;
    /** A row of the Dye Works' colours: its switch, five high, two pixels over its slot's frame, three under the row above. */
    public static final int DYE_ROW = 27;
    public static final TecLayout DYE_WORKS = new TecLayout("dye_works", Gauge.NONE, 0, 0, 88, DYE_Y + 2 * DYE_ROW + 20,
            concat(List.of(in(INPUT_X, DYE_Y), in(INPUT_X, DYE_Y + DYE_ROW), in(INPUT_X, DYE_Y + 2 * DYE_ROW), part()), dyeGrid()),
            List.of(tank(TANK_X - 17, Flow.IN), tank(TANK_X, Flow.IN)), false, true, 30);
    // The Woodcutter (client/WoodcutterScreen; the user's design, 2026-11-23): two tabs - what a log is cut to, what
    // planks are - over the well of the shapes that kind is cut into, seven across in three rows; under it a row of its
    // wood - any, or one chosen, the woods then beside the switch - as wide; at the foot its wood, the arrow and what it is
    // cut to (into the container below; the user chose the foot over the top). The speed gear in the Add-on tab. The bay as
    // deep as a 1280x720 window at the third GUI scale lets it (the screen no more than 240 high).
    public static final int WOODCUTTER_LIST_X = 30;
    public static final int WOODCUTTER_SETTINGS_Y = 17;
    public static final int WOODCUTTER_SHAPES_Y = 35;
    public static final int WOODCUTTER_WOODS_Y = 92;
    public static final int WOODCUTTER_IO_Y = 112;
    public static final int WOODCUTTER_COLUMNS = 7;
    public static final int WOODCUTTER_ROWS = 3;
    public static final TecLayout WOODCUTTER = new TecLayout("woodcutter", Gauge.ARROW, 82, WOODCUTTER_IO_Y, -1, -1,
            List.of(in(58, WOODCUTTER_IO_Y), out(114, WOODCUTTER_IO_Y), part()), List.of(), false, false, 54);
    // The Powered Smithing Table: its template, its piece and its material down the inputs' column, the arrow from the
    // piece to what it makes (into the container below); at the right of a deeper bay the armour stand that wears it
    // (client/PoweredSmithingScreen), which stands there on the Data Bank's page too. The speed gear in the Add-on tab.
    public static final TecLayout POWERED_SMITHING_TABLE = new TecLayout("powered_smithing_table", Gauge.ARROW, 56, 50, 94, 70,
            List.of(in(INPUT_X, 24), in(INPUT_X, 50), in(INPUT_X, 76), out(90, 50), part()), List.of(), false, false, 40);
    // The Powered Loom: its plain banner at the top of the inputs' column, under it its six dyes - a slot a layer, three
    // across and two down, in the order the layers are laid - and under those its banner pattern item's fitting; the
    // arrow from the dyes to the banner it weaves (into the container below). Its design is put together on a page of
    // its own (client/PoweredLoomScreen). The speed gear in the Add-on tab.
    public static final TecLayout POWERED_LOOM = new TecLayout("powered_loom", Gauge.ARROW, 92, 59, 130, 79,
            concat(List.of(in(INPUT_X, 24)), grid(INPUT_X, 50, 3, 2, false), List.of(fitting(INPUT_X, 92), out(126, 59), part())),
            List.of(), false, false, 40);
    // The Tape Deck: its one disc's place at the right, level with its keys; the rest of its screen is the player's -
    // a readout, its keys, its list (client/TapeDeckScreen). No arrow: what it does is heard. No gear: a tape has one speed.
    // Nookworks' Water Pump, with the add-on (pump.WaterPumpMenu; the user, 2026-12-06): the source it draws from shown in
    // a window where an input would stand, as the Desulfurizer's Generator, in the Converter's columns; the arrow, a
    // bucket a job; its water out at the right edge; its speed gear in the Add-on tab. Not one of TecMachineMenu's
    // layouts: its menu is a type of its own, its machine Nookworks'.
    public static final TecLayout WATER_PUMP = new TecLayout("water_pump", Gauge.ARROW, 72, 36, -1, -1, List.of(part()),
            List.of(tank(TANK_X, Flow.OUT)), false, false);
    public static final TecLayout TAPE_DECK = new TecLayout("tape_deck", Gauge.NONE, 0, 0, -1, -1, List.of(one(150, 50)), List.of(), false, false, 40);

    public int slotCount() {
        return this.spots.size();
    }

    /**
     * Whether its screen shows how far a job is along, so its status says it in percent (TecStatus#line): on its arrow,
     * or the Dye Works' on the switch of the colour in work.
     */
    public boolean showsProgress() {
        return this.gauge == Gauge.ARROW || this == DYE_WORKS;
    }

    /** Where its bay ends: the usual, or deeper by {@link #extra}. */
    public int bayBottom() {
        return BAY_BOTTOM + this.extra;
    }

    public int statusY() {
        return STATUS_Y + this.extra;
    }

    /**
     * Where its power gauge and tanks end: three pixels above the bay's foot, as on every machine - in a deeper bay the
     * deeper foot, so they do not stop short over an empty corner; the usual one where something stands under them (the
     * Auto Crafter's stock row). Brought up to a whole number of the gauge's cells (Nookworks'
     * MachineStyle#energy stacks them four pixels apart from the foot), so the top cell sits under the frame as on the
     * usual bay: a deeper bay's eighteen pixels left a hollow band over it.
     */
    public int gaugeBottom() {
        int bottom = (this == AUTO_CRAFTER ? BAY_BOTTOM : this.bayBottom()) - 3;
        return bottom - (bottom - GAUGE_TOP - 4) % 4;
    }

    /** The power gauge's and the tanks' height. */
    public int gaugeHeight() {
        return this.gaugeBottom() - GAUGE_TOP;
    }

    /** Where the player's inventory begins, or -1 for a screen without one ({@link #hasInventory}). */
    public int inventoryY() {
        return this.hasInventory() ? INVENTORY_Y + this.extra : -1;
    }

    /**
     * Whether its screen shows the player's inventory: not a battery's or the Power Meter's, which have no slots to move
     * anything into - their screens end under the status display, as a Long Hopper outlet's does.
     */
    public boolean hasInventory() {
        return this != BATTERY && this != POWER_METER;
    }

    /**
     * Whether its screen shows what it works on without holding it, in a window beside its arrow (TecMachineScreen):
     * the Block Breaker the block in front of it, the Desulfurizer the Generator under it, the Block Placer the space in
     * front of it, the Water Pump the water source under it.
     */
    public boolean hasView() {
        return this == BLOCK_BREAKER || this == DESULFURIZER || this == BLOCK_PLACER || this == WATER_PUMP;
    }

    /**
     * The window's left edge, as a slot's item, its frame kept clear of the arrow as a slot's is: before the arrow, where
     * an input would stand, for what a machine works from; after it, where a result would, for where the Block Placer
     * sets its blocks down.
     */
    public int viewX() {
        return this == BLOCK_PLACER ? this.gaugeX + ARROW_W + ARROW_CLEAR + 1 : this.gaugeX - ARROW_CLEAR - 16 - 1;
    }

    /**
     * The line its screen shows in place of its machine's status when nothing is where its window looks, or null to
     * show the status: the Desulfurizer, idle with no Generator under it, says the Generator is missing (its machine
     * only knows it scrubbed nothing; amber, as a missing thing is). The Block Breaker's own status says it already.
     */
    public @Nullable String missingLine(TecStatus status, boolean there) {
        return this == DESULFURIZER && status == TecStatus.IDLE && !there ? "gui.nooktech.desulfurizer.no_generator" : null;
    }

    /**
     * The words its machine says idle in, on its screen and in Jade (TecStatus#line), where Nookworks' ("nothing to work
     * on") would send a player looking for an input it does not have; null for those. The Desulfurizer takes nothing in:
     * it waits on its Generator's coal smoke, a dust coming of one coal in so many (its block entity's COAL_PER_DUST),
     * so it stands idle nearly all the time it works. Its detail is its layout's
     * ({@code gui.nooktech.status.desulfurizer.idle.detail}); with no Generator under it, its screen says so in its place
     * ({@link #missingLine}).
     */
    public @Nullable String idleKey() {
        // the Ropeway Station idle: its gondola waits at its wheel - nothing is missing (0.3.0's check: it said "nothing to
        // work on", as a machine short of an input)
        // the Baler idle: ready, its station's next cargo will be baled - nothing is missing
        return this == DESULFURIZER ? "gui.nooktech.status.desulfurizer.idle"
                : this == ROPEWAY_STATION ? "gui.nooktech.status.ropeway_station.idle"
                : this == BALER ? "gui.nooktech.status.baler.idle"
                // the Tape Deck idle: stopped - nothing is missing
                : this == TAPE_DECK ? "gui.nooktech.status.tape_deck.idle" : null;
    }

    /**
     * The words its machine says running in, on its screen and in Jade (TecStatus#line), where a job's percent would read
     * 0% all the while; null for those. The Desulfurizer has no job of its own: it runs while its Generator burns coal,
     * a dust coming of one coal in so many.
     */
    public @Nullable String runningKey() {
        // the Tape Deck plays: its song's place is on its own readout
        return this == DESULFURIZER ? "gui.nooktech.status.desulfurizer.running"
                : this == TAPE_DECK ? "gui.nooktech.status.tape_deck.running" : null;
    }

    /**
     * The power a tick its machine uses at work, from the energy figure its screen is sent ({@code rate}:
     * TecMachineInfo#guiEnergyRate), as its energy hover and its No-power line say it: that figure, but for the Block
     * Placer's, which is FE a block (what it must hold to set one, its arrow's "20 FE a block"), one set at most every
     * BlockPlacerBlockEntity#INTERVAL ticks - read as a tick's, it said 20 FE/t beside five blocks a second and its store
     * lasting a quarter of the time. Rounded up, so a server's odd cost never reads as less than it draws.
     */
    public int perTick(int rate) {
        return this == BLOCK_PLACER ? Math.ceilDiv(rate, BlockPlacerBlockEntity.INTERVAL) : rate;
    }

    /**
     * Whether its results wait in their slots with no container below, for a hopper at its bricks (the brick furnaces:
     * BrickFurnaceBlockEntity), where every other machine drops them out: its mark under them says so.
     */
    public boolean keepsResults() {
        return this == COKE_OVEN || this == BLAST_FURNACE;
    }

    /**
     * The tank gauges its screen shows, and its Liquids tab works: its tanks, but none for a Coke Oven whose gas is flared
     * tar and all (CokeOvenBlockEntity#keepsTar) - an empty tar gauge there, drawn off at any brick, promised tar it never
     * makes (the self-check of 2026-11-28). On either side: a client goes by the server's parts.
     */
    public List<TankSpot> shownTanks() {
        return this == COKE_OVEN && !dev.nooktech.steel.CokeOvenBlockEntity.keepsTar() ? List.of() : this.tanks;
    }

    /** Its screen's height: down to the inventory's foot, or with none, the status display's and the panel's edge under it. */
    public int height() {
        return this.hasInventory() ? HEIGHT + this.extra : this.statusY() + 12 + 7;
    }

    private static Spot in(int x, int y) {
        return new Spot(x, y, false, false, false);
    }

    private static Spot one(int x, int y) {
        return new Spot(x, y, false, false, true);
    }

    private static Spot out(int x, int y) {
        return new Spot(x, y, true, false, false);
    }

    private static Spot fitting(int x, int y) {
        return new Spot(x, y, false, true, false);
    }

    /** A part fitted in the screen's Add-on tab (a speed gear, a catalyst): one, in a brass fitting, where the tab puts it. */
    private static Spot part() {
        return new Spot(0, 0, false, true, false, true);
    }

    /** Whether its screen has a Liquid tab: a tank on its screen, filled or drawn there by hand. */
    public boolean hasLiquids() {
        return !this.tanks.isEmpty();
    }

    /** Whether its screen has an Add-on tab: a part fitted there ({@link Spot#addon}). */
    public boolean hasAddons() {
        return this.spots.stream().anyMatch(Spot::addon);
    }

    private static TankSpot tank(int x, Flow flow) {
        return new TankSpot(x, flow);
    }

    /** The Dye Works' twelve result slots, a colour each, four to a row in its turn's order. */
    private static List<Spot> dyeGrid() {
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            spots.add(out(DYE_X + i % 4 * 18, DYE_Y + i / 4 * DYE_ROW));
        }
        return spots;
    }

    private static List<Spot> grid(int x, int y, int columns, int rows, boolean output) {
        List<Spot> spots = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                spots.add(new Spot(x + c * 18, y + r * 18, output, false, false));
            }
        }
        return spots;
    }

    @SafeVarargs
    private static List<Spot> concat(List<Spot>... parts) {
        List<Spot> all = new ArrayList<>();
        for (List<Spot> part : parts) {
            all.addAll(part);
        }
        return List.copyOf(all);
    }
}
