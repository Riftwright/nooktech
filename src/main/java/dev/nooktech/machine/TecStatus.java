package dev.nooktech.machine;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.nooktech.steel.BrickFurnaceBlockEntity;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;

/**
 * What one of the add-on's machines last found, for its status display and its Jade line. A state Nookworks' machines
 * have too is worded as theirs ({@link #same}: its key, so the two never read differently side by side, in any
 * language); the add-on's own are {@code gui.nooktech.status.*}, and those with more to say have a {@code .detail} line
 * the screen shows on hover. The tones are Nookworks': red only where the machine itself cannot work (no power, not
 * built), amber where something is missing or in the way, grey where it simply waits.
 * <p>
 * Synced to the screen by its ordinal, and never saved: new ones go at the end.
 */
public enum TecStatus {
    RUNNING(MachineStatus.Tone.GOOD, MachineStatus.RUNNING),
    IDLE(MachineStatus.Tone.QUIET, MachineStatus.IDLE),
    NO_POWER(MachineStatus.Tone.BAD, MachineStatus.NO_POWER),
    REDSTONE(MachineStatus.Tone.QUIET, MachineStatus.REDSTONE),
    OUTPUT_BLOCKED(MachineStatus.Tone.WARN, MachineStatus.OUTPUT_BLOCKED),
    NO_FUEL(MachineStatus.Tone.QUIET, MachineStatus.NO_FUEL),
    /** The Fishing Machine: no water where its line goes in. */
    NO_WATER(MachineStatus.Tone.WARN, null),
    /** A multiblock not built whole. */
    NOT_FORMED(MachineStatus.Tone.BAD, null),
    /** Its store is full and nothing takes from it. */
    FULL(MachineStatus.Tone.QUIET, null),
    CHARGING(MachineStatus.Tone.GOOD, null),
    DISCHARGING(MachineStatus.Tone.GOOD, null),
    HOLDING(MachineStatus.Tone.QUIET, null),
    /** Too little liquid experience for a job. */
    NO_EXPERIENCE(MachineStatus.Tone.WARN, null),
    /** No grown animals in reach ready to breed. */
    NO_ANIMALS(MachineStatus.Tone.QUIET, null),
    /** The Fishing Machine with no rod in it. */
    NO_ROD(MachineStatus.Tone.WARN, null),
    /** The Enchanter with an item in but fewer lapis than a job takes. */
    NO_LAPIS(MachineStatus.Tone.WARN, null),
    /** The Auto Brewer with bottles in and no ingredient. */
    NO_INGREDIENT(MachineStatus.Tone.QUIET, null),
    /** The Auto Brewer with an ingredient in and no bottles. */
    NO_BOTTLES(MachineStatus.Tone.QUIET, null),
    /** The Auto Brewer whose ingredient does nothing (more) to any bottle in it: done, or the wrong ingredient. */
    NOTHING_TO_BREW(MachineStatus.Tone.QUIET, null),
    /** The Animal Feeder: every kind round it ready to breed is already as many as it feeds. */
    CROWDED(MachineStatus.Tone.WARN, null),
    /** The Animal Feeder: animals ready to breed, and none of their food in it. */
    NO_FOOD(MachineStatus.Tone.WARN, null),
    /** The Auto Brewer: too little water in its tank to fill a bottle. */
    LOW_WATER(MachineStatus.Tone.WARN, MachineStatus.LOW_WATER),
    /** A battery with no charge in it. */
    EMPTY(MachineStatus.Tone.WARN, null),
    /**
     * The Fishing Machine: the water its line goes into is on land its owner may not change (another's claim, spawn
     * protection), as Nookworks' Planter says of land it may not plant.
     */
    WATER_PROTECTED(MachineStatus.Tone.WARN, null),
    /**
     * The Enchanter: the table's choice it works offers the item in it nothing at its level (another mod's
     * EnchantmentLevelSetEvent took the choice away, or the item has no enchantment the table gives).
     */
    NO_ENCHANTMENT(MachineStatus.Tone.WARN, null),
    /**
     * The Animal Feeder: the animals round it ready to breed are kept from its owner's hand (another's claim keeps them,
     * as a claim mod keeps them from a stranger's), as Nookworks' Planter says of land it may not plant.
     */
    ANIMALS_PROTECTED(MachineStatus.Tone.WARN, null),
    /**
     * A battery passing on as much as comes in: a full one between a generator and the machines it feeds, topped up as
     * fast as it is drawn on (its screen shows both ways).
     */
    PASSING(MachineStatus.Tone.GOOD, null),
    /** The Auto Crafter with nothing in its pattern. */
    NO_PATTERN(MachineStatus.Tone.QUIET, null),
    /** The Auto Crafter whose pattern no crafting recipe takes. */
    NO_RECIPE(MachineStatus.Tone.WARN, null),
    /**
     * The Auto Crafter with some of a set in stock and not the rest, as Nookworks' Compressor waits for its nine (it said
     * "idle, nothing in it"); its screen names what is missing. Said in Nookworks' words and amber, as its Retort short of
     * a reagent (the user, 2026-11-26: 「表示は揃えていいよ。足りません、でいいんじゃない？」), but told as idle
     * ({@link #told}).
     */
    MISSING_INGREDIENTS(MachineStatus.Tone.WARN, MachineStatus.NO_REAGENT),
    /**
     * The Auto Crafter with stock its pattern no longer takes in a cell the pattern uses (the pattern changed), and nothing
     * below to hand it to.
     */
    WRONG_STOCK(MachineStatus.Tone.WARN, null),
    /** The Chunk Loader keeping every chunk chosen; its line says the power they draw. */
    KEEPING(MachineStatus.Tone.GOOD, null),
    /** The Chunk Loader with no owner: set down by no player, it keeps nothing until one chooses a chunk on its screen. */
    NO_OWNER(MachineStatus.Tone.WARN, null),
    /** The Chunk Loader whose owner is away, on a server that keeps chunks only while their owners are on. */
    OWNER_AWAY(MachineStatus.Tone.QUIET, null),
    /** The Chunk Loader keeping fewer chunks than chosen (or none): its owner's loaders keep as many as the server allows. */
    OVER_CAP(MachineStatus.Tone.WARN, null),
    /** The Quarry digging; its line says the power it draws. */
    QUARRYING(MachineStatus.Tone.GOOD, null),
    /** The Quarry with no chunk chosen on its map. */
    NO_CHUNKS(MachineStatus.Tone.QUIET, null),
    /** The Quarry with chunks chosen, waiting for its owner to press Start. */
    READY(MachineStatus.Tone.QUIET, null),
    /** The Quarry whose chosen chunks are all cleared. */
    CLEARED(MachineStatus.Tone.QUIET, null),
    /** The Quarry with no container below or beside it to hand what it digs to: it keeps a little, then waits. */
    NO_OUTPUT(MachineStatus.Tone.WARN, null),
    /** The Quarry whose chunks left are all ones its owner may not break blocks in (another's claim). */
    CLAIMED(MachineStatus.Tone.WARN, null),
    /** The Enchantment Extractor with an enchanted item in and no enchantment chosen on its screen. */
    NO_CHOICE(MachineStatus.Tone.QUIET, null),
    /** The Enchantment Extractor with an enchantment to take off and no plain book to take it onto. */
    NO_BOOK(MachineStatus.Tone.WARN, null),
    /** The Block Breaker with nothing in front of it but air or a liquid. */
    NOTHING_TO_BREAK(MachineStatus.Tone.QUIET, null),
    /** The Block Breaker before a block no tool breaks (bedrock, a barrier). */
    CANNOT_BREAK(MachineStatus.Tone.WARN, null),
    /**
     * The Block Breaker or Block Placer whose front is in a place its owner may not change (another's claim, spawn
     * protection), as Nookworks' Planter says of land it may not plant.
     */
    FRONT_PROTECTED(MachineStatus.Tone.WARN, null),
    /** The Block Breaker or Block Placer set to work on a redstone pulse, waiting for the next. */
    WAITING_PULSE(MachineStatus.Tone.QUIET, null),
    /** The Block Placer with nothing in it to set down. */
    NOTHING_TO_PLACE(MachineStatus.Tone.QUIET, null),
    /** The Block Placer whose front is taken by a block that is not to be replaced. */
    FRONT_TAKEN(MachineStatus.Tone.QUIET, null),
    /** The Block Placer whose blocks cannot stand in front of it (a sapling before stone, a torch in the air). */
    CANNOT_PLACE(MachineStatus.Tone.WARN, null),
    /** The Power Meter with no power coming in. */
    NO_FLOW(MachineStatus.Tone.QUIET, null),
    /** The Power Meter with power come in and nothing at its out side taking it. */
    NO_RECEIVER(MachineStatus.Tone.WARN, null),
    /**
     * A machine whose tank of what it makes is full and nothing draws on it (the Coke Oven's tar, the Tar Still's creosote):
     * worded and coloured as Nookworks' own since its 1.4 made that amber too, so a Stirring Tank full beside a Coke Oven
     * full reads alike (r21 review, D02-5); the add-on's detail says how to draw it off.
     */
    TANK_FULL(MachineStatus.Tone.WARN, MachineStatus.TANK_FULL),
    /** The Blast Furnace charged with ore and no limestone lump for its flux. */
    NO_FLUX(MachineStatus.Tone.WARN, null),
    /** The Arc Furnace with scrap in and no graphite electrode to strike its arc. */
    NO_ELECTRODE(MachineStatus.Tone.WARN, null),
    /** A Ropeway Station with no cable strung from it. */
    NO_LINE(MachineStatus.Tone.WARN, null),
    /** A Ropeway Station whose cable does not reach another station (yet, or a node on the way is gone). */
    LINE_UNFINISHED(MachineStatus.Tone.WARN, null),
    /** A Ropeway Station on a finished line with no gondola at its wheel, nor any of its line's running. */
    NO_GONDOLA(MachineStatus.Tone.QUIET, null),
    /** A Ropeway Station loading the gondola at its wheel, which waits to be full or for its time. */
    LOADING(MachineStatus.Tone.GOOD, null),
    /** The Enchanter set to the Data Bank's choice, with no bank beside it with power that has learnt it at that level. */
    NO_BANK(MachineStatus.Tone.WARN, null),
    /** The Enchanter's item cannot take the Data Bank's choice: not one it goes on, already as high, or a clash. */
    CANNOT_TAKE(MachineStatus.Tone.WARN, null),
    /** The Block Placer whose front a Nookworks drive belt runs through: nothing is set down in a belt's way. */
    BELT_IN_WAY(MachineStatus.Tone.WARN, null),
    /** The Block Breaker before a Storage Barrel too full to be broken (Nookworks' limit): it waits for it to be emptied. */
    TOO_FULL_TO_BREAK(MachineStatus.Tone.WARN, null),
    /** The Dye Works with no colour chosen on its screen: it stands idle, as a machine with nothing in it. */
    NO_COLOUR(MachineStatus.Tone.QUIET, null),
    /** The Dye Works with only cyan or light blue chosen and no Block of Copper in its catalyst slot. */
    NO_CATALYST(MachineStatus.Tone.WARN, null),
    /** The Dye Works with less benzene in its tank than a dye takes. */
    NO_BENZENE(MachineStatus.Tone.WARN, null),
    /** The Dye Works with less methanol than a dye takes, and no methanol bottle to pour. */
    NO_METHANOL(MachineStatus.Tone.WARN, null),
    /** The Dye Works whose last gunpowder is spent, and none in its slot. */
    NO_GUNPOWDER(MachineStatus.Tone.WARN, null),
    /** The Dye Works whose last iron is spent, and no Iron Dust or iron nugget in its slot. */
    NO_IRON(MachineStatus.Tone.WARN, null),
    /** Nookworks' Baler, with the add-on, baling a station's cargo. */
    BALING(MachineStatus.Tone.GOOD, null),
    /** The Baler opening the bales a station received. */
    OPENING(MachineStatus.Tone.GOOD, null),
    /** The Baler with no Iron Wire to tie bales: its station's cargo goes loose. */
    NO_WIRE(MachineStatus.Tone.WARN, null),
    /** The Baler with no Ropeway Station beside it: nothing for it to do. */
    NO_STATION(MachineStatus.Tone.QUIET, null),
    /** The Woodcutter with nothing chosen on its screen to make: it takes no wood in. */
    NO_PRODUCT(MachineStatus.Tone.QUIET, null),
    /** The Powered Smithing Table with a piece in and no template: none in its slot, none of the bank's chosen. */
    NO_TEMPLATE(MachineStatus.Tone.WARN, null),
    /** The Powered Smithing Table whose template, piece and material make nothing together (or nothing new). */
    NO_SMITHING(MachineStatus.Tone.QUIET, null),
    /** The Powered Loom with no layer set on its design page: it has nothing to weave. */
    NO_DESIGN(MachineStatus.Tone.QUIET, null),
    /** The Powered Loom whose design has a pattern it cannot lay: no item of it in its slot, none learnt by a bank beside it. */
    NO_BANNER_PATTERN(MachineStatus.Tone.WARN, null),
    /** The Powered Loom with a banner in and a layer's dye missing. */
    NO_DYE(MachineStatus.Tone.QUIET, null),
    /** The Tape Deck with nothing in its list: no disc in its slot, none on its bank's tape. */
    NO_TRACKS(MachineStatus.Tone.QUIET, null),
    /** Nookworks' Water Pump with no water source under it, in its words (its screen is the add-on's: pump.PumpInfo). */
    NO_SOURCE(MachineStatus.Tone.WARN, MachineStatus.NO_WATER),
    /** Nookworks' Water Pump waiting for the chunk beside its source to load, to know whether the source refills. */
    UNLOADED(MachineStatus.Tone.QUIET, MachineStatus.UNLOADED);

