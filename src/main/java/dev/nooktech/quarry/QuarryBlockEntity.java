package dev.nooktech.quarry;

import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import dev.nooktech.machine.CartContainers;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.quarry.LargeQuarryBlockEntity.Drops;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.rope.RopeKnotEntity;
import dev.nookworks.NookworksConfig;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.MachineTuning;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemUtil;

/**
 * The Quarry (クァーリー): clears whole chunks chosen on its map - the seven by seven round it, as the Chunk Loader's -
 * from the highest block in them down to the world's floor, for power alone (DECISIONS: no pickaxe; the user's
 * 「電気で掘ると割り切ったほうがいい」). It works layer by layer over all its chunks together: each layer first has its
 * liquids taken out and, where liquid lies just outside the chosen chunks, that liquid outside replaced with cobblestone
 * (DECISIONS: nothing is left standing in the hole; the cell outside asked of its claims as its owner); then the rest is
 * dug, {@link #BASE_SPEED} blocks a tick (more with a speed gear), each block's power by its hardness. What
 * it digs drops as a block broken by a netherite pickaxe, plain - or with Silk Touch or Fortune V by the unit fitted in
 * its screen's Add-on tab beside the gear, a Cutting Unit or an Ore Dressing Unit, never used up (the user, 2026-12-20;
 * enchanted books before, as another mod's quarry takes them: what old worlds' hold is given back). Bedrock and whatever
 * else no tool breaks is left.
 * <p>
 * What it digs goes into the container below it, or beside it; with none, or all full, it waits ({@link TecStatus#NO_OUTPUT},
 * {@link TecStatus#OUTPUT_BLOCKED}) - a quarry's worth of stone dropped on the ground would bury it. Six ghost slots mark
 * what to void instead (cobblestone, deepslate, dirt...). Block entities are broken as a player breaks them: their
 * contents, spilled, are taken in too; so are the containers and decorations that are entities - a mineshaft's chest
 * minecart, a chest boat, item frames, paintings, armor stands - in the area at its layer: broken as a player's blows
 * would, what they held and they themselves taken in, so none falls into the hole with its loot.
 * <p>
 * It digs only once its owner has pressed Start on its screen, with power in store (the user, 2026-10-31:
 * 「意図せず始まってしまうのが怖い」「電気を入れて、チャンクを選んで、「開始」を押したら始める」): chunks chosen wait
 * ({@link TecStatus#READY}); while it digs its map is held, Stop halting it where it is; done, it waits for Start again.
 * <p>
 * It keeps the chunks it is working (and its own) loaded with tickets of its own while it works ({@link Quarries}), and
 * lets them go when it is done, stopped (redstone, Stop, nothing chosen) or broken - and when it has waited
 * {@link #LET_GO_AFTER} ticks on power or room, digging nothing: then it takes them again only once it can go on, with
 * room ({@link #GO_ON_HOLDING}) and a second's digging in power. With its own chunk let go it stands still where no one
 * is near, so a Quarry far from everyone goes on only when something loads its own chunk again (a player coming by, a
 * Chunk Loader). A chunk its owner may not break blocks in
 * (another's claim, spawn protection: Nookworks' DrawRights, asked as its owner) is skipped and shown so on the map; inside
 * a chunk let in, each block is asked of again as it comes to it, and one its owner may not break - a claim's corner, a
 * Storage Barrel too full to break - is left standing. Its own chunk is never chosen, and what stands beside it with a block
 * entity - its chest and its power, in the next chunk when it stands at its chunk's edge - is passed, so it never digs itself, its power or
 * its chest away.
 */
