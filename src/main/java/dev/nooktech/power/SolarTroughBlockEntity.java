package dev.nooktech.power;

import java.util.function.Consumer;

import org.joml.Vector3fc;
import org.joml.Vector4fc;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.Clamp;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * A Solar Trough (太陽熱発電機; the user, 2026-12-01: 「ソーラー発電機ほしいな」, and on its prototype 「結構いいね」; settled
 * 2026-12-02, DECISIONS "The Solar Trough goes in"): a parabolic trough of silvered glass that turns on a north-south axle
 * to follow the sun, its line of light on a receiver tube; the heat it gathers drives the engine and dynamo in its pedestal,
 * as the early solar plants did - troughs and steam, before any solar cell. No semiconductor, no panel (solar had been
 * held back over those, DECISIONS 2026-10-23).
 * <p>
 * It makes power by the sun's height: {@link #PEAK} at noon under a clear sky (times Nookworks' generatorOutput setting,
 * as its Generator's), less as the sun is lower, in proportion to the sine of its height - about {@code PEAK / pi}, one
 * Generator's worth, over a whole day. A tenth of that in rain; nothing in a thunderstorm, at night, without open sky
 * above it, with anything in its trough's way (TroughSweep), or in a world with no sun. What it makes it keeps
 * ({@link #CAPACITY}) and pushes into what it touches and what cables there reach, as Nookworks' Generator pushes - and
 * what that does not take, through the rest of its row ({@link #alongTheRow}): a north-south row is one long trough, and
 * one cable at any trough of it carries the whole row's power.
 */
public class SolarTroughBlockEntity extends BlockEntity implements Readout {
    /** What it makes at noon under a clear sky, at Nookworks' generatorOutput of 1: three Generators' worth. */
    public static final int PEAK = 120;
    public static final int CAPACITY = 24_000;
    public static final int MAX_PUSH = 240;
    /** How often what it makes is worked out again, in ticks: the sun moves slowly. */
    private static final int LOOK_EVERY = 20;
    /** How far off the zenith the trough turns either way, in degrees: its stops. */
    public static final float REACH = 75;
    /**
     * How far the sky's colour is taken toward a plain silver as bright as it, for its mirror: a mirror shows the sky paler
     * than it is.
     */
    static final float SILVER = 0.55F;
    /** How much of a sunrise's or sunset's glow, at its fullest, its mirror takes on. */
    static final float GLOW = 0.65F;
    /** The darkest its mirror is shown, red, green and blue: dark glass at night, never a hole in the world. */
    static final float DARKEST_R = 0.17F, DARKEST_G = 0.19F, DARKEST_B = 0.26F;
    /**
     * Its mirror under a clear noon sky in plains ({@code #78a7ff}): its item's, which shows no world's sky
     * (tools/gen_models_solar.py writes it into the item's tint; a change to the tint is a change there).
     */
    public static final int CLEAR_NOON_TINT = 0xFFC2D7FF;

    /** Why it is making what it makes now, for its readout. */
    public enum Sky { SUN, LOW_SUN, RAIN, STORM, NIGHT, ROOFED, BLOCKED, NO_SUN }

    /** Ticks between looks at whether anything is in its trough's way (inTheWaySeen). */
    private static final int SEEN_EVERY = 10;
    /** How many troughs along its row, each way, a trough's power is passed through (alongTheRow). */
    public static final int ROW_REACH = 64;
    /** After its row took none of its power - nowhere to put it, or all of it full - the ticks before it tries again. */
    private static final int ROW_REST = 20;
    /** The game time before which it does not give through its row again (ROW_REST). Not saved. */
    private long rowRestUntil = Long.MIN_VALUE;

    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, 0, MAX_PUSH) {
        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            this.maxExtract = push();
            return super.extract(amount, transaction);
        }

        @Override
        protected void onEnergyChanged(int previousAmount) {
            SolarTroughBlockEntity.this.setChanged();
        }
    };
    private int making;
    private Sky sky = Sky.NIGHT;
    /** Whether its store was full when last looked: it makes nothing then, and says so. Not saved. */
    private boolean full;
    /** Whether what it makes has been worked out since it was loaded. Not saved. */
    private boolean looked;

    // for the renderer and its collision; not saved
    /** Whether anything was in its trough's way when last looked, and the half second (of the game's time) then: none at first. */
    private boolean seenInTheWay;
    private long seenAt = Long.MIN_VALUE / 2;
    /** The turn its trough is solid at (solidTurn) as last worked out, and the game time then: once a tick at most. */
    private float solidTurn;
    private long solidAt = Long.MIN_VALUE / 2;
    /** Its mirror's tint (mirrorTint) as last worked out, and the game time then: once a tick at most. */
    private int seenTint = CLEAR_NOON_TINT;
    private long tintAt = Long.MIN_VALUE / 2;
    /** The trough's turn as last drawn, and the game time (with the partial tick) it was drawn at; -1 before the first. */
    public float shownTurn;
    public double shownAt = -1;

    public SolarTroughBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.SOLAR_TROUGH.get(), pos, state);
    }

    public SimpleEnergyHandler energy() {
        return this.energy;
    }

    /** What it makes a tick now. */
    public int making() {
        return this.making;
    }

    public Sky sky() {
        return this.sky;
    }

    /**
     * Whether anything is in its trough's way (TroughSweep), looked at again every half second - the renderer stands the
     * trough upright while anything is, and its collision (solidTurn) on either side. Looked at in the same half seconds of
     * the game's time on the server and the client, so both stand it upright together (each counted its own from its
     * first look until the 2026-12-04 review: half a second apart, a player on it was pulled back), each trough at its own
     * tick of them, so a field of them is not all looked at in one frame.
     */
    public boolean inTheWaySeen() {
        Level level = this.getLevel();
        if (level == null) {
            return false;
        }
        long slot = Math.floorDiv(level.getGameTime() + Math.floorMod(this.getBlockPos().hashCode(), SEEN_EVERY), SEEN_EVERY);
        if (slot != this.seenAt) {
            this.seenAt = slot;
            this.seenInTheWay = TroughSweep.inTheWay(level, this.getBlockPos());
        }
        return this.seenInTheWay;
    }

    /**
     * The turn its trough is solid at (SolarTroughBlock#getCollisionShape), on the server and the client alike: the sun's
     * (turn), upright while anything is in its way - where the renderer turns it to. Worked out once a tick at most.
     */
    public float solidTurn() {
        Level level = this.getLevel();
        if (level == null) {
            return 0;
        }
        long now = level.getGameTime();
        if (now != this.solidAt) {
            this.solidAt = now;
            this.solidTurn = this.inTheWaySeen() ? 0 : turn(sunAngle(level, this.getBlockPos()));
        }
        return this.solidTurn;
    }

    /**
     * The client's: its mirror's tint for the sky over it now (mirrorTint), from the world's own sky, horizon and
     * sunrise-and-sunset colours there - with the time of day, the weather and a lightning flash in them, as the sky is
     * drawn. Worked out again each tick.
     */
    public int mirrorTintSeen() {
        Level level = this.getLevel();
        if (level == null) {
            return CLEAR_NOON_TINT;
        }
        long now = level.getGameTime();
        if (now != this.tintAt) {
            this.tintAt = now;
            BlockPos pos = this.getBlockPos();
            EnvironmentAttributeReader attributes = level.environmentAttributes();
            this.seenTint = mirrorTint(sunAngle(level, pos), noSun(level), attributes.getValue(EnvironmentAttributes.SKY_COLOR, pos),
                    attributes.getValue(EnvironmentAttributes.FOG_COLOR, pos), attributes.getValue(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, pos));
        }
        return this.seenTint;
    }

    /**
     * Its mirror's tint, as ARGB, with the sun {@code sun} degrees off the zenith ({@code noSun}: a world with none), the
     * sky's colour {@code sky}, its horizon's {@code fog} and the sunrise's or sunset's glow {@code glow} (its alpha how
     * strong). The mirror faces the sun, so it shows the sky around the sun: the sky's own colour with the sun high, its
     * horizon's with the sun low, and the glow on that horizon at dawn and dusk; with no sun, the horizon's. Paler than the
     * sky ({@link #SILVER}), and never darker than {@code DARKEST}. Its texture is a neutral silver for this to colour.
     */
    public static int mirrorTint(float sun, boolean noSun, Vector3fc sky, Vector3fc fog, Vector4fc glow) {
        float height = noSun ? 0 : (float) Math.max(0, Math.cos(Math.toRadians(sun)));
        float up = (float) Math.sqrt(height);
        float r = Mth.lerp(up, fog.x(), sky.x()), g = Mth.lerp(up, fog.y(), sky.y()), b = Mth.lerp(up, fog.z(), sky.z());
        float bright = Math.max(r, Math.max(g, b));
        r = Mth.lerp(SILVER, r, bright);
        g = Mth.lerp(SILVER, g, bright);
        b = Mth.lerp(SILVER, b, bright);
        float glowing = Clamp.clamp(glow.w(), 0, 1) * GLOW;
        r = Mth.lerp(glowing, r, glow.x());
        g = Mth.lerp(glowing, g, glow.y());
        b = Mth.lerp(glowing, b, glow.z());
        return ARGB.colorFromFloat(1, Clamp.clamp(Math.max(r, DARKEST_R), 0, 1), Clamp.clamp(Math.max(g, DARKEST_G), 0, 1),
                Clamp.clamp(Math.max(b, DARKEST_B), 0, 1));
    }

    /**
     * The sun's angle from the zenith in this world at {@code pos}, in degrees between -180 and 180: negative toward the
     * east (morning), positive toward the west; beyond 90 either way it is below the horizon.
     */
    public static float sunAngle(Level level, BlockPos pos) {
        float degrees = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, pos);
        return Mth.wrapDegrees(degrees);
    }

    /** Whether {@code level} has no sun to follow: a world whose time stands still, as the Nether's and the End's do. */
    public static boolean noSun(Level level) {
        return level.dimensionType().hasFixedTime();
    }

    /**
     * What a trough sends out a tick: {@link #MAX_PUSH}, and more where Nookworks' generatorOutput has it make more, as
     * Nookworks' Generator does - at 5 it made 600 at noon and sent 240, the rest lost (the review of 2026-12-14).
     */
    static int push() {
        return Math.max(MAX_PUSH, MachineTuning.generated(MAX_PUSH));
    }

    /** What a trough makes at noon under a clear sky: {@link #PEAK} times Nookworks' generatorOutput setting. */
    public static int peak() {
        return MachineTuning.generated(PEAK);
    }

    /**
     * What a trough at {@code pos} makes a tick now, and why. Rain is rain or snow falling on it (snow passed as clear sky
     * until the 2026-12-04 review); where none falls - a desert - the sun shines through a storm.
     */
    /** Whether {@code precipitation} at a trough dims it: rain or snow, not none. Public for tests. */
    public static boolean falls(net.minecraft.world.level.biome.Biome.Precipitation precipitation) {
        return precipitation != net.minecraft.world.level.biome.Biome.Precipitation.NONE;
    }

    static int making(Level level, BlockPos pos, Sky[] why) {
        boolean noSun = noSun(level);
        BlockPos above = pos.above();
        boolean rain = falls(level.precipitationAt(above));
        return making(peak(), noSun ? 180 : sunAngle(level, pos), noSun, TroughSweep.inTheWay(level, pos),
                level.canSeeSky(above), rain, rain && level.isThundering(), why);
    }

    /**
     * What a trough makes a tick at {@code peak} a tick at noon, with the sun {@code sun} degrees off the zenith, in a
     * world with no sun at all ({@code noSun}), something in its trough's way or not, open sky over it or not, rain on it,
     * a thunderstorm; why in {@code why[0]}.
     */
    public static int making(int peak, float sun, boolean noSun, boolean inTheWay, boolean sky, boolean rain, boolean storm, Sky[] why) {
        if (noSun) {
            why[0] = Sky.NO_SUN;
            return 0;
        }
        // first what a player can mend: something in the way, a roof
        if (inTheWay) {
            why[0] = Sky.BLOCKED;
            return 0;
        }
        if (!sky) {
            why[0] = Sky.ROOFED;
            return 0;
        }
        double height = Math.cos(Math.toRadians(sun));
        if (height <= 0.02) {
            why[0] = Sky.NIGHT;
            return 0;
        }
        if (storm) {
            why[0] = Sky.STORM;
            return 0;
        }
        double made = peak * height;
        if (rain) {
            why[0] = Sky.RAIN;
            made *= 0.1;
        } else {
            why[0] = height < 0.5 ? Sky.LOW_SUN : Sky.SUN;
        }
        return (int) Math.round(made);
    }

    /**
     * The trough's turn about its axle, in degrees off the zenith (negative east), for the sun at {@code sun}: through the
     * day the sun's own angle held to its stops, and through the night back from the west stop to the east one at an even
     * pace, as the sun goes round under the world, so it meets the sunrise ready.
     */
    public static float turn(float sun) {
        if (sun >= -90 && sun <= 90) {
            return Math.max(-REACH, Math.min(REACH, sun));
        }
        float night = sun > 0 ? sun - 90 : sun + 270;
        return REACH - night / 180 * (2 * REACH);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SolarTroughBlockEntity trough) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (!trough.looked || Math.floorMod(level.getGameTime() + pos.hashCode(), LOOK_EVERY) == 0) {
            trough.looked = true;
            Sky[] why = {Sky.NIGHT};
            trough.making = making(level, pos, why);
            trough.sky = why[0];
            // its store full, it makes nothing until some is drawn, and is not shown running (it was, the 2026-12-04
            // self-review)
            trough.full = trough.energy.getAmountAsLong() >= CAPACITY;
            // its engine heard while it runs (SolarTroughBlock#animateTick): the client is told by its block state
            boolean running = trough.making > 0 && !trough.full;
            if (state.getValue(MachineBlockEntity.RUNNING) != running) {
                level.setBlock(pos, state.setValue(MachineBlockEntity.RUNNING, running), Block.UPDATE_CLIENTS);
            }
        }
        if (trough.making > 0 && trough.energy.getAmountAsLong() < CAPACITY) {
            trough.energy.set((int) Math.min(CAPACITY, trough.energy.getAmountAsLong() + trough.making));
        }
        if (trough.energy.getAmountAsLong() > 0) {
            int push = push();
            int sent = MachineIO.pushEnergy(server, pos, trough.energy, push);
            if (sent < push && trough.energy.getAmountAsLong() > 0 && level.getGameTime() >= trough.rowRestUntil
                    && alongTheRow(server, pos, trough.energy, push - sent) == 0) {
                trough.rowRestUntil = level.getGameTime() + ROW_REST;
            }
        }
    }

    /**
     * Gives up to {@code budget} FE of {@code energy} out through the rest of its row - the troughs end to end with it to
     * the north and the south, at its height - nearest first, each sending it on into what that one touches and the
     * cables there. So a row needs a cable or a machine at one trough of it, not one under each (the user, 2026-12-08,
     * of a cable under every trough: a boxy pedestal set on a thin cable looks afloat - 「列の中で電気を受け渡す…技術的に
     * 可能であれば、ぜひそうしてください」). Up to {@link #ROW_REACH} troughs each way, only in loaded chunks; the row ends at
     * anything else. Returns FE sent.
     */
    public static int alongTheRow(ServerLevel level, BlockPos pos, SimpleEnergyHandler energy, int budget) {
        int sent = 0;
        boolean north = true, south = true;
        for (int step = 1; step <= ROW_REACH && (north || south); step++) {
            for (int way = 0; way < 2; way++) {
                if (way == 0 ? !north : !south) {
                    continue;
                }
                BlockPos next = way == 0 ? pos.north(step) : pos.south(step);
                if (!(level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof SolarTroughBlock)) {
                    if (way == 0) {
                        north = false;
                    } else {
                        south = false;
                    }
                    continue;
                }
                sent += MachineIO.pushEnergy(level, next, energy, budget - sent);
                if (sent >= budget || energy.getAmountAsLong() <= 0) {
                    return sent;
                }
            }
        }
        return sent;
    }

    @Override
    public void readout(Consumer<Component> lines) {
        lines.accept(Component.translatable(readoutKey(this.full, this.making, this.sky), this.making).withColor(TecText.QUIET));
    }

    /**
     * What its readout says: its store {@code full} while it would make {@code making}, that it makes nothing for it;
     * otherwise what it makes under {@code sky}, and why. Public for tests.
     */
    public static String readoutKey(boolean full, int making, Sky sky) {
        if (full && making > 0) {
            return "gui.nooktech.solar_trough.full";
        }
        return switch (sky) {
            case SUN -> "gui.nooktech.solar_trough.sun";
            case LOW_SUN -> "gui.nooktech.solar_trough.low_sun";
            case RAIN -> "gui.nooktech.solar_trough.rain";
            case STORM -> "gui.nooktech.solar_trough.storm";
            case NIGHT -> "gui.nooktech.solar_trough.night";
            case ROOFED -> "gui.nooktech.solar_trough.roofed";
            case BLOCKED -> "gui.nooktech.solar_trough.blocked";
            case NO_SUN -> "gui.nooktech.solar_trough.no_sun";
        };
    }

    /** Jade shows its store itself; here why it makes what it makes. */
    @Override
    public void jade(Consumer<Component> lines) {
        this.readout(lines);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.energy.serialize(output.child("energy"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("energy").ifPresent(this.energy::deserialize);
    }

    /**
     * Its store into its item when it is broken, and back when it is set down, as Nookworks' Generator keeps its own (the
     * 2026-12-05 self-review: broken, a full one lost its 24,000 FE).
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        MachineBlockEntity.keepEnergy(this.energy, components);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        MachineBlockEntity.restoreEnergy(this.energy, components);
    }
}