    public final MachineStatus.Tone tone;
    /** Nookworks' status of the same meaning, whose words it takes; null for the add-on's own. */
    public final @Nullable MachineStatus same;

    TecStatus(MachineStatus.Tone tone, @Nullable MachineStatus same) {
        this.tone = tone;
        this.same = same;
    }

    /**
     * A Nookworks machine's own status as the add-on's screen shows it (the Water Pump's, pump.PumpInfo): the one worded
     * as it, its water missing the pump's ({@link #NO_SOURCE}, not the Fishing Machine's), or idle for one with none.
     */
    public static TecStatus of(MachineStatus status) {
        if (status == MachineStatus.NO_WATER) {
            return NO_SOURCE;
        }
        for (TecStatus own : values()) {
            if (own.same == status) {
                return own;
            }
        }
        return IDLE;
    }

    public String translationKey() {
        return this.same != null ? this.same.translationKey() : "gui.nooktech.status." + this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Whether a machine like this is at work, its status lamp lit: running, a battery's flow, the loader keeping, the
     * quarry digging, the Baler baling or opening.
     */
    public boolean working() {
        return this == RUNNING || this == CHARGING || this == DISCHARGING || this == PASSING || this == KEEPING || this == QUARRYING
                || this == BALING || this == OPENING;
    }

    /**
     * What Nookworks is told of a machine that is not working and stands like this (TecMachineBlockEntity#setStatus),
     * for what it does with a machine's state: the stop heard when a running one stops for a reason to see to, a Machine
     * Bell beside it ringing (MachineStatus#alerts - amber or red, or out of fuel). Its own where it has one; else one of
     * Nookworks' that alerts as this one's tone does - amber, red or grey - close in meaning where one is (r1 T1-CMP-002,
     * T1-PLY-001: every stop was told as idle, so no Tec machine's was heard and no bell rang for one). Nothing of
     * Nookworks' shows a Tec machine's state in its words: its screen, Jade and the monitors read the add-on's own.
     */
    public MachineStatus told() {
        if (this == MISSING_INGREDIENTS) {
            // a set coming in by a line is the usual wait between two crafts, two Scrap, a batch of tar: heard and rung
            // for as a stop, it went off at nearly every one
            return MachineStatus.IDLE;
        }
        if (this.same != null) {
            return this.same;
        }
        return switch (this) {
            case NOT_FORMED -> MachineStatus.INCOMPLETE;
            case NO_WATER -> MachineStatus.NO_WATER;
            case NO_EXPERIENCE -> MachineStatus.NO_EXPERIENCE;
            case CROWDED -> MachineStatus.CROWDED;
            case WATER_PROTECTED, ANIMALS_PROTECTED, CLAIMED, FRONT_PROTECTED -> MachineStatus.PROTECTED;
            case NO_OUTPUT, CANNOT_PLACE, BELT_IN_WAY -> MachineStatus.NO_SPACE;
            // the Power Meter with nothing taking power past it - all full downstream, as meant: quiet, as a Nookworks
            // generator with nowhere to put its power is (FULL); amber on its own screen, it rang a bell at every full
            // battery and went quiet when the power really stopped (r1 subagent review)
            case NO_RECEIVER -> MachineStatus.IDLE;
            default -> switch (this.tone) {
                case WARN -> MachineStatus.NO_REAGENT; // something it needs is missing, or in the way
                case BAD -> MachineStatus.INCOMPLETE;
                case GOOD, QUIET -> MachineStatus.IDLE;
            };
        };
    }

    /** Its tone's colour, as its line is drawn on the screen and in Jade. */
    public int colour() {
        return TecText.colour(this.tone);
    }

    /**
     * Its line as the screen and Jade say it: running or idle on a machine that takes nothing in, its layout's own words
     * (TecLayout#runningKey, #idleKey); while a job runs on an arrow, how far along it is (Nookworks' words); otherwise
     * its words, with the power a tick it moves where they have room for it (a battery's, never signed).
     */
    public Component line(TecLayout layout, int progress, int progressMax, int rate) {
        String running = this == RUNNING ? layout.runningKey() : null;
        if (running != null) {
            return Component.translatable(running);
        }
        if (this == RUNNING && layout.showsProgress() && progressMax > 0) {
            return Component.translatable("gui.nookworks.machine.running_percent", TecText.percent(progress, progressMax));
        }
        String idle = this == IDLE ? layout.idleKey() : null;
        if (idle != null) {
            return Component.translatable(idle);
        }
        return Component.translatable(this.translationKey(), TecText.number(Math.abs((long) rate)));
    }

    /**
     * What {@link #NOT_FORMED} says on hover where it can say where: a brick furnace's first missing brick (with how many
     * of its bricks are laid, of how many) or the first thing in its hollow, and under that line its shape - what it is to
     * be, said without JEI, which is optional; a Tar Still's tower, the columns it takes and those standing on it. Null for
     * any other machine, or where nothing is found wrong (its next look says it is built). Safe on either side: the screen
     * asks it of the client's world.
     */
    public static @Nullable Component unbuilt(Level level, BlockPos pos, TecLayout layout) {
        String key = "gui.nooktech.status.not_formed.detail.";
        if (layout == TecLayout.TAR_STILL) {
            int columns = 0;
            // one past the tower's columns at most: a column standing where its Condenser goes is counted, and shows
            while (columns <= TarStillBlockEntity.COLUMNS && level.getBlockState(pos.above(columns + 1)).is(ModBlocks.DISTILLATION_COLUMN.get())) {
                columns++;
            }
            return Component.translatable(key + "tower", TarStillBlockEntity.COLUMNS, columns);
        }
        if (!(level.getBlockEntity(pos) instanceof BrickFurnaceBlockEntity furnace)) {
            return null;
        }
        BrickStructure structure = furnace.structure();
        Direction front = TecMachineBlock.front(level.getBlockState(pos));
        BlockPos wrong = structure.wrong(level, pos, front);
        if (wrong == null) {
            return null;
        }
        List<BlockPos> bricks = structure.bricks(pos, front);
        MutableComponent where;
        if (!bricks.contains(wrong)) {
            where = Component.translatable(key + "open", wrong.getX(), wrong.getY(), wrong.getZ());
        } else {
            // an Iron Tap or Slag Notch in an outlet's place is laid as a brick is (BrickStructure#laid)
            long laid = bricks.stream().filter(brick -> structure.laid(level.getBlockState(brick), pos, front, brick)).count();
            where = Component.translatable(key + "brick", wrong.getX(), wrong.getY(), wrong.getZ(), laid, bricks.size());
        }
        // a line of its own: the screen's tooltip breaks there, as it does Japanese and Chinese (TecScreen#wrap)
        return where.append(CommonComponents.NEW_LINE).append(Component.translatable(shapeKey(structure)));
    }

    /** The line that says what {@code structure} is to be (tools/lang_steel.py): the Coke Oven's cube, the Blast Furnace's hearth and shaft. */
    public static String shapeKey(BrickStructure structure) {
        return "gui.nooktech.status." + structure.name().toLowerCase(Locale.ROOT) + ".not_formed.detail";
    }

    public static TecStatus byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : IDLE;
    }
}