public class QuarryBlockEntity extends TecMachineBlockEntity implements dev.nookworks.carry.CarryAware {
    /** Chunks out from its own each way: its own 7 x 7 map (the Chunk Loader's reaches further with a speed gear). */
    public static final int RADIUS = 3;
    public static final int SIDE = RADIUS * 2 + 1;
    public static final int CELLS = SIDE * SIDE;
    public static final int CENTRE = CELLS / 2;
    /** The unit its drops are set with, and its speed gear: both in its screen's Add-on tab, neither needed. */
    public static final int UNIT = 0;
    public static final int GEAR = 1;
    public static final int SLOTS = 2;
    /** The enchanted books' slots it had in their place until 2026-12-20, the first two numbered as these. */
    private static final int OLD_BOOKS = 3;
    /** Its discard filter's ghost slots. */
    public static final int DISCARDS = 6;
    public static final int CAPACITY = 200_000;
    /** More than deepslate takes at a velarium gear's pace (32 blocks a tick at 320 FE). */
    public static final int MAX_INSERT = 20_000;
    /** Blocks it digs a tick with no speed gear. */
    public static final int BASE_SPEED = 2;
    /**
     * A block's power: this, and {@link #FE_PER_HARDNESS} for each point of its hardness (stone 100 FE, deepslate 160) -
     * four times its first figures (DECISIONS, after a big dig: fast digging wants real power).
     */
    public static final int BASE_FE = 40;
    public static final int FE_PER_HARDNESS = 40;
    /** A liquid taken out, or one outside walled off. */
    public static final int LIQUID_FE = 2;
    /** Places it looks at a tick at most (empty ones cost nothing else): a whole layer of a few chunks of air at once. */
    public static final int SCAN_CAP = 2048;
    /** What it holds back for want of a container before it stops digging, in stacks. */
    public static final int BUFFER_STACKS = 18;
    /** How often a chunk's blocks left are counted again, in ticks, one chunk at a time. */
    private static final int RECOUNT_EVERY = 40;
    /** A hopper's beat: how long a try to hand on that moved nothing waits before the next. */
    private static final int BEAT = 8;
    private static final int NOT_STARTED = Integer.MIN_VALUE;
    /** {@link #outsideTop}'s answer while a chunk beside the area is still on its way in. */
    private static final int NOT_IN_YET = Integer.MAX_VALUE;
    /** The fewest ticks between two blocks heard breaking where it digs. */
    private static final int HEARD_EVERY = 4;
    /**
     * Ticks it waits on power or on room for what it digs, digging nothing, before it lets its chunks go: ten seconds (the
     * 0.2 self-review: a started Quarry with one FE in it, or with its chest full, held its own chunk and 48 more loaded
     * for as long as it stood, for nothing and past every limit the server sets on Chunk Loaders). A Quarry fed too little
     * to dig at its full pace still digs a block now and then, and keeps them.
     */
    public static final int LET_GO_AFTER = 200;
    /**
     * Its chunks let go, the stacks it may still hold back and go on: half its {@link #BUFFER_STACKS}, so a chest emptied
     * slowly by a hopper does not have it take its chunks and drop them again for every stack let out.
     */
    public static final int GO_ON_HOLDING = BUFFER_STACKS / 2;
    /** Its chunks let go, the ticks of digging it must have the power for to go on: a second's, as the Chunk Loader's start. */
    public static final int GO_ON_TICKS = 20;
    /** Where it hands on what it digs: below first, then the sides. */
    private static final Direction[] OUTPUTS = {Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private long chosen;
    /** Whether its owner pressed Start and it has not finished, nor been stopped, since. */
    private boolean started;
    /** Chosen chunks cleared: still chosen (shown so), dug no more. */
    private long done;
    /** Chosen chunks its owner may not break blocks in, as last asked: skipped. Not saved. */
    private long denied;
    /** The chunks it worked last tick (chosen, not done): a change starts the layer over, taking in new chunks' tops. */
    private long active;
    private int layer = NOT_STARTED;
    /** Loaded mid-job: its chunks taken up where its save left off, not from their tops again. Not saved. */
    private boolean resumed;
    /**
     * Loaded mid-job: the chunks its saved place in the layer belongs to, those it worked last when it was saved. The
     * ones it works now, the job is taken up where the save left off; others - a chunk let go or chosen while it was
     * stopped, the world closed before the next Start - the layer is begun again as it is without a load: the place
     * in the layer was one of the chunks as they were, and part of a layer stayed standing (2026-12-22).
     */
    private long resumedFor;
    /** The layer's pass: 0 its liquids and walls, 1 the rest. */
    private int phase;
    /** Which of the active chunks (in {@link #activeCells} order) and which place in it, row by row. */
    private int at;
    private int step;
    /** Blocks it may still dig this tick (a part carried, as a gear and the workTime setting may give any speed). */
    private double budget;
    private final int[] left = new int[CELLS];
    private int recountAt;
    private final List<ItemStack> buffer = new ArrayList<>();
    private long retryAt;
    private final SimpleContainer discard = new SimpleContainer(DISCARDS) {
        @Override
        public void setChanged() {
            super.setChanged();
            QuarryBlockEntity.this.voidMarked();
            QuarryBlockEntity.this.setChanged();
        }
    };
    private final LongSet granted = new LongOpenHashSet();
    /** The power it drew a tick over the last second; short of power, what the next block wants. */
    private int rate;
    private long spent;
    private int window;
    /** Blocks dug over the last second, and so far in this one: its pace, for its screen and Jade. */
    private int pace;
    private int dug;
    /** What it dug last, for the dust and the sound where it digs; when that was last heard. */
    private @Nullable BlockPos lastDug;
    private BlockState lastState = Blocks.AIR.defaultBlockState();
    private long heardAt = Long.MIN_VALUE / 2;
    /** Blocks left standing in the job so far because its owner may not break them (a claim's corner, spawn). Not saved. */
    private int protectedLeft;
    /** Ticks in a row it has waited on power or room with nothing dug. Not saved: a reopened world counts afresh. */
    private int waited;
    /** Whether it let its chunks go, kept waiting on power or room: it takes them again only once it can go on. */
    private boolean letGo;
    /** Dug to the floor with its owner away: "Rock Bottom" still theirs to be given. Saved. */
    private boolean rockBottomOwed;
    /** Its chunks let go, the power it takes them again with: a second's digging of the block it came to. */
    private int goOnAt;
    /** What the last block it came to costs (dug, or waited for); 0 for none yet. Not saved. */
    private int blockCost;
    /** A small grid for GameTests, in place of the chunks round it; null in play. */
    private @Nullable Grid testGrid;
    /** With a test's grid: whether a layer of only air is passed over, and the land beside read, as in play ({@link #passOverAirForTest}). */
    private boolean testPassesAir;

    public QuarryBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.QUARRY.get(), pos, state, SLOTS, CAPACITY, MAX_INSERT, 0);
        java.util.Arrays.fill(this.left, -1);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.QUARRY;
    }

    /**
     * Where the cells of its map lie: cell {@code c}'s columns a square of {@code size} from ({@code originX},
     * {@code originZ}) moved by its column and row; dug from its top down to {@code floor}. In play a chunk each, down to
     * the world's floor; a test's grid is a few blocks a cell, its top given ({@code top}, else read from the land).
     */
    public record Grid(int originX, int originZ, int size, int floor, @Nullable Integer top) {
        int minX(int cell) {
            return this.originX + cell % SIDE * this.size;
        }

        int minZ(int cell) {
            return this.originZ + cell / SIDE * this.size;
        }

        int cellAt(int x, int z) {
            int dx = Math.floorDiv(x - this.originX, this.size);
            int dz = Math.floorDiv(z - this.originZ, this.size);
            return dx < 0 || dz < 0 || dx >= SIDE || dz >= SIDE ? -1 : dz * SIDE + dx;
        }

        BlockPos pos(int cell, int step, int y) {
            return new BlockPos(this.minX(cell) + step % this.size, y, this.minZ(cell) + step / this.size);
        }

        int area() {
            return this.size * this.size;
        }
    }

    private Grid grid() {
        if (this.testGrid != null) {
            return this.testGrid;
        }
        int floor = this.level == null ? -64 : this.level.getMinY();
        return new Grid(((this.worldPosition.getX() >> 4) - RADIUS) * 16, ((this.worldPosition.getZ() >> 4) - RADIUS) * 16, 16, floor, null);
    }

    /** For GameTests: works a grid of {@code size}-block cells whose middle cell's corner is at {@code centre}, from {@code top} down to {@code floor}. */
    public void useTestGrid(BlockPos centre, int size, int floor, int top) {
        this.testGrid = new Grid(centre.getX() - RADIUS * size, centre.getZ() - RADIUS * size, size, floor, top);
    }

    /**
     * For GameTests, after {@link #useTestGrid}: a layer of only air in a cell is passed over, as a chunk's section of
     * only air is in play, and its job begins from as high as the land beside a cell on the edge, over the grid's own top.
     */
    public void passOverAirForTest() {
        this.testPassesAir = true;
    }

    /** The chunk of cell {@code cell}, for its ticket and the map. */
    public ChunkPos chunkOf(int cell) {
        Grid grid = this.grid();
        return ChunkPos.containing(new BlockPos(grid.minX(cell), 0, grid.minZ(cell)));
    }

    // ---------------------------------------------------------------- its unit and its gear

    /**
     * What {@code unit} has its drops worked out as (the user, 2026-12-20, in place of enchanted books: 「ユニットにシルク
     * タッチ用か幸運用のどちらかが入る」「幸運は問答無用で5」「どちらも入れなくても動く」): the Cutting Unit Silk Touch, the Ore Dressing
     * Unit Fortune V, nothing plain.
     */
    public static Drops dropsOf(ItemStack unit) {
        return unit.is(TecItems.CUTTING_UNIT.get()) ? Drops.SILK_TOUCH : unit.is(TecItems.ORE_DRESSING_UNIT.get()) ? Drops.FORTUNE : Drops.PLAIN;
    }

    /** Whether {@code stack} goes in slot {@code slot}: a unit, a speed gear. */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case UNIT -> dropsOf(stack) != Drops.PLAIN;
            case GEAR -> SpeedGear.of(stack) != null;
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    /** How what it digs drops: as the unit in it says. */
    public Drops drops() {
        return dropsOf(this.items.get(UNIT));
    }

    private SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    /** The pickaxe its drops are worked out with: netherite, with its unit's Silk Touch or Fortune. */
    private ItemStack tool(ServerLevel level) {
        return LargeQuarryBlockEntity.tool(this.drops(), level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)::get);
    }

    /**
     * The block it turns the liquid just outside its chunks into: the stone it digs ({@link #dugStone}) - stone rather than
     * cobblestone with a Cutting Unit in - as the Large Quarry's (the user, 2026-12-09: 「シルクタッチ使ってる場合は、
     * 埋めるブロックも石にしてもいいかもね」).
     */
    public BlockState sealState() {
        return dugStone(this.level, this.drops() == Drops.SILK_TOUCH);
    }

    /**
     * The stone a quarry digs in {@code level}'s dimension, which it seals its rim with ({@link QuarrySeals}): a data pack's
     * choice, else the dimension's own stone - cobblestone (stone with Silk Touch) in the Overworld, netherrack in the
     * Nether, end stone in the End, another mod's as it made its world - else cobblestone.
     */
    public static BlockState dugStone(@Nullable Level level, boolean silkTouch) {
        return QuarrySeals.dugStone(level, silkTouch);
    }

    /** Blocks it digs a tick: two, times its speed gear's pace; the server's workTime setting on it. */
    public double speed() {
        return BASE_SPEED * this.gear().speed() / MachineTuning.factor(NookworksConfig.MACHINE_TIME);
    }

    /**
     * What a block of {@code hardness} costs now: by its hardness, dearer with a speed gear as every machine's work is (its
     * power a tick over its pace: 1.2 times with a gold one, twice with a velarium one), the energyUse setting on it.
     */
    public int cost(float hardness) {
        SpeedGear gear = this.gear();
        return costOf(hardness, gear.energy() / gear.speed());
    }

    /** What a block of {@code hardness} costs with no gear: the Block Breaker's price too. Public for tests and JEI. */
    public static int costOf(float hardness) {
        return costOf(hardness, 1.0);
    }

    /** {@link #costOf(float)}, times {@code factor}. */
    public static int costOf(float hardness, double factor) {
        return (int) Math.ceil((BASE_FE + FE_PER_HARDNESS * hardness) * factor * MachineTuning.factor(NookworksConfig.MACHINE_ENERGY));
    }

    // ---------------------------------------------------------------- the map

    public long chosenCells() {
        return this.chosen;
    }

    public long doneCells() {
        return this.done;
    }

    public long deniedCells() {
        return this.denied;
    }

    /** The layer it is on; {@link Integer#MIN_VALUE} when it is not working. */
    public int layer() {
        return this.layer;
    }

    /** Blocks left to dig in cell {@code cell} at and under its layer, as last counted; -1 unknown. */
    public int left(int cell) {
        return cell < 0 || cell >= CELLS ? -1 : this.left[cell];
    }

    /** The cell it is digging now; -1 for none. */
    public int workingCell() {
        List<Integer> cells = this.activeCells();
        return this.layer == NOT_STARTED || this.at >= cells.size() ? -1 : cells.get(this.at);
    }

    public SimpleContainer discard() {
        return this.discard;
    }

    /** Chooses cell {@code cell} to clear, or not; its own chunk never, nor any while it digs. Whether that changed anything. */
    public boolean choose(int cell, boolean dig) {
        if (cell < 0 || cell >= CELLS || cell == CENTRE || this.started) {
            return false;
        }
        long bit = 1L << cell;
        long now = dig ? this.chosen | bit : this.chosen & ~bit;
        if (now == this.chosen) {
            return false;
        }
        this.chosen = now;
        this.done &= ~bit;
        this.left[cell] = -1;
        // chosen, it is no more one of the chunks it worked last: its top is read as a new chunk's. A cleared chunk let go
        // and chosen again left the chunks to dig the very ones it had worked last, so the next Start read no top and it
        // stood "Quarrying" with no layer to dig, holding its chunks (found measuring its load on a server, 2026-12-20).
        // Let go, it stays one of them until the next Start, which then sees its chunks changed and begins the layer
        // again: taken out here too, a chunk let go halfway through a layer left the place in the layer pointing into
        // the next chunk, whose first blocks of that layer were never dug (2026-12-22)
        if (dig && (this.active & bit) != 0) {
            this.active &= ~bit;
            // and the place in the layer was one among the chunks worked with this one: let go, chosen and let go again,
            // the chunks left were the ones worked last after all, and the place pointed into the wrong one of them
            this.phase = 0;
            this.at = 0;
            this.step = 0;
        }
        // loaded since it stopped, its map changed: the next Start reads the chunks' tops and starts the layer over, as
        // without a load - taken up where its save left off, a chunk chosen since was dug only from the old layer down,
        // its upper part left standing over the pit (U5-1)
        this.resumed = false;
        this.setChanged();
        return true;
    }

    /**
     * Every chunk of its map chosen at once - its own aside - its screen's All on (as the Chunk Loader's, the user,
     * 2026-11-14); not while it digs. Whether that changed anything.
     */
    public boolean chooseAll() {
        boolean changed = false;
        for (int cell = 0; cell < CELLS; cell++) {
            changed |= this.choose(cell, true);
        }
        return changed;
    }

    /** Every chosen chunk let go at once, its screen's All off; not while it digs. Whether that changed anything. */
    public boolean clearAll() {
        boolean changed = false;
        for (int cell = 0; cell < CELLS; cell++) {
            changed |= this.choose(cell, false);
        }
        return changed;
    }

    /** Its map's last look by machines, kept a second (PlayerMachines.Looks). */
    private final dev.nooktech.chunk.PlayerMachines.Looks looks = new dev.nooktech.chunk.PlayerMachines.Looks();

    /**
     * Every chunk of its map with no player's machine in it chosen, from its top to the floor it digs to, the rest let
     * go (its Settings tab; the user, 2026-11-14: a base under a chunk it dug was taken whole into it - 「地下に機械がある
     * のを忘れて掘ってしまうと大事故」 - PlayerMachines); a chunk not loaded, which cannot be looked into, left unchosen. Not
     * while it digs.
     */
    public dev.nooktech.chunk.PlayerMachines.Picked chooseClear(ServerLevel level) {
        if (this.started) {
            return dev.nooktech.chunk.PlayerMachines.Picked.NOTHING;
        }
        Grid grid = this.grid();
        int top = grid.top() != null ? grid.top() : level.getMaxY();
        boolean chose = false;
        boolean letGo = false;
        dev.nooktech.chunk.PlayerMachines.Found[] looked = this.looks.of(level, CELLS, grid, cell -> cell == CENTRE ? null
                : dev.nooktech.chunk.PlayerMachines.in(level, grid.minX(cell), grid.minZ(cell), grid.minX(cell) + grid.size() - 1,
                        grid.minZ(cell) + grid.size() - 1, grid.floor(), top));
        for (int cell = 0; cell < CELLS; cell++) {
            if (cell == CENTRE) {
                continue;
            }
            boolean clear = looked[cell] == dev.nooktech.chunk.PlayerMachines.Found.NONE;
            if (clear) {
                chose |= this.choose(cell, true);
            } else {
                letGo |= this.choose(cell, false);
            }
        }
        return dev.nooktech.chunk.PlayerMachines.Picked.of(chose, letGo);
    }

    /** Whether it has been started and not finished nor stopped since: digging, or waiting on power, output or redstone. */
    public boolean started() {
        return this.started;
    }

    /** Starts it, where it may: chunks left to dig, and power in store (the user: no Start without power). Whether it did. */
    public boolean start() {
        if (this.started || (this.chosen & ~this.done) == 0 || this.energyStored() <= 0) {
            return false;
        }
        this.started = true;
        this.protectedLeft = 0;
        this.goOn();
        this.setChanged();
        return true;
    }

    /** Stops it where it is, its chunks let go; Start again goes on from there. Whether it was started. */
    public boolean halt() {
        if (!this.started) {
            return false;
        }
        this.started = false;
        this.goOn();
        this.setChanged();
        return true;
    }

    /** Every chunk chosen cleared: it waits for Start again (one only claims keep from it is not finished: it waits on them). */
    private void finished() {
        if (this.started) {
            this.started = false;
            this.goOn();
            this.setChanged();
        }
    }

    /** Its wait forgotten: it holds its chunks again as it works (pressed Start or Stop, finished, or able to go on). */
    private void goOn() {
        this.waited = 0;
        this.letGo = false;
        this.goOnAt = 0;
    }

    /** Whether it let its chunks go, kept waiting on power or room, and has not been able to go on since. */
    public boolean letGo() {
        return this.letGo;
    }

    /** Its chunks let go, the power it takes them again with; 0 while it holds them. */
    public int goOnAt() {
        return this.goOnAt;
    }

    /** Whether {@code player} may choose its chunks: its owner, or anyone while it has none (who then owns it). */
    public boolean mayChange(Player player) {
        return this.owner == null ? DrawRights.ownerOf(player) != null : this.owner.equals(player.getUUID());
    }

    /** Its owner's name as the server knows it; empty for none. */
    public String ownerName(MinecraftServer server) {
        if (this.owner == null) {
            return "";
        }
        Player online = server.getPlayerList().getPlayer(this.owner);
        if (online != null) {
            return online.getGameProfile().name();
        }
        return server.services().nameToIdCache().get(this.owner).map(NameAndId::name).orElse("?");
    }

    /** The chunks it works, in order: chosen and not done, nearest it first, as the Chunk Loader keeps them. */
    List<Integer> activeCells() {
        long cells = this.chosen & ~this.done;
        List<Integer> list = new ArrayList<>();
        for (int cell = 0; cell < CELLS; cell++) {
            if ((cells >>> cell & 1L) != 0) {
                list.add(cell);
            }
        }
        list.sort(Comparator.comparingInt(QuarryBlockEntity::reach).thenComparingInt(cell -> cell));
        return list;
    }

    private static int reach(int cell) {
        int dx = cell % SIDE - RADIUS;
        int dz = cell / SIDE - RADIUS;
        return dx * dx + dz * dz;
    }

    // ---------------------------------------------------------------- work

    public static void serverTick(Level level, BlockPos pos, BlockState state, QuarryBlockEntity quarry) {
        quarry.tick((ServerLevel) level, pos);
    }

    /** Awards "Rock Bottom" to its owner if it is owed and they are on. */
    private void payRockBottom(ServerLevel level) {
        var player = this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
        if (this.rockBottomOwed && player != null) {
            TecTriggers.did(player, TecTriggers.ROCK_BOTTOM);
            this.rockBottomOwed = false;
            this.setChanged();
        }
    }

    private void tick(ServerLevel level, BlockPos pos) {
        this.payRockBottom(level);
        this.giveBackRetired(level, pos);
        this.flush(level, pos);
        long spent = this.spent;
        TecStatus status = this.decide(level, pos);
        this.waitOrLetGo(level, pos, status, this.spent != spent);
        if (++this.window >= 20) {
            if (status != TecStatus.NO_POWER) {
                this.rate = (int) Math.round(this.spent / 20.0);
            }
            this.spent = 0;
            this.pace = this.dug;
            this.dug = 0;
            this.window = 0;
        }
        this.setStatus(status);
        this.showLamp(level, pos);
        if (this.lastDug != null) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.lastState), this.lastDug.getX() + 0.5, this.lastDug.getY() + 0.5,
                    this.lastDug.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
            // and heard there, the block's own break a little lower and softer, every fourth tick at most: a digging
            // Quarry was silent where it dug, its rasp heard only at the machine
            if (level.getGameTime() - this.heardAt >= HEARD_EVERY) {
                this.heardAt = level.getGameTime();
                BlockSoundSet sound = this.lastState.getSounds(level);
                BlockSounds.play(level, null, this.lastDug, sound.breakSound(), SoundSource.BLOCKS, (sound.volume() + 1.0F) / 4.0F, sound.pitch() * 0.8F);
            }
            this.lastDug = null;
        }
    }

    private TecStatus decide(ServerLevel level, BlockPos pos) {
        long active = this.chosen & ~this.done;
        if (this.chosen == 0 || active == 0) {
            this.finished();
            this.stop(level, pos);
            return this.chosen == 0 ? TecStatus.NO_CHUNKS : TecStatus.CLEARED;
        }
        if (!this.started) {
            this.stop(level, pos);
            return this.energyStored() <= 0 ? TecStatus.NO_POWER : TecStatus.READY;
        }
        if (!this.redstoneAllows()) {
            this.stop(level, pos);
            return TecStatus.REDSTONE;
        }
        if (this.letGo) {
            // its chunks let go while it waited: taken again only once it can go on, else it says what it still waits for
            if (!this.mayGoOn()) {
                this.stop(level, pos);
                if (this.buffer.size() > GO_ON_HOLDING) {
                    return this.outputFound(level, pos) ? TecStatus.OUTPUT_BLOCKED : TecStatus.NO_OUTPUT;
                }
                return TecStatus.NO_POWER;
            }
            this.goOn();
            this.setChanged();
        }
        this.reconcile(level, pos, this.wanted(pos, active & ~this.denied));
        if (this.buffer.size() >= BUFFER_STACKS) {
            return this.outputFound(level, pos) ? TecStatus.OUTPUT_BLOCKED : TecStatus.NO_OUTPUT;
        }
        if ((active & ~this.denied) == 0) {
            // every chunk left is one its owner may not dig: asked again now and then, a claim may be given up. Before its
            // tops are read: a denied chunk nobody keeps loaded is never read, and it said Quarrying for ever, keeping its
            // own chunk (r21 review, T10-3)
            if (level.getGameTime() % 100 == 0) {
                this.askClaims(level);
                if ((active & ~this.denied) != 0) {
                    this.active = 0; // their tops read again
                }
            }
            this.stop(level, pos);
            return TecStatus.CLAIMED;
        }
        if (active != this.active && !this.rescope(level, active)) {
            return TecStatus.QUARRYING; // its new chunks still loading
        }
        this.recount(level);
        double speed = this.speed();
        this.budget = Math.min(this.budget + speed, Math.max(1.0, speed));
        TecStatus status = this.work(level);
        if (this.layer != NOT_STARTED && this.layer < this.grid().floor()) {
            this.done |= this.active & ~this.denied;
            // its chunks dug to the world's floor: "Rock Bottom" for its owner - owed till they are on, if they are away
            // (it was lost: r21 round 3, T2-5)
            this.rockBottomOwed = true;
            this.payRockBottom(level);
            this.layer = NOT_STARTED;
            this.setChanged();
            this.stop(level, pos);
            return TecStatus.CLEARED;
        }
        return status;
    }

    /** Stops: its tickets let go, its own chunk's too. */
    private void stop(ServerLevel level, BlockPos pos) {
        this.reconcile(level, pos, new LongOpenHashSet());
    }

    /**
     * Counts the ticks it has stood started, waiting on power or on room for what it digs, with nothing dug (a block dug,
     * a liquid taken out or walled off, counts it afresh); at {@link #LET_GO_AFTER} its chunks are let go, its own among
     * them, until it can go on ({@link #mayGoOn}). Waiting is no work to keep chunks loaded for: a Quarry with one FE in
     * it, or its chest full, kept 49 chunks loaded for as long as it stood.
     */
    private void waitOrLetGo(ServerLevel level, BlockPos pos, TecStatus status, boolean worked) {
        boolean waiting = status == TecStatus.NO_POWER || status == TecStatus.NO_OUTPUT || status == TecStatus.OUTPUT_BLOCKED;
        if (!this.started || this.letGo || worked || !waiting) {
            this.waited = 0;
            return;
        }
        if (++this.waited < LET_GO_AFTER) {
            return;
        }
        this.waited = 0;
        this.letGo = true;
        // a second's digging of the block it came to (stone, before it has come to any), within its store
        int block = this.blockCost > 0 ? this.blockCost : this.cost(Blocks.STONE.defaultBlockState().getDestroySpeed(level, pos));
        this.goOnAt = (int) Math.min(CAPACITY, (long) Math.ceil(this.speed() * GO_ON_TICKS) * block);
        this.stop(level, pos);
        this.setChanged();
    }

    /**
     * Its chunks let go, whether it can go on: what it holds back down to {@link #GO_ON_HOLDING} stacks, and the power for a
     * second's digging stored - so neither a hopper letting a chest out a stack at a time nor a trickle of power has it
     * take its 49 chunks and drop them again every few seconds.
     */
    private boolean mayGoOn() {
        return this.buffer.size() <= GO_ON_HOLDING && this.energyStored() >= this.goOnAt;
    }

    /**
     * The chosen chunks changed: the new ones' tops read (their chunks loaded first, a tick or two after their tickets),
     * and the layer started over from the highest - the chunks dug already are air there, passed over at once. Whether it
     * could.
     */
    private boolean rescope(ServerLevel level, long now) {
        Grid grid = this.grid();
        if (this.resumed) {
            this.resumed = false;
            if (this.resumedFor == now) {
                this.active = now;
                this.askClaims(level);
                return true;
            }
            // its map changed before it was saved: the chunks it worked then, and on as without a load
            this.active = this.resumedFor;
        }
        // a job begun afresh (the last one finished, or it was just loaded) reads every chunk's top
        long added = this.layer == NOT_STARTED ? now : now & ~this.active;
        int top = NOT_STARTED;
        for (int cell = 0; cell < CELLS; cell++) {
            if ((added >>> cell & 1L) == 0) {
                continue;
            }
            if (grid.top() != null) {
                top = Math.max(top, grid.top());
                if (!this.testPassesAir) {
                    continue;
                }
            } else {
                LevelChunk chunk = level.getChunkSource().getChunkNow(grid.minX(cell) >> 4, grid.minZ(cell) >> 4);
                if (chunk == null) {
                    return false;
                }
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        top = Math.max(top, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
                    }
                }
            }
            // a chunk on the area's edge from as high as the land beside it outside, so a cave's mouth above its own
            // top is stopped too (as the Large Quarry's)
            if (this.touchesOutside(cell)) {
                int outside = this.outsideTop(level, grid, cell);
                if (outside == NOT_IN_YET) {
                    return false;
                }
                top = Math.max(top, outside);
            }
        }
        if (top != NOT_STARTED) {
            this.layer = this.layer == NOT_STARTED ? top : Math.max(this.layer, top);
        }
        this.active = now;
        if (this.layer == NOT_STARTED) {
            return true; // nothing to dig in them
        }
        this.phase = 0;
        this.at = 0;
        this.step = 0;
        this.askClaims(level);
        this.setChanged();
        return true;
    }

    /**
     * Asks, as its owner, whether each chunk it works may be broken into: at the middle of the layer it is starting on, so
     * a claim with a floor or a ceiling is honoured too. The answers are Nookworks' DrawRights', kept a while.
     */
    private void askClaims(ServerLevel level) {
        Grid grid = this.grid();
        long denied = 0;
        for (int cell : this.activeCells()) {
            int y = this.layer == NOT_STARTED ? this.worldPosition.getY() : this.layer;
            BlockPos ask = new BlockPos(grid.minX(cell) + grid.size() / 2, y, grid.minZ(cell) + grid.size() / 2);
            if (!this.drawRights().couldBreak(level, this.worldPosition, ask, this.owner)) {
                denied |= 1L << cell;
            }
        }
        this.denied = denied;
    }

    /** What a layer's pass found to do at a place. */
    private enum Step {
        PASSED, DUG, OUT_OF_TIME, OUT_OF_POWER
    }

    /** A tick's work: places looked at until its blocks for the tick are dug, its power runs short, or it has looked enough. */
    private TecStatus work(ServerLevel level) {
        Grid grid = this.grid();
        List<Integer> cells = this.activeCells();
        int scans = 0;
        while (scans < SCAN_CAP) {
            if (this.layer < grid.floor()) {
                return TecStatus.QUARRYING;
            }
            if (this.at >= cells.size()) {
                if (this.phase == 0) {
                    this.phase = 1;
                } else {
                    this.phase = 0;
                    this.layer--;
                    if (this.layer >= grid.floor()) {
                        this.askClaims(level);
                    }
                }
                this.at = 0;
                this.step = 0;
                continue;
            }
            int cell = cells.get(this.at);
            boolean denied = (this.denied >>> cell & 1L) != 0;
            if (!denied && grid.size() == 16 && level.getChunkSource().getChunkNow(grid.minX(cell) >> 4, grid.minZ(cell) >> 4) == null) {
                // its chunk not in yet (a Quarry loaded mid-job goes on before its tickets have brought them in): waited
                // for, never read here - a block looked at in a chunk not loaded loads it at once, on the server's thread
                return TecStatus.QUARRYING;
            }
            if (!denied && this.step == 0 && this.phase == 0) {
                this.takeEntities(level, grid, cell);
            }
            if (denied || this.step == 0 && this.emptyLayer(level, grid, cell)) {
                if (!denied && this.phase == 0 && this.touchesOutside(cell)) {
                    // only air here, passed over - but for its rim on the area's edge, where a cave's mouth or a liquid
                    // may lie against it outside (beside a big cave, or over its own top under higher land)
                    Step walled = this.wallRim(level, grid, cell);
                    scans += 4 * grid.size();
                    if (walled == Step.OUT_OF_TIME) {
                        return TecStatus.QUARRYING;
                    }
                    if (walled == Step.OUT_OF_POWER) {
                        return TecStatus.NO_POWER;
                    }
                }
                this.at++;
                this.step = 0;
                scans++;
                continue;
            }
            scans++;
            Step done = this.clear(level, grid, cell, grid.pos(cell, this.step, this.layer), this.phase == 0);
            if (done == Step.OUT_OF_TIME) {
                return TecStatus.QUARRYING;
            }
            if (done == Step.OUT_OF_POWER) {
                return TecStatus.NO_POWER;
            }
            if (++this.step >= grid.area()) {
                this.at++;
                this.step = 0;
            }
            if (this.buffer.size() >= BUFFER_STACKS) {
                return TecStatus.QUARRYING;
            }
        }
        return TecStatus.QUARRYING;
    }

    /**
     * Whether cell {@code cell}'s layer is all air, by its chunk's section (in play): passed over in one look. A test's
     * grid passes over none, unless it asks to ({@link #passOverAirForTest}): then a layer of air, looked at block by block.
     */
    private boolean emptyLayer(ServerLevel level, Grid grid, int cell) {
        if (this.testGrid != null) {
            if (!this.testPassesAir) {
                return false;
            }
            for (int step = 0; step < grid.area(); step++) {
                if (!level.getBlockState(grid.pos(cell, step, this.layer)).isAir()) {
                    return false;
                }
            }
            return true;
        }
        if (grid.size() != 16) {
            return false;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(grid.minX(cell) >> 4, grid.minZ(cell) >> 4);
        if (chunk == null) {
            return false;
        }
        int index = chunk.getSectionIndex(this.layer);
        return index < 0 || index >= chunk.getSectionsCount() || chunk.getSection(index).hasOnlyAir();
    }

    /**
     * Whether {@code pos} is its own block, or what serves it beside it - its chest, its battery or cable, which may stand in
     * the next chunk when it stands at its own chunk's edge ({@link Quarries#serves}): those are never dug (r21 review,
     * T10-4: it dug its chest and cable away).
     */
    private boolean ownOrBeside(Level level, BlockPos pos) {
        return pos.equals(this.worldPosition) || Quarries.serves(level, this.worldPosition, pos);
    }

    /**
     * One place of a layer: in its first pass ({@code liquids}) the liquid just outside the area beside it walled off and
     * a liquid in it taken out; in its second, whatever is there dug. Bedrock and what else no tool breaks is passed, and
     * its own block; so is a block its owner may not break, asked of it alone as its owner breaking it (Nookworks'
     * Permission): a chunk is let in by what is asked at its middle ({@link #askClaims}, for the map), but a claim's
     * corner, spawn protection's edge or a Storage Barrel too full to break may stand anywhere in it.
     */
    private Step clear(ServerLevel level, Grid grid, int cell, BlockPos pos, boolean liquids) {
        if (this.ownOrBeside(level, pos)) {
            return Step.PASSED;
        }
        if (liquids) {
            Step walled = this.wallOff(level, grid, pos);
            if (walled != Step.PASSED) {
                return walled;
            }
        }
        BlockState state = level.getBlockState(pos);
        if (liquids ? state.getFluidState().isEmpty() : state.isAir()) {
            return Step.PASSED;
        }
        BlockState into = Blocks.AIR.defaultBlockState();
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || NotDug.leaves(state)) {
            return Step.PASSED;
        }
        boolean liquid = state.getBlock() instanceof LiquidBlock;
        int cost = state.isAir() || liquid ? LIQUID_FE : this.cost(hardness);
        if (!state.isAir() && !liquid) {
            this.blockCost = cost; // a liquid's two FE say nothing of what the blocks after it want
        }
        if (this.budget < 1) {
            return Step.OUT_OF_TIME;
        }
        if (this.energyStored() < cost) {
            this.rate = cost;
            return Step.OUT_OF_POWER;
        }
        // Asked only once it has the time and the power to dig the block: each question is a break event other mods hear
        // (a logging mod), and one asked first was asked again the next tick - every tick, while it stood unpowered. A
        // protected block is counted in the dig pass alone, as a liquid or a waterlogged block comes to both passes.
        // A Ropeway Station comes down whole, its foot with its frame: every block of it is asked, as by hand and by the
        // Large Quarry (a claim divided by height may hold its foot alone; the reviews of 2026-12-05 and 2026-12-14).
        if (this.owner != null && (!Permission.mayBreak(level, pos, Permission.actor(level, this.owner))
                || !dev.nooktech.ropeway.RopewayStationBlock.mayBreakWhole(level, pos, state, Permission.actor(level, this.owner), pos))) {
            if (!liquids) {
                this.protectedLeft++;
            }
            return Step.PASSED;
        }
        // its power paid, its drops taken and the block counted only once it is gone: a change the level refuses leaves
        // the block and costs nothing, as the Large Quarry's (the review of 2026-12-26: it paid, took in the drops of a
        // block that stood - or was gone already, by another hand on the break event - and counted it dug)
        if (!this.dig(level, pos, state, into, !state.isAir() && !liquid)) {
            return Step.PASSED;
        }
        this.budget--;
        this.addEnergy(-cost);
        this.spent += cost;
        this.dug++;
        if (!state.isAir() && !liquid) { // a block dug, its owner's (a liquid taken out is none)
            dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.BLOCKS_QUARRIED, 1);
            dev.nooktech.advancement.TecWorks.worked(level, this.owner(), dev.nooktech.advancement.TecWorks.Kind.QUARRY);
        }
        if (this.left[cell] > 0) {
            this.left[cell]--;
        }
        return Step.DUG;
    }

    /**
     * Breaks {@code state} at {@code pos} as a player with its pickaxe would, its drops (and what spills out of it or
     * breaks beside it as it goes) taken in; {@code into} set in its place. False where the level refuses the change:
     * the block is left as it is, and nothing is taken in for it.
     */
    private boolean dig(ServerLevel level, BlockPos pos, BlockState state, BlockState into, boolean drops) {
        if (drops && state.getBlock() instanceof dev.nooktech.ropeway.RopewayStationBlock
                && state.getValue(dev.nooktech.ropeway.RopewayStationBlock.PART) > 0) {
            // a Ropeway Station's frame dug, its foot - which keeps its slots, power and cable, and drops the station - comes
            // with it now: left to break itself a tick later, all that fell into the hole (r21 review, X02-2)
            BlockPos foot = pos.below(state.getValue(dev.nooktech.ropeway.RopewayStationBlock.PART));
            BlockState footState = level.getBlockState(foot);
            if (footState.is(state.getBlock())
                    && this.dig(level, foot, footState, level.getFluidState(foot).createLegacyBlock(), true)
                    && !level.getBlockState(pos).is(state.getBlock())) {
                // its frame went with its foot, in the foot's own change: this block of it is dug. Asked to change
                // again - air into air - the level says no, which is no refusal
                this.lastDug = pos.immutable();
                this.lastState = state;
                return true;
            }
        }
        BlockEntity entity = level.getBlockEntity(pos);
        List<ItemStack> got = new ArrayList<>();
        if (drops) {
            got.addAll(Block.getDrops(state, level, pos, entity, Permission.actor(level, this.owner), this.tool(level)));
        }
        // What spills as it goes is taken in, not left lying in the hole: a chest's contents, and what breaks beside it
        // for want of it - a door's or a Large Battery's lower half (the upper is dug first, and drops nothing), a torch
        // or a ladder on it (the 2026-10-29 review). Whatever comes loose round it while it is set: new since just before.
        AABB round = new AABB(pos).inflate(1.5);
        java.util.Set<ItemEntity> before = new java.util.HashSet<>(level.getEntitiesOfClass(ItemEntity.class, round));
        if (!level.setBlock(pos, into, Block.UPDATE_ALL)) {
            return false;
        }
        for (ItemEntity spilled : level.getEntitiesOfClass(ItemEntity.class, round, e -> e.isAlive() && !before.contains(e))) {
            got.add(spilled.getItem().copy());
            spilled.discard();
        }
        // and what a Storage Barrel holds past the stacks it spills at once, still to come out over the next ticks: it fell
        // down the pit (r21 review, T10-1; Nookworks' StorageSpill#takePending)
        got.addAll(dev.nookworks.storage.StorageSpill.takePending(level, pos));
        got.forEach(this::take);
        if (drops) {
            this.lastDug = pos.immutable();
            this.lastState = state;
        }
        this.setChanged();
        return true;
    }

    /**
     * Walls off the liquid lying against {@code pos} from outside the chunks it clears, so none runs into the hole: a
     * liquid there (source or flowing, water, lava or any other) becomes cobblestone - stone with a Cutting Unit,
     * netherrack in the Nether, end stone in the End ({@link #sealState}) - a waterlogged block outside has its
     * water let out instead (the block kept). Nothing is set inside the area - the hole is left clean (DECISIONS). A cell
     * its owner may not break (a claim, spawn protection) is left alone. {@link Step#PASSED} when every side is done.
     * <p>
     * A cave's mouth there is stopped with its seal too, the same one cell outside, as the Large Quarry stops it
     * ({@link LargeQuarryBlockEntity#mouth}: an opening under the natural ground of its column, so the open air over the
     * rim, under a tree and under anything built is left) - the user, 2026-12-22: 「クァーリーの件はそれでいいよ」, of a pit
     * that flooded after it was dug: a spring in the Quarry's own chunk, which is never dug, ran out by a small cave in the
     * pit's wall that was only air while its layer was walled. Liquid that has not moved yet, or has not come that far,
     * cannot run in by a mouth stopped.
     * <p>
     * What stands in a mouth and is no wall to a liquid - a torch, a mushroom, a cobweb: what the game's liquids wash
     * away ({@link LargeQuarryBlockEntity#washedAway}) - is dug as any block is, its drops taken in, and the mouth
     * stopped (the user, 2026-12-22: 「いいよ、ふさいで」); it costs what any mouth costs.
     */
    private Step wallOff(ServerLevel level, Grid grid, BlockPos pos) {
        BlockState seal = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(side);
            if (this.inArea(grid, next.getX(), next.getZ()) || !level.isLoaded(next)) {
                continue;
            }
            BlockState state = level.getBlockState(next);
            BlockState into;
            boolean taken = false;
            if (state.getFluidState().isEmpty()) {
                if (!level.getWorldBorder().isWithinBounds(next) || !LargeQuarryBlockEntity.mouth(level, next, state)) {
                    continue;
                }
                if (seal == null) {
                    seal = this.sealState();
                }
                into = seal;
                taken = LargeQuarryBlockEntity.takenFromMouth(state);
            } else if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
                into = state.setValue(BlockStateProperties.WATERLOGGED, false);
            } else if (state.getDestroySpeed(level, next) >= 0 && !state.hasBlockEntity()) {
                if (seal == null) {
                    seal = this.sealState();
                }
                into = seal;
            } else {
                continue;
            }
            if (!this.drawRights().couldBreak(level, this.worldPosition, next, this.owner) || taken && this.ownOrBeside(level, next)) {
                continue;
            }
            // its seal is a block placed: asked as a placing too, as the Large Quarry's is, so a claim that forbids only
            // placing keeps its liquid (the review of 2026-12-14)
            if (into == seal && !Permission.mayPlace(level, next, side, Permission.actor(level, this.owner), into)) {
                continue;
            }
            if (this.budget < 1) {
                return Step.OUT_OF_TIME;
            }
            if (this.energyStored() < LIQUID_FE) {
                this.rate = LIQUID_FE;
                return Step.OUT_OF_POWER;
            }
            // what stands in the mouth broken as a block dug is, asked of its owner as one is (once there is the time and
            // the power: each question is a break event other mods hear)
            if (taken && this.owner != null && !Permission.mayBreak(level, next, Permission.actor(level, this.owner))) {
                continue;
            }
            // paid only once its seal is set, as the Large Quarry's: a change refused leaves the place and costs nothing
            if (!(taken ? this.dig(level, next, state, into, true) : level.setBlock(next, into, Block.UPDATE_ALL))) {
                continue;
            }
            this.budget--;
            this.addEnergy(-LIQUID_FE);
            this.spent += LIQUID_FE;
            this.setChanged();
        }
        return Step.PASSED;
    }

    /**
     * A layer of only air in a cell on the area's edge: the places along the cell's sides looked at as {@link #wallOff}
     * looks at any, so what lies against it outside - a cave's mouth beside a big cave, or in higher land over the cell's
     * own top, a liquid - is stopped all the same. Begun again from its first place when its time or power ran out: what
     * is stopped already is passed.
     */
    private Step wallRim(ServerLevel level, Grid grid, int cell) {
        int size = grid.size();
        for (int step = 0; step < grid.area(); step++) {
            int x = step % size;
            int z = step / size;
            if (x != 0 && z != 0 && x != size - 1 && z != size - 1) {
                continue;
            }
            Step walled = this.wallOff(level, grid, grid.pos(cell, step, this.layer));
            if (walled != Step.PASSED) {
                return walled;
            }
        }
        return Step.PASSED;
    }

    /** Whether cell {@code cell} has outside the area on a side: the map's edge, its own chunk, one not chosen or denied. */
    private boolean touchesOutside(int cell) {
        int column = cell % SIDE;
        int row = cell / SIDE;
        return !this.clears(column - 1, row) || !this.clears(column + 1, row) || !this.clears(column, row - 1) || !this.clears(column, row + 1);
    }

    /** Whether the cell at {@code column}, {@code row} of the map is one it clears: on the map, chosen (done or not), not denied. */
    private boolean clears(int column, int row) {
        return column >= 0 && row >= 0 && column < SIDE && row < SIDE && ((this.chosen & ~this.denied) >>> row * SIDE + column & 1L) != 0;
    }

    /**
     * The highest land in the columns just outside cell {@code cell} on the area's sides, where loaded; {@link #NOT_STARTED}
     * for none. {@link #NOT_IN_YET} while a chunk there is on its way in - beside a chunk whose ticket was just taken it
     * counts as loaded before it is - so it is waited for as the chunks it digs are, never read here: a block or a height
     * asked of it then holds the server's thread until it has come (the 2026-12-22 reading of this change).
     */
    private int outsideTop(ServerLevel level, Grid grid, int cell) {
        int top = NOT_STARTED;
        int minX = grid.minX(cell);
        int minZ = grid.minZ(cell);
        int size = grid.size();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < size; i++) {
            int[][] beside = {{minX - 1, minZ + i}, {minX + size, minZ + i}, {minX + i, minZ - 1}, {minX + i, minZ + size}};
            for (int[] side : beside) {
                if (this.inArea(grid, side[0], side[1]) || !level.isLoaded(at.set(side[0], level.getMinY(), side[1]))) {
                    continue;
                }
                LevelChunk chunk = level.getChunkSource().getChunkNow(side[0] >> 4, side[1] >> 4);
                if (chunk == null) {
                    return NOT_IN_YET;
                }
                top = Math.max(top, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, side[0] & 15, side[1] & 15));
            }
        }
        return top;
    }

    /**
     * Takes the containers and decorations that are entities in cell {@code cell} at its layer (and a little over, where
     * what fell in comes to rest) as a player breaking them would: a chest or hopper minecart, a chest boat (with nobody
     * in it) broken, its contents and itself taken in; item frames and paintings hung on a block of the area, armor
     * stands, the same. What they drop is swept up as a block entity's spill is in {@link #dig}. An item frame no blow
     * takes down - a fixed one, as a structure's are, or an invulnerable one - is taken in all the same
     * ({@link #takeFrame}). Other invulnerable ones and a marker stand are left; so is one where its owner may not break
     * a block (asked at the place it hangs or stands in, as {@link #clear} asks of a block).
     */
    private void takeEntities(ServerLevel level, Grid grid, int cell) {
        AABB box = new AABB(grid.minX(cell), this.layer, grid.minZ(cell), grid.minX(cell) + grid.size(), this.layer + 3, grid.minZ(cell) + grid.size());
        List<Entity> found = level.getEntities((Entity) null, box, entity -> entity.isAlive() && (entity instanceof ItemFrame
                || !entity.isInvulnerable() && (entity instanceof VehicleEntity && entity instanceof ContainerEntity && !entity.isVehicle()
                        || entity instanceof HangingEntity || entity instanceof ArmorStand stand && !stand.isMarker() || entity instanceof RopeKnotEntity)));
        for (Entity entity : found) {
            // a Nookworks rope's or chain's knot on a post: struck now, its spans come down at the post with the post's own
            // drops - left to notice the post gone, it dropped them a moment later, into the pit (r21 review, T10-2)
            BlockPos at = entity instanceof HangingEntity hanging ? hanging.getPos().relative(hanging.getDirection().getOpposite())
                    : entity instanceof RopeKnotEntity knot ? knot.getPos() : entity.blockPosition();
            if (!this.inArea(grid, at.getX(), at.getZ())) {
                continue; // hung on a wall outside, or standing beside the area
            }
            BlockPos in = entity instanceof HangingEntity hanging ? hanging.getPos() : entity instanceof RopeKnotEntity knot ? knot.getPos()
                    : entity.blockPosition();
            if (this.owner != null && !Permission.mayBreak(level, in, Permission.actor(level, this.owner))) {
                continue;
            }
            AABB spill = entity.getBoundingBox().inflate(1.5);
            if (entity instanceof ArmorStand stand) {
                ItemStack item = new ItemStack(Items.ARMOR_STAND);
                item.set(DataComponents.CUSTOM_NAME, stand.getCustomName());
                this.take(item);
                for (EquipmentSlot slot : EquipmentSlot.VALUES) {
                    this.take(stand.getItemBySlot(slot).copy());
                    stand.setItemSlot(slot, ItemStack.EMPTY);
                }
                stand.discard();
            } else {
                DamageSource blow = level.damageSources().generic();
                // a framed item comes out with the first blow, the frame with the second; a vehicle goes at once
                for (int i = 0; i < 2 && entity.isAlive(); i++) {
                    entity.hurtServer(level, blow, entity instanceof VehicleEntity ? 1000.0F : 1.0F);
                }
                if (entity.isAlive() && entity instanceof ItemFrame frame) {
                    takeFrame(level, frame, this::take);
                }
                if (entity.isAlive()) {
                    continue;
                }
            }
            for (ItemEntity spilled : level.getEntitiesOfClass(ItemEntity.class, spill, e -> e.isAlive() && e.tickCount == 0)) {
                this.take(spilled.getItem().copy());
                spilled.discard();
            }
            this.setChanged();
        }
    }

    /**
     * An item frame no blow takes down - fixed (a structure's, a map maker's) or invulnerable - taken in all the same,
     * with what it shows: left, a fixed one hung in the air for good over the pit once the block behind it was dug (the
     * user, 2026-11-19, of the frames of a ruin it had dug: 「固定された額縁もきれいに回収できる方が良いと思います」). Taken as a
     * frame that is neither would drop: itself as its own item (a glowing or a Nookworks frame's too), what it shows by
     * its drop chance, a map taken off its map first, and nothing where the world's rules keep entities from dropping.
     * The Large Quarry's too.
     */
    static void takeFrame(ServerLevel level, ItemFrame frame, java.util.function.Consumer<ItemStack> take) {
        ItemStack shown = frame.getItem().copy();
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        frame.saveWithoutId(saved);
        float chance = saved.buildResult().getFloatOr("ItemDropChance", 1.0F);
        frame.playSound(frame.getBreakSound(), 1.0F, 1.0F);
        frame.kill(level); // showing its item still: a framed map is taken off its map as it goes
        frame.setItem(ItemStack.EMPTY, true);
        if (!level.getGameRules().get(GameRules.ENTITY_DROPS)) {
            return;
        }
        take.accept(frame.getPickResult()); // emptied, the frame's own item
        if (!shown.isEmpty() && level.getRandom().nextFloat() < chance) {
            take.accept(shown);
        }
    }

    /** Whether the column at ({@code x}, {@code z}) is in the chunks it clears: chosen (done or not), not denied. */
    private boolean inArea(Grid grid, int x, int z) {
        int cell = grid.cellAt(x, z);
        return cell >= 0 && ((this.chosen & ~this.denied) >>> cell & 1L) != 0;
    }

    /** Into its store, unless its discard filter marks it to void. */
    private void take(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        for (int i = 0; i < DISCARDS; i++) {
            if (ItemStack.isSameItem(this.discard.getItem(i), stack)) {
                return;
            }
        }
        for (ItemStack held : this.buffer) {
            if (ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < held.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(move);
                stack.shrink(move);
                if (stack.isEmpty()) {
                    return;
                }
            }
        }
        this.buffer.add(stack.copy());
    }

    /**
     * What it holds that its discard filter marks, voided: the filter is for what it holds as for what it digs (the user,
     * 2026-12-22: cobblestone marked once its chest had filled, the eighteen stacks it held came out all the same, and the
     * filter looked broken). As the filter changes, and as it is loaded.
     */
    private void voidMarked() {
        this.buffer.removeIf(this::discards);
    }

    /** How many items it holds back for want of room. */
    public int heldItems() {
        int items = 0;
        for (ItemStack held : this.buffer) {
            items += held.getCount();
        }
        return items;
    }

    /**
     * How many of them it could not hand on: none while a redstone signal holds what it dug - that is not for want of
     * room, which is what the line under "Done" tells of (the review of 2026-12-22).
     */
    public int unsent() {
        return this.holdsOutput() ? 0 : this.heldItems();
    }

    /**
     * Under "Done", for its screen and Jade: what it still holds, dug and not handed on (the user, 2026-12-22: it said
     * Done over 584 dirt it never gave up); null with nothing held or any other status.
     */
    public static @Nullable Component stillHolds(TecStatus status, long held) {
        return status == TecStatus.CLEARED && held > 0 ? Component.translatable("gui.nooktech.quarry.still_holds", TecText.number(held)) : null;
    }

    /** Whether {@code stack} is marked in its discard filter. */
    public boolean discards(ItemStack stack) {
        for (int i = 0; i < DISCARDS; i++) {
            if (ItemStack.isSameItem(this.discard.getItem(i), stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * What it holds back, handed on: below, then at its sides; with nothing moved, again a hopper's beat later. Stopped
     * by redstone it hands nothing on (Nookworks' next db2bc0ab: a stopped machine holds what it has made).
     */
    private void flush(ServerLevel level, BlockPos pos) {
        if (this.buffer.isEmpty() || level.getGameTime() < this.retryAt || this.holdsOutput()) {
            return;
        }
        boolean moved = false;
        for (Direction side : OUTPUTS) {
            if (this.buffer.isEmpty()) {
                break;
            }
            var handler = outputAt(level, pos, side);
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < this.buffer.size(); i++) {
                ItemStack held = this.buffer.get(i);
                ItemStack rest = ItemUtil.insertItemReturnRemaining(handler, held.copy(), false, null);
                if (rest.getCount() != held.getCount()) {
                    moved = true;
                    this.buffer.set(i, rest);
                }
            }
            this.buffer.removeIf(ItemStack::isEmpty);
        }
        this.retryAt = moved ? 0 : level.getGameTime() + BEAT;
        if (moved) {
            this.setChanged();
        }
    }

    private boolean outputFound(ServerLevel level, BlockPos pos) {
        for (Direction side : OUTPUTS) {
            if (outputAt(level, pos, side) != null) {
                return true;
            }
        }
        return false;
    }

    /** What takes items at {@code side} of it: a block, or with none a chest minecart or boat there, as a hopper fills one. */
    private static @Nullable ResourceHandler<ItemResource> outputAt(ServerLevel level, BlockPos pos, Direction side) {
        var handler = level.getCapability(Capabilities.Item.BLOCK, pos.relative(side), side.getOpposite());
        return handler != null ? handler : CartContainers.at(level, pos.relative(side), side.getOpposite());
    }

    /** What it holds back for want of room, as copies. */
    public List<ItemStack> held() {
        return this.buffer.stream().map(ItemStack::copy).toList();
    }

    /**
     * A comparator reads what it holds back for want of room: 0 with nothing held, 1 to 15 as its store fills toward the
     * {@link #BUFFER_STACKS} stacks at which it stops digging - so a comparator can tell a Quarry is waiting on its chest.
     * Its unit and gear are not read, as no machine's fittings are.
     */
    @Override
    public int comparatorSignal() {
        return this.buffer.isEmpty() ? 0 : Math.min(15, 1 + 14 * this.buffer.size() / BUFFER_STACKS);
    }

    /** Blocks left standing in this job so far because its owner may not break them. */
    public int protectedLeft() {
        return this.protectedLeft;
    }

    /**
     * Counts again, one chunk at a time, the blocks it has left to dig - at once for a chunk not counted yet, else in
     * turn every {@link #RECOUNT_EVERY} ticks (sand fallen in, a wall set); between, each block dug takes one off.
     */
    private void recount(ServerLevel level) {
        if (this.layer == NOT_STARTED) {
            return;
        }
        List<Integer> cells = this.activeCells();
        for (int cell : cells) {
            if (this.left[cell] < 0) {
                this.left[cell] = this.count(level, cell);
                return;
            }
        }
        if (!cells.isEmpty() && level.getGameTime() % RECOUNT_EVERY == 0) {
            int cell = cells.get(this.recountAt++ % cells.size());
            this.left[cell] = this.count(level, cell);
        }
    }

    /** The blocks to dig in cell {@code cell} at and under its layer: whole sections by their palettes, its own place by place. */
    private int count(ServerLevel level, int cell) {
        Grid grid = this.grid();
        int top = this.layer;
        if (grid.size() == 16) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(grid.minX(cell) >> 4, grid.minZ(cell) >> 4);
            if (chunk == null) {
                return -1;
            }
            int count = 0;
            int topIndex = chunk.getSectionIndex(top);
            for (int index = 0; index < Math.min(topIndex, chunk.getSectionsCount()); index++) {
                LevelChunkSection section = chunk.getSection(index);
                if (section.hasOnlyAir()) {
                    continue;
                }
                int[] found = new int[1];
                section.getStates().count((state, n) -> {
                    if (diggable(level, state)) {
                        found[0] += n;
                    }
                });
                count += found[0];
            }
            int base = chunk.getSectionYFromSectionIndex(Math.max(0, topIndex)) << 4;
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int y = Math.max(base, grid.floor()); y <= top && topIndex >= 0 && topIndex < chunk.getSectionsCount(); y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        if (diggable(level, chunk.getBlockState(at.set(grid.minX(cell) + x, y, grid.minZ(cell) + z)))) {
                            count++;
                        }
                    }
                }
            }
            return count;
        }
        int count = 0;
        for (int y = grid.floor(); y <= top; y++) {
            for (int step = 0; step < grid.area(); step++) {
                BlockPos pos = grid.pos(cell, step, y);
                if (!this.ownOrBeside(level, pos) && diggable(level, level.getBlockState(pos))) {
                    count++;
                }
            }
        }
        return count;
    }

    private static boolean diggable(ServerLevel level, BlockState state) {
        return !state.isAir() && (state.getDestroySpeed(level, BlockPos.ZERO) >= 0 || !state.getFluidState().isEmpty());
    }

    // ---------------------------------------------------------------- tickets

    /** The chunks it keeps while it works: its own (so it goes on ticking with nobody near) and those it digs. */
    private LongSet wanted(BlockPos pos, long cells) {
        LongSet wanted = new LongOpenHashSet();
        wanted.add(ChunkPos.pack(pos));
        Grid grid = this.grid();
        for (int cell = 0; cell < CELLS; cell++) {
            if ((cells >>> cell & 1L) != 0) {
                int x0 = grid.minX(cell);
                int z0 = grid.minZ(cell);
                int x1 = x0 + grid.size() - 1;
                int z1 = z0 + grid.size() - 1;
                wanted.add(ChunkPos.pack(x0 >> 4, z0 >> 4));
                wanted.add(ChunkPos.pack(x1 >> 4, z0 >> 4));
                wanted.add(ChunkPos.pack(x0 >> 4, z1 >> 4));
                wanted.add(ChunkPos.pack(x1 >> 4, z1 >> 4));
            }
        }
        return wanted;
    }

    private void reconcile(ServerLevel level, BlockPos pos, LongSet wanted) {
        if (this.granted.equals(wanted)) {
            return;
        }
        for (long chunk : this.granted) {
            if (!wanted.contains(chunk)) {
                Quarries.TICKETS.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
            }
        }
        for (long chunk : wanted) {
            if (!this.granted.contains(chunk)) {
                Quarries.TICKETS.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true, false);
            }
        }
        this.granted.clear();
        this.granted.addAll(wanted);
    }

    /** The tickets the world's save held for it as it opened (Quarries): kept or let go of on its next tick. */
    void adopt(LongSet chunks) {
        this.granted.addAll(chunks);
    }

    /** Whether it holds a ticket on {@code chunk} now. */
    public boolean keeps(ChunkPos chunk) {
        return this.granted.contains(chunk.pack());
    }

    // ---------------------------------------------------------------- screen, Jade, saving

    @Override
    public void openScreen(Player player) {
        QuarryMenu.open(player, this);
    }

    @Override
    public int guiEnergyRate() {
        return this.rate;
    }

    /** Its pace: the blocks it dug over the last second. */
    @Override
    public int guiExtra() {
        return this.pace;
    }

    /** Blocks it dug over the last second. */
    public int pace() {
        return this.pace;
    }

    /**
     * What it waits for with its chunks let go, said under its status (Jade, and its screen's status on hover): the power
     * it takes them again with, or room for what it digs. Null while it holds them, or waits on something else (redstone).
     * Safe on either side: the screen gives what its menu was sent.
     */
    public static @Nullable Component letGoLine(boolean letGo, TecStatus status, int goOnAt) {
        if (!letGo) {
            return null;
        }
        return switch (status) {
            case NO_POWER -> Component.translatable("gui.nooktech.quarry.let_go.power", TecText.number(goOnAt));
            case NO_OUTPUT, OUTPUT_BLOCKED -> Component.translatable("gui.nooktech.quarry.let_go.room");
            default -> null;
        };
    }

    /**
     * Its status, and under it what it waits for with its chunks let go; the layer it is on and the blocks left; the blocks
     * it has had to leave standing; how what it digs drops, with a unit in.
     */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Component waitsFor = letGoLine(this.letGo, this.machineStatus(), this.goOnAt);
        if (waitsFor != null) {
            lines.accept(waitsFor.copy().withColor(TecText.QUIET));
        }
        Component holds = stillHolds(this.machineStatus(), this.unsent());
        if (holds != null) {
            lines.accept(holds.copy().withColor(TecText.WARN));
        }
        if (this.layer != NOT_STARTED) {
            int left = 0;
            for (int cell : this.activeCells()) {
                left += Math.max(0, this.left[cell]);
            }
            lines.accept(Component.translatable("gui.nooktech.quarry.jade", this.layer, TecText.number(left)).withColor(TecText.QUIET));
            if (this.machineStatus() == TecStatus.QUARRYING) {
                lines.accept(Component.translatable("gui.nooktech.quarry.pace", TecText.number(this.pace)).withColor(TecText.QUIET));
            }
        }
        if (this.protectedLeft > 0) {
            lines.accept(Component.translatable("gui.nooktech.quarry.protected_left", TecText.number(this.protectedLeft)).withColor(TecText.QUIET));
        }
        if (this.drops() != Drops.PLAIN) {
            lines.accept(Component.translatable("gui.nooktech.large_quarry.drops_now", this.drops().label()).withColor(TecText.QUIET));
        }
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[0];
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) {
            Quarries.loaded(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel) { // a client's copy goes on the client's thread, and was never on the list
            Quarries.unloaded(this);
        }
    }

    /** How many chunks it keeps loaded now (its own among them while it works). */
    public int keptCount() {
        return this.granted.size();
    }

    /**
     * Carried off (Nookworks' carried blocks: the Hand Truck, a rope): it lets go of its chunks, as when broken; what it
     * held back, its unit and gear, its void list and its power go with it, in its data.
     */
    @Override
    public void beforeCarried(ServerLevel level) {
        this.reconcile(level, this.worldPosition, new LongOpenHashSet());
    }

    /**
     * Set down again, anywhere: its job is over - its map is drawn round its own chunk, so the chunks it was digging are
     * not the ones round it now, and a layer half dug there means nothing here. It waits, as one just set down, for chunks
     * to be chosen and Start pressed (the user's rule: it never starts by itself).
     */
    @Override
    public void afterPut(ServerLevel level, net.minecraft.world.level.block.Rotation rotation) {
        this.chosen = 0;
        this.done = 0;
        this.denied = 0;
        this.active = 0;
        this.started = false;
        this.letGo = false;
        this.goOnAt = 0;
        this.waited = 0;
        this.layer = NOT_STARTED;
        this.resumed = false;
        this.phase = 0;
        this.at = 0;
        this.step = 0;
        java.util.Arrays.fill(this.left, -1);
        this.setChanged();
    }

    /** Broken, it lets go of its chunks and drops what it held back. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            this.reconcile(server, pos, new LongOpenHashSet());
            for (ItemStack stack : this.buffer) {
                Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            }
            this.buffer.clear();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("chunks", this.chosen);
        output.putLong("cleared", this.done);
        output.putBoolean("started", this.started);
        if (this.rockBottomOwed) {
            output.putBoolean("rock_bottom_owed", true);
        }
        if (this.letGo) {
            output.putBoolean("let_go", true);
            output.putInt("go_on_at", this.goOnAt);
        }
        if (this.layer != NOT_STARTED) {
            output.putLong("working", this.resumed ? this.resumedFor : this.active);
        }
        output.putInt("layer", this.layer);
        output.putInt("phase", this.phase);
        output.putInt("cell_at", this.at);
        output.putInt("step", this.step);
        List<ItemStack> filter = new ArrayList<>();
        for (int i = 0; i < DISCARDS; i++) {
            filter.add(this.discard.getItem(i));
        }
        output.store("discard", ItemStack.OPTIONAL_CODEC.listOf(), filter);
        if (!this.buffer.isEmpty()) {
            output.store("held", ItemStack.CODEC.listOf(), List.copyOf(this.buffer));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        long cells = (1L << CELLS) - 1 & ~(1L << CENTRE);
        this.chosen = input.getLongOr("chunks", 0) & cells;
        this.done = input.getLongOr("cleared", 0) & this.chosen;
        this.rockBottomOwed = input.getBooleanOr("rock_bottom_owed", false);
        // saved before it had a Start: one with chunks left to dig was digging, or would as soon as it could, and goes on
        this.started = input.getBooleanOr("started", (this.chosen & ~this.done) != 0);
        // let go of its chunks waiting, it stays so: a reopened world does not load them for it until it can go on
        this.letGo = this.started && input.getBooleanOr("let_go", false);
        this.goOnAt = this.letGo ? Math.max(0, input.getIntOr("go_on_at", 0)) : 0;
        this.waited = 0;
        this.layer = input.getIntOr("layer", NOT_STARTED);
        this.resumed = this.layer != NOT_STARTED;
        // saved before it kept them (1.5.0 and older): the chunks it has left, taken up where the save left off as then
        this.resumedFor = input.getLongOr("working", this.chosen & ~this.done) & cells;
        this.phase = input.getIntOr("phase", 0) == 1 ? 1 : 0;
        this.at = Math.max(0, input.getIntOr("cell_at", 0));
        this.step = Math.max(0, input.getIntOr("step", 0));
        List<ItemStack> filter = input.read("discard", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < DISCARDS; i++) {
            this.discard.setItem(i, i < filter.size() ? filter.get(i).copyWithCount(1) : ItemStack.EMPTY);
        }
        this.buffer.clear();
        input.read("held", ItemStack.CODEC.listOf()).ifPresent(held -> held.forEach(stack -> this.buffer.add(stack.copy())));
        this.voidMarked(); // held since before the filter looked at what it holds (1.5.0 and older)
        java.util.Arrays.fill(this.left, -1);
        this.retireBooks(input);
    }

    /**
     * A save from when it took enchanted books: those in the slots its unit and gear have now are kept to be given back
     * ({@link #retireSlot}; the third's, past its slots, Nookworks' base keeps itself). One digging with Silk Touch or
     * Fortune among them is stopped where it is, and waits for Start: gone on by itself, it would have dug the rest of its
     * chunks' ores plain before its owner had a unit to put in.
     */
    private void retireBooks(ValueInput input) {
        boolean enchanted = false;
        for (ItemStackWithSlot saved : input.listOrEmpty("Items", ItemStackWithSlot.CODEC)) {
            if (saved.slot() >= OLD_BOOKS || !saved.stack().is(Items.ENCHANTED_BOOK)) {
                continue;
            }
            for (Holder<Enchantment> enchantment : saved.stack().getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).keySet()) {
                enchanted |= enchantment.is(Enchantments.SILK_TOUCH) || enchantment.is(Enchantments.FORTUNE);
            }
            if (saved.slot() < SLOTS) {
                this.retireSlot(input, saved.slot());
                this.items.set(saved.slot(), ItemStack.EMPTY);
            }
        }
        if (enchanted && this.started) {
            this.started = false;
            this.goOn();
        }
    }
}
