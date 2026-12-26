package dev.nooktech.quarry;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.CartContainers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nookworks.NookworksConfig;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.rope.RopeKnotEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Large Quarry (大型クァーリー; first tried as a prototype, creative only - the user, 2026-12-03: 「クァーリーはおすすめ
 * で試作してみて。とりあえずクリエで使える状態にしてくれればいいから」 - since given its survival recipe and a part of its
 * own): the Quarry's own work - the same map, discard
 * filter, Start and Stop, the same claims and drops, but nothing fitted in it: its drops chosen on its settings tab
 * ({@link Drops}), its price 30% under the Quarry's ({@link #PRICE}) - over a 65 x 65 chunk map ({@link #RADIUS} out from its
 * own, against the Quarry's 7 x 7), and as fast as power and the server's time allow (DECISIONS: "A stronger Quarry: the
 * Quarry's own, only wider and faster"). What it digs is kept, every item, in the containers below and beside it; it
 * waits when they are full, nothing thrown away but what its filter marks. Broken, what it holds goes with its item
 * (a keeper's, as its power).
 * <p>
 * Where the Quarry works a layer over all its chunks together, this one clears its chunks one at a time, nearest first,
 * each from its top down to the world's floor, so it keeps no more than the chunk it digs and the next few loaded
 * ({@link #LOOKAHEAD}), however many are chosen. Each layer of a chunk has two passes as the Quarry's: its liquids taken
 * out and, at the edge of the whole area, the liquid just outside it walled off with its seal (never inside the area:
 * DECISIONS, "The Quarry after a big dig"), then the rest dug. A plain block is set to air
 * with no neighbour or shape updates (the whole chunk goes; nothing round it in the chunk needs telling) and its drops
 * worked out as the Quarry's are; a block with a block entity, or a Ropeway Station's frame, is broken as the Quarry
 * breaks it, its spill taken in. Its drops are held as counts by kind ({@link #held}), not stacks, and handed on to
 * the containers round it a tick at a time.
 * <p>
 * Its chunks dug, it goes over them again ({@link #SWEEPS}): a chunk is cleared in about a second, and liquid that
 * starts to move only once its chunk first runs - a spring or a cave's water the world left waiting, set going when
 * this quarry's tickets load the chunk beside the one it digs - runs into chunks already cleared, from a chunk not yet
 * dug or from outside the area (2026-12-03: a 33 x 33 dig left 133 water and 13 waterfalls walled into cobblestone
 * pillars up to 109 blocks high). Each round digs whatever it finds in them as the first did, the liquid at the area's
 * edge walled off again outside it; another round while one finds anything.
 * <p>
 * Speed: as fast as the server's time allows - the time a tick its share of {@link #TICK_TARGET_NANOS} once the rest of
 * the server's tick is counted out ({@link #budgetNanos}), shared by every Large Quarry working that tick; each block's
 * power {@link #PRICE} of the Quarry's (stone 70 FE). It takes up to {@link #MAX_INSERT} FE a tick, so the power fed
 * in sets how fast it goes. (Until 2026-12-03 it dug 2,048 blocks a tick at most within 10 ms, about 41,000 a second,
 * and stood at that cap with the server's tick at 8.5 ms; the user: 「もっと早くできるならもっと早くして欲しい」.)
 */
public class LargeQuarryBlockEntity extends TecMachineBlockEntity implements dev.nookworks.carry.CarryAware {
    /** Chunks out from its own each way: a 65 x 65 map (33 x 33 until 2026-12-03: 「もっと広い範囲を掘って」「64四方とか」). */
    public static final int RADIUS = 32;
    public static final int SIDE = RADIUS * 2 + 1;
    public static final int CELLS = SIDE * SIDE;
    public static final int CENTRE = CELLS / 2;
    public static final int DISCARDS = QuarryBlockEntity.DISCARDS;
    public static final int CAPACITY = 100_000_000;
    public static final int MAX_INSERT = 10_000_000;
    /** Blocks it digs a tick at most: past what time and power allow (they set its pace). */
    public static final int BLOCKS_A_TICK = 65_536;
    /**
     * The server's tick the Large Quarries may fill, the rest of the server's work counted in: 20 of its 50 ms, the rest
     * left for what comes up at once (a player's explosion, a mob farm's crowd, a chunk saved), so the server keeps its 20
     * ticks a second (at 40 its tick averaged 39 ms, a hundredth of them 48; at 35 the game's lighting made garbage enough
     * to stop the server for seconds at a time).
     */
    public static final long TICK_TARGET_NANOS = 20_000_000L;
    /** Their time a tick at least, however busy the rest of the server, and at most. */
    public static final long MIN_NANOS = 2_000_000L;
    public static final long MAX_NANOS = 15_000_000L;
    /**
     * A test's small grid's time a tick: a minute, so what it digs a tick is set by its speed alone. With the 15 ms it
     * had, a test's first tick - the game's first dig, its classes still loading - ran out of time on a busy machine and
     * left a cell half dug (2026-12-06).
     */
    private static final long TEST_NANOS = 60_000_000_000L;
    /** Places a tick's digging looks at between looks at the clock. */
    private static final int CLOCK_EVERY = 16;
    /** What it holds back for want of room before it stops digging, in items: a busy tick's digging. */
    public static final long BUFFER_ITEMS = 131_072;
    /**
     * Kinds of things with data of their own (a shulker box's contents, a bundle's, a machine's power) it holds back before
     * it stops digging, as at {@link #BUFFER_ITEMS}: each is a kind apart, held, saved and put in its item when broken as
     * an entry of its own, and a base of filled shulker boxes dug with nowhere to put them made a save too big to load (the
     * review of 2026-12-05).
     */
    public static final int MAX_DATA_KINDS = 64;
    /** Chunks after the one it digs kept loaded ahead of it, so the next is in (generated, if new) by the time it gets there. */
    public static final int LOOKAHEAD = 6;
    /**
     * Chunks kept loaded ahead of it as it goes over its cleared chunks again: a cleared chunk is gone over in a moment, so
     * there it waits on the next being loaded rather than on its digging.
     */
    public static final int SWEEP_LOOKAHEAD = 12;
    /**
     * Rounds it makes over its cleared chunks once every chunk is dug, at most: the first after any chunk was dug, another
     * while the last found anything (a liquid still running in from outside, kept walled off; one that never stops ends
     * here).
     */
    public static final int SWEEPS = 4;
    /** Ticks it waits on power or room, digging nothing, before it lets its chunks go (the Quarry's ten seconds). */
    public static final int LET_GO_AFTER = QuarryBlockEntity.LET_GO_AFTER;
    private static final int NOT_STARTED = Integer.MIN_VALUE;
    private static final int HEARD_EVERY = 4;
    private static final int BEAT = 8;
    /**
     * Kinds of what it holds tried at one handing on, the rest at the next: a full chest tried with sixty kinds took most
     * of a millisecond, and twenty full quarries tried theirs in one tick each beat, a sixtieth of a second (2026-12-05).
     */
    private static final int FLUSH_KINDS = 16;
    /** The longest it waits between rounds of its kinds that found no room: a beat, doubled each round, up to this. */
    private static final int MOST_RETRY = 64;
    /** Where it hands on what it digs: below first, then the sides. */
    private static final Direction[] OUTPUTS = {Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    /**
     * A plain block set to air: nothing round it updated, and the clients told by {@link #clear} rather than by the level
     * (which also asks every mob finding its way whether its path still holds - a tenth of its time with a pit full of
     * mobs beside it).
     */
    private static final int FAST = Block.UPDATE_KNOWN_SHAPE;

    private final BitSet chosen = new BitSet(CELLS);
    /** Chosen chunks cleared: still chosen (shown so), dug no more. */
    private final BitSet done = new BitSet(CELLS);
    /** Chosen chunks its owner may not break blocks in, as last asked: skipped. Not saved. */
    private final BitSet denied = new BitSet(CELLS);
    /**
     * Chunks chosen by "chunks without machines" that were not loaded then, so not looked into: looked into for a player's
     * machine as each comes up, and let go if it holds one (the 2026-12-04 self-review: on a 65 x 65 map, only the few
     * chunks loaded round a player were chosen).
     */
    private final BitSet unseen = new BitSet(CELLS);
    /** Cleared chunks gone over in the round it is on. */
    private final BitSet swept = new BitSet(CELLS);
    /** The round over its cleared chunks it is on (0 while it digs, or none due), and what that round has found so far. */
    private int sweep;
    private int found;
    /** Whether its cleared chunks have been gone over, the last round finding nothing, since a chunk was last dug. */
    private boolean tidy;
    private boolean started;
    /** The chunk it digs now, -1 for none; the layer it is on in it; the pass (0 liquids, 1 the rest); the place in the layer. */
    private int working = -1;
    private int layer = NOT_STARTED;
    private int phase;
    private int step;
    /** Blocks dug over the last second, and so far in this one; the power drawn a tick over the last second. */
    private int pace;
    private int dug;
    /** Blocks (not liquids) dug this tick, for its owner's statistics. */
    private int quarried;
    private int rate;
    private long spent;
    private int window;
    /** What it has dug and holds for want of room, by kind, and how many in all. */
    private final Object2LongLinkedOpenHashMap<ItemResource> held = new Object2LongLinkedOpenHashMap<>();
    /** Plain drops of the tick's digging so far, by item: hashing each drop's components cost as much as a block's loot. */
    private final it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap<net.minecraft.world.item.Item> plain = new it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap<>();
    private long heldCount;
    /** Kinds of {@link #held} with data of their own ({@link #MAX_DATA_KINDS}). */
    private int dataKinds;
    private long retryAt;
    /**
     * Where among the kinds it holds its next handing on begins; how many it has tried since one was taken; how many
     * rounds of all of them have found no room. Not saved: a quarry loaded tries them all again.
     */
    private int flushFrom;
    private int triedSince;
    private int roundsMissed;
    private final SimpleContainer discard = new SimpleContainer(DISCARDS) {
        @Override
        public void setChanged() {
            super.setChanged();
            LargeQuarryBlockEntity.this.voidMarked();
            LargeQuarryBlockEntity.this.setChanged();
        }
    };
    private final LongSet granted = new LongOpenHashSet();
    private @Nullable BlockPos lastDug;
    private BlockState lastState = Blocks.AIR.defaultBlockState();
    private long heardAt = Long.MIN_VALUE / 2;
    /** Blocks left standing in the job because its owner may not break them. Not saved. */
    private int protectedLeft;
    private int waited;
    private boolean letGo;
    private int goOnAt;
    private int blockCost;
    /** The time its last tick's digging took, in microseconds: for its readout, while it is a prototype. */
    private int lastMicros;
    private @Nullable Grid testGrid;
    /**
     * Drops worked out once a kind of plain block (PlainDrops) for the tool and the server's registries they were worked
     * out with; {@link #ROLLED} for a kind that is not plain, rolled every time.
     */
    private final it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<BlockState, ItemStack[]> dropsOnce = new it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<>();
    private static final ItemStack[] ROLLED = new ItemStack[0];
    private @Nullable Object dropsGeneration;
    /** What its drops are worked out as (its screen's settings tab). */
    private Drops drops = Drops.PLAIN;
    /** What it stops a cave's mouth and turns a liquid outside into (its screen's settings tab). */
    private Seal seal = Seal.DUG;
    private @Nullable ItemEnchantments dropsTool;
    /** The cell last asked whether it is on the area's edge, and whether it is (asked once a cell, not at every place). */
    private int edgeCell = -1;
    private boolean edgeOf;
    /** The cell whose entities and outside neighbours it has seen loaded since it was loaded itself; -1 for none. Not saved. */
    private int readyCell = -1;

    public LargeQuarryBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LARGE_QUARRY.get(), pos, state, 0, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.LARGE_QUARRY;
    }

    /** Where its cells lie, as the Quarry's grid: in play a chunk each down to the world's floor; in a test, a few blocks. */
    public record Grid(int originX, int originZ, int size, int floor, @Nullable Integer top) {
        int minX(int cell) {
            return this.originX + cell % SIDE * this.size;
        }

        int minZ(int cell) {
            return this.originZ + cell / SIDE * this.size;
        }

        boolean contains(int cell, int x, int z) {
            int minX = this.minX(cell);
            int minZ = this.minZ(cell);
            return x >= minX && z >= minZ && x < minX + this.size && z < minZ + this.size;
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

    /** For GameTests: a grid of {@code size}-block cells whose middle cell's corner is at {@code centre}, {@code top} down to {@code floor}. */
    public void useTestGrid(BlockPos centre, int size, int floor, int top) {
        this.testGrid = new Grid(centre.getX() - RADIUS * size, centre.getZ() - RADIUS * size, size, floor, top);
        this.areaChanged = true;
    }

    /** Its chosen cells changed since the dimension's index of areas last had them (LargeQuarryAreas): told on its next tick. */
    private boolean areaChanged = true;

    /** Its area as chosen now into the dimension's index (LargeQuarryAreas), which another walling off liquid asks. */
    private void indexArea() {
        this.areaChanged = false;
        if (this.level instanceof ServerLevel server && !this.isRemoved()) {
            Grid grid = this.grid();
            LargeQuarryAreas.of(server).put(this.worldPosition, grid.originX(), grid.originZ(), grid.size(), this.chosen);
        }
    }

    /** The chunk of cell {@code cell}. */
    public ChunkPos chunkOf(int cell) {
        Grid grid = this.grid();
        return ChunkPos.containing(new BlockPos(grid.minX(cell), 0, grid.minZ(cell)));
    }

    // ---------------------------------------------------------------- how it digs: nothing fitted, its drops chosen

    /**
     * What its drops are worked out as, chosen on its screen's settings tab - nothing to fit (the user, 2026-12-03: 「大型は
     * エンチャント本なしでいいよ。なくても最高性能出るようにして」「シルクタッチと幸運は調整タブから選べるようにしたらどうかな」):
     * a netherite pickaxe with neither, with Silk Touch, or with Fortune V, as the Quarry's units (the user, 2026-12-20:
     * 「大型も効率5にしてしまえばいい」; III before).
     */
    public enum Drops {
        PLAIN("plain"), SILK_TOUCH("silk_touch"), FORTUNE("fortune");

        private final String id;

        Drops(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public Drops next() {
            return values()[(this.ordinal() + 1) % values().length];
        }

        static Drops of(String id) {
            for (Drops drops : values()) {
                if (drops.id.equals(id)) {
                    return drops;
                }
            }
            return PLAIN;
        }

        /** Its name as a player knows it: the game's own Silk Touch and Fortune V, else "Plain". */
        public Component label() {
            return switch (this) {
                case PLAIN -> Component.translatable("gui.nooktech.large_quarry.drops.plain");
                case SILK_TOUCH -> Component.translatable("enchantment.minecraft.silk_touch");
                case FORTUNE -> Component.translatable("enchantment.minecraft.fortune").append(" ").append(Component.translatable("enchantment.level." + FORTUNE_LEVEL));
            };
        }
    }

    /**
     * What it stops a cave's mouth and turns the liquid outside its area into, chosen on its settings tab (the user,
     * 2026-12-09: 「丸石は、掘った石を使っていると考えれば（実際には使ってないけど）、まあ分からなくもない」「シルクタッチ使ってる場合は、
     * 埋めるブロックも石にしてもいいかもね」「クリエ限定でガラスも選べる、でいいと思うな」, then 「普通のガラスではなく「上質なガラス」
     * にしてください」): the stone it digs - its dimension's ({@link QuarrySeals}): cobblestone, or stone when it digs with
     * Silk Touch, in the Overworld; netherrack in the Nether, end stone in the End - or Fine Glass, which only a
     * player in creative mode sets, or sets back. Not the blocks round it (the user: sand and gravel beside it would make that
     * confusing). Either costs the same power and none of what it holds.
     */
    public enum Seal {
        DUG("dug"), FINE_GLASS("fine_glass");

        private final String id;

        Seal(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public Seal next() {
            return values()[(this.ordinal() + 1) % values().length];
        }

        static Seal of(String id) {
            for (Seal seal : values()) {
                if (seal.id.equals(id)) {
                    return seal;
                }
            }
            return DUG;
        }

        /** The block it sets in {@code level} (its dimension's stone) with its drops set to {@code drops}. */
        public BlockState state(Drops drops, @Nullable Level level) {
            if (this == FINE_GLASS) {
                return dev.nooktech.registry.TecBlocks.FINE_GLASS.get().defaultBlockState();
            }
            return QuarryBlockEntity.dugStone(level, drops == Drops.SILK_TOUCH);
        }
    }

    /** Fortune's level when it digs with Fortune, and a Quarry's with an Ore Dressing Unit in. */
    public static final int FORTUNE_LEVEL = 5;
    /** A block's power to the Quarry's price with no gear: 30% under it (stone 70 FE). Its pace is the server's time and the power fed in. */
    public static final double PRICE = 0.7;

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    public Drops drops() {
        return this.drops;
    }

    public void setDrops(Drops drops) {
        this.drops = drops;
        this.setChanged();
    }

    /** Its drops set to the next way (plain, Silk Touch, Fortune V, round); the new way. */
    public Drops nextDrops() {
        this.setDrops(this.drops.next());
        return this.drops;
    }

    public Seal seal() {
        return this.seal;
    }

    public void setSeal(Seal seal) {
        this.seal = seal;
        this.setChanged();
    }

    /** Its seal set to the next one (the stone it digs, Fine Glass, round); the new one. */
    public Seal nextSeal() {
        this.setSeal(this.seal.next());
        return this.seal;
    }

    /** The block it stops a cave's mouth and turns a liquid outside into now: as its seal, its drops and its dimension are. */
    public BlockState sealState() {
        return this.seal.state(this.drops, this.level);
    }

    /** The pickaxe its drops are worked out with: netherite, with Silk Touch or Fortune V as its drops are set. */
    private ItemStack tool(ServerLevel level) {
        return tool(this.drops, level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)::get);
    }

    /**
     * The pickaxe for {@code drops}, its enchantment found by {@code enchantments}: plain where a data pack leaves that one
     * out of the game, which stopped the server at each tick of it (the review of 2026-12-14, 01-2).
     */
    public static ItemStack tool(Drops drops, Function<ResourceKey<Enchantment>, ? extends Optional<? extends Holder<Enchantment>>> enchantments) {
        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        if (drops != Drops.PLAIN) {
            boolean silk = drops == Drops.SILK_TOUCH;
            enchantments.apply(silk ? Enchantments.SILK_TOUCH : Enchantments.FORTUNE)
                    .ifPresent(enchantment -> tool.enchant(enchantment, silk ? 1 : FORTUNE_LEVEL));
        }
        return tool;
    }

    /** Blocks it may dig a tick at most ({@link #BLOCKS_A_TICK}, past what time and power allow); the server's workTime on it. */
    public int speed() {
        return (int) Math.max(1, Math.round(BLOCKS_A_TICK / MachineTuning.factor(NookworksConfig.MACHINE_TIME)));
    }

    /** What a block of {@code hardness} costs: {@link #PRICE} of the Quarry's. */
    public int cost(float hardness) {
        return QuarryBlockEntity.costOf(hardness, PRICE);
    }

    // ---------------------------------------------------------------- the map

    public BitSet chosenCells() {
        return (BitSet) this.chosen.clone();
    }

    public boolean chosen(int cell) {
        return this.chosen.get(cell);
    }

    public boolean cleared(int cell) {
        return this.done.get(cell);
    }

    public boolean denied(int cell) {
        return this.denied.get(cell);
    }

    /** The chunk it digs now; -1 for none. */
    public int workingCell() {
        return this.working;
    }

    /** The layer it is on in the chunk it digs; {@link Integer#MIN_VALUE} for none. */
    public int layer() {
        return this.layer;
    }

    public SimpleContainer discard() {
        return this.discard;
    }

    /** Chooses cell {@code cell} to clear, or lets it go; its own chunk never, nor any while it digs. Whether that changed anything. */
    public boolean choose(int cell, boolean dig) {
        if (cell < 0 || cell >= CELLS || cell == CENTRE || this.started || this.chosen.get(cell) == dig) {
            return false;
        }
        this.chosen.set(cell, dig);
        this.areaChanged = true;
        this.done.clear(cell);
        this.unseen.clear(cell); // chosen or let go by hand: as the player says
        if (cell == this.working) {
            this.working = -1;
            this.layer = NOT_STARTED;
        }
        this.setChanged();
        return true;
    }

    /**
     * Every cell in the rectangle from ({@code x0}, {@code z0}) to ({@code x1}, {@code z1}) of its map - columns and rows,
     * either corner first - chosen, or let go; its own never, nor any while it digs. Whether that changed anything.
     */
    public boolean chooseRect(int x0, int z0, int x1, int z1, boolean dig) {
        boolean changed = false;
        for (int z = Math.max(0, Math.min(z0, z1)); z <= Math.min(SIDE - 1, Math.max(z0, z1)); z++) {
            for (int x = Math.max(0, Math.min(x0, x1)); x <= Math.min(SIDE - 1, Math.max(x0, x1)); x++) {
                changed |= this.choose(z * SIDE + x, dig);
            }
        }
        return changed;
    }

    public boolean chooseAll() {
        return this.chooseRect(0, 0, SIDE - 1, SIDE - 1, true);
    }

    public boolean clearAll() {
        return this.chooseRect(0, 0, SIDE - 1, SIDE - 1, false);
    }

    /** Its map's last look by machines, kept a second (PlayerMachines.Looks). */
    private final dev.nooktech.chunk.PlayerMachines.Looks looks = new dev.nooktech.chunk.PlayerMachines.Looks();

    /** Every chunk of its map with no player's machine in it chosen, the rest let go (the Quarry's); not while it digs. */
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
            dev.nooktech.chunk.PlayerMachines.Found found = looked[cell];
            if (found == dev.nooktech.chunk.PlayerMachines.Found.SOME) {
                letGo |= this.choose(cell, false);
            } else {
                chose |= this.choose(cell, true);
                // one not loaded now cannot be looked into: chosen, and looked into as it comes up
                if (found == dev.nooktech.chunk.PlayerMachines.Found.UNKNOWN && !this.done.get(cell)) {
                    this.unseen.set(cell);
                    this.setChanged();
                }
            }
        }
        return dev.nooktech.chunk.PlayerMachines.Picked.of(chose, letGo);
    }

    /** Chooses cell {@code cell} as "chunks without machines" chooses one not loaded: looked into as it comes up. For tests. */
    public boolean chooseUnseen(int cell) {
        if (!this.choose(cell, true)) {
            return false;
        }
        this.unseen.set(cell);
        return true;
    }

    /** Whether cell {@code cell} is chosen and still to be looked into for machines as it comes up. */
    public boolean unseen(int cell) {
        return this.unseen.get(cell);
    }

    public int chosenCount() {
        return this.chosen.cardinality();
    }

    public int clearedCount() {
        BitSet cleared = (BitSet) this.done.clone();
        cleared.and(this.chosen);
        return cleared.cardinality();
    }

    public boolean started() {
        return this.started;
    }

    /** Whether it has work left: chunks chosen left to dig, or its cleared chunks to go over again. */
    private boolean workLeft() {
        BitSet left = (BitSet) this.chosen.clone();
        left.andNot(this.done);
        return !left.isEmpty() || !this.tidy && this.chosen.intersects(this.done);
    }

    /** The round over its cleared chunks it is on; 0 while it digs, or with none due. */
    public int sweep() {
        return this.sweep;
    }

    /** Whether its cleared chunks are still to be gone over (a round due or under way). */
    public boolean sweepDue() {
        return !this.tidy && this.chosen.intersects(this.done);
    }

    /**
     * With nothing left to dig in the round it is on, the next round over its cleared chunks begun where one is due: the
     * first once a chunk has been dug since the last, another while the last found anything, {@link #SWEEPS} at most.
     * Whether one was begun.
     */
    private boolean nextSweep() {
        if (this.tidy || !this.chosen.intersects(this.done)) {
            return false;
        }
        if (this.sweep > 0 && (this.found == 0 || this.sweep >= SWEEPS)) {
            this.tidy = true;
            this.sweep = 0;
        } else {
            this.sweep++;
        }
        this.found = 0;
        this.swept.clear();
        this.setChanged();
        return this.sweep > 0;
    }

    /** Starts it, where it may: chunks left to dig, and power in store. Whether it did. */
    public boolean start() {
        if (this.started || !this.workLeft() || this.energyStored() <= 0) {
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

    /** Stops it, as Stop does, and lets its chunks go now (the server's {@code /nooktech chunks release}). */
    public void release(ServerLevel level) {
        this.halt();
        this.stop(level, this.worldPosition);
    }

    private void goOn() {
        this.waited = 0;
        this.letGo = false;
        this.goOnAt = 0;
    }

    public boolean letGo() {
        return this.letGo;
    }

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

    /** Every cell of its map, nearest its own first (sorted once: sorting 4,225 at every call took a twentieth of its time). */
    private static final int[] BY_REACH = java.util.stream.IntStream.range(0, CELLS).boxed()
            .sorted(Comparator.comparingInt(LargeQuarryBlockEntity::reach).thenComparingInt(cell -> cell)).mapToInt(Integer::intValue).toArray();

    /**
     * The chunks it has left to work, in order, nearest it first: chosen, not done, not denied; with none, in a round over
     * its cleared chunks, those cleared it has not gone over yet in it.
     */
    IntArrayList order() {
        // the cells left found a word of the map at a time, then put in order by reach - and none walked for at all when
        // none is left (every one denied, it was walked for twice at each tick: a twentieth of a millisecond a quarry)
        BitSet left = (BitSet) this.chosen.clone();
        left.andNot(this.done);
        left.andNot(this.denied);
        if (left.isEmpty() && this.sweep > 0) {
            left = (BitSet) this.chosen.clone();
            left.and(this.done);
            left.andNot(this.swept);
            left.andNot(this.denied);
        }
        int count = left.cardinality();
        IntArrayList list = new IntArrayList(count);
        for (int i = 0; i < CELLS && list.size() < count; i++) {
            if (left.get(BY_REACH[i])) {
                list.add(BY_REACH[i]);
            }
        }
        return list;
    }

    private static int reach(int cell) {
        int dx = cell % SIDE - RADIUS;
        int dz = cell / SIDE - RADIUS;
        return dx * dx + dz * dz;
    }

    // ---------------------------------------------------------------- work

    public static void serverTick(Level level, BlockPos pos, BlockState state, LargeQuarryBlockEntity quarry) {
        quarry.tick((ServerLevel) level, pos);
    }

    private void tick(ServerLevel level, BlockPos pos) {
        long begun = System.nanoTime();
        openLedger(level);
        if (this.areaChanged) {
            this.indexArea();
        }
        this.giveBackRetired(level, pos);
        this.flush(level, pos);
        long spent = this.spent;
        TecStatus status = this.decide(level, pos);
        this.waitOrLetGo(level, pos, status, this.spent != spent);
        if (++this.window >= 20) {
            if (status != TecStatus.NO_POWER) {
                this.rate = (int) Math.min(Integer.MAX_VALUE, Math.round(this.spent / 20.0));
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
            if (level.getGameTime() - this.heardAt >= HEARD_EVERY) {
                this.heardAt = level.getGameTime();
                BlockSoundSet sound = this.lastState.getSounds(level);
                BlockSounds.play(level, null, this.lastDug, sound.breakSound(), SoundSource.BLOCKS, (sound.volume() + 1.0F) / 4.0F, sound.pitch() * 0.8F);
            }
            this.lastDug = null;
        }
        // the whole tick counted, its handing on and its tickets with its digging (a test's small grid on its own clock)
        if (this.testGrid == null) {
            spentThisTick += System.nanoTime() - begun;
        }
    }

    private TecStatus decide(ServerLevel level, BlockPos pos) {
        if (this.chosen.isEmpty()) {
            this.finished();
            this.stop(level, pos);
            return TecStatus.NO_CHUNKS;
        }
        if (!this.workLeft()) {
            this.finished();
            this.stop(level, pos);
            return TecStatus.CLEARED;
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
            if (!this.mayGoOn()) {
                this.stop(level, pos);
                return this.heldCount > BUFFER_ITEMS / 2 || this.dataKinds > MAX_DATA_KINDS / 2 ? this.roomStatus(level, pos) : TecStatus.NO_POWER;
            }
            this.goOn();
            this.setChanged();
        }
        IntList order = this.order();
        if (order.isEmpty() && this.nextSweep()) {
            order = this.order();
        }
        if (this.working >= 0 && !order.contains(this.working)) {
            this.working = -1;
            this.layer = NOT_STARTED;
        }
        if (this.working < 0) {
            // the next chunk to dig: asked of its claims as it comes up, one let in or every one left denied - those denied
            // passed over by where they end, not taken off the front one by one (4,224 denied took a quarry two
            // milliseconds, 2026-12-05)
            int at = 0;
            while (at < order.size()) {
                int next = order.getInt(at);
                if (this.mayDig(level, next)) {
                    this.working = next;
                    this.layer = NOT_STARTED;
                    break;
                }
                this.denied.set(next);
                at++;
            }
            order = order.subList(at, order.size());
            if (this.working < 0) {
                // every chunk left is one its owner may not dig: asked again now and then, a claim may be given up - each
                // quarry in a tick of its own, not all of them in one
                if (Math.floorMod(level.getGameTime() + pos.hashCode(), 100) == 0) {
                    this.denied.clear();
                }
                this.stop(level, pos);
                return TecStatus.CLAIMED;
            }
        }
        this.reconcile(level, pos, this.wanted(pos, order));
        if (this.storeFull()) {
            return this.roomStatus(level, pos);
        }
        long begun = System.nanoTime();
        // a test's small grid, ticked by hand many times in one server tick, digs on a clock of its own, set by its speed
        // alone (TEST_NANOS): the shared one is tested by itself (budget)
        long budget = this.testGrid != null ? TEST_NANOS : budgetNanos(level);
        if (budget <= 0) {
            // the tick's share taken by the Large Quarries before it: it digs on next tick
            this.lastMicros = 0;
            return TecStatus.QUARRYING;
        }
        TecStatus status = this.work(level, begun + budget);
        long took = System.nanoTime() - begun;
        this.lastMicros = (int) Math.min(Integer.MAX_VALUE, took / 1000);
        if (!this.workLeft()) {
            this.finished();
            this.stop(level, pos);
            return TecStatus.CLEARED;
        }
        return status;
    }

    private TecStatus roomStatus(ServerLevel level, BlockPos pos) {
        return this.outputFound(level, pos) ? TecStatus.OUTPUT_BLOCKED : TecStatus.NO_OUTPUT;
    }

    /**
     * The server tick the Large Quarries' shared time is counted for, what they have taken of it (every Large Quarry's
     * whole tick, in every dimension), and their average a tick; how many dug last tick, and how many have had their turn
     * this one.
     */
    private static long ledgerTick = Long.MIN_VALUE;
    private static long spentThisTick;
    private static double quarriesAverage;
    private static int diggersLastTick;
    private static int diggersThisTick;

    /** Opens the ledger for this server tick, if this is the first Large Quarry ticked in it. */
    private static void openLedger(ServerLevel level) {
        long now = level.getServer().getTickCount();
        if (ledgerTick != now) {
            quarriesAverage = ledgerTick == now - 1 ? quarriesAverage * 0.9 + spentThisTick * 0.1 : spentThisTick;
            diggersLastTick = ledgerTick == now - 1 ? diggersThisTick : 0;
            ledgerTick = now;
            spentThisTick = 0;
            diggersThisTick = 0;
        }
    }

    /**
     * The server's time this quarry may dig for now: the Large Quarries' share of the tick - {@link #TICK_TARGET_NANOS}
     * less the rest of the server's tick (its average tick less the Large Quarries' own average), between
     * {@link #MIN_NANOS} and {@link #MAX_NANOS} - less what Large Quarries have taken of it this tick, split evenly with
     * those still to dig in it (as many as dug last tick); nothing once the share is taken. However many dig, they take
     * the share between them and no more (until 2026-12-04 each took half a millisecond at least, a hundred a tick of
     * over 50 ms).
     */
    private static long budgetNanos(ServerLevel level) {
        openLedger(level);
        long budget = budget(level.getServer().getAverageTickTimeNanos(), quarriesAverage, spentThisTick, diggersLastTick, diggersThisTick,
                level.getServer().tickRateManager().nanosecondsPerTick());
        diggersThisTick++;
        return budget;
    }

    /**
     * {@link #budgetNanos}'s sum: the time a quarry may dig for, the server's ticks averaging {@code averageTick}, the
     * Large Quarries' own {@code quarriesAverage} of it, {@code spent} taken by them this tick already, {@code diggersLast}
     * having dug last tick and {@code diggersBefore} had their turn this one. Public for tests.
     */
    public static long budget(long averageTick, double quarriesAverage, long spent, int diggersLast, int diggersBefore) {
        return budget(averageTick, quarriesAverage, spent, diggersLast, diggersBefore, 50_000_000L);
    }

    /**
     * The same with ticks of {@code tick} nanoseconds: shorter than the game's own (an operator's /tick rate), the share is
     * as much less - whole, it held a server set to 100 ticks a second at some 60 (the review of 2026-12-14).
     */
    public static long budget(long averageTick, double quarriesAverage, long spent, int diggersLast, int diggersBefore, long tick) {
        long rest = Math.max(0L, averageTick - (long) quarriesAverage);
        double part = Math.min(1.0, tick / 50_000_000.0);
        long share = Math.max((long) (MIN_NANOS * part), Math.min((long) (MAX_NANOS * part), (long) (TICK_TARGET_NANOS * part) - rest));
        long left = share - spent;
        int still = Math.max(1, diggersLast - diggersBefore);
        return left <= 0 ? 0 : left / still;
    }

    /** Every chunk chosen cleared: it waits for Start again. */
    private void finished() {
        if (this.started) {
            this.started = false;
            this.goOn();
            this.setChanged();
        }
        this.working = -1;
        this.layer = NOT_STARTED;
    }

    /**
     * Whether its owner may break into cell {@code cell}: asked at the middle of it, at its own height, as the Quarry asks;
     * never a cell over the world border, wholly or in part (until the 2026-12-04 review it dug past the border, and
     * walled it with cobblestone outside).
     */
    private boolean mayDig(ServerLevel level, int cell) {
        Grid grid = this.grid();
        if (!this.withinBorder(level, cell)) {
            return false;
        }
        BlockPos ask = new BlockPos(grid.minX(cell) + grid.size() / 2, this.worldPosition.getY(), grid.minZ(cell) + grid.size() / 2);
        return this.drawRights().couldBreak(level, this.worldPosition, ask, this.owner);
    }

    /** Whether cell {@code cell} lies wholly inside the world border (a cell over it, wholly or in part, is never dug). */
    private boolean withinBorder(ServerLevel level, int cell) {
        Grid grid = this.grid();
        return level.getWorldBorder().isWithinBounds(new AABB(grid.minX(cell), grid.floor(), grid.minZ(cell), grid.minX(cell) + grid.size(),
                grid.floor() + 1, grid.minZ(cell) + grid.size()));
    }

    /**
     * Its chunks let go: the cell it is on waited for again once it goes on (the review of 2026-12-05: let go while full or
     * stopped, its chunk unloaded, it went on as soon as it was back, its entities and the land outside it not yet in).
     */
    private void stop(ServerLevel level, BlockPos pos) {
        this.reconcile(level, pos, new LongOpenHashSet());
        this.readyCell = -1;
    }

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
        int block = this.blockCost > 0 ? this.blockCost : this.cost(1.5F);
        this.goOnAt = (int) Math.min(CAPACITY, (long) this.speed() * block);
        this.stop(level, pos);
        this.setChanged();
    }

    /** Whether what it holds back stops its digging: {@link #BUFFER_ITEMS} items, or {@link #MAX_DATA_KINDS} kinds with data. */
    private boolean storeFull() {
        return this.heldCount >= BUFFER_ITEMS || this.dataKinds >= MAX_DATA_KINDS;
    }

    /** Its chunks let go, whether it can go on: half its store handed on, and a tick's digging in power. */
    private boolean mayGoOn() {
        return this.heldCount <= BUFFER_ITEMS / 2 && this.dataKinds <= MAX_DATA_KINDS / 2 && this.energyStored() >= this.goOnAt;
    }

    /** What a layer's place came to. */
    private enum Step {
        PASSED, DUG, OUT_OF_TIME, OUT_OF_POWER
    }

    /**
     * A tick's digging: the chunk it is on, layer by layer, and on into the next when that is loaded, until its blocks for
     * the tick are dug, its time or power runs out, or it holds all it may.
     */
    private TecStatus work(ServerLevel level, long deadline) {
        Grid grid = this.grid();
        int budget = this.speed();
        Player actor = Permission.actor(level, this.owner);
        ItemStack tool = this.tool(level);
        Object generation = PlainDrops.generation(level);
        if (generation != this.dropsGeneration || !tool.getEnchantments().equals(this.dropsTool)) {
            this.dropsOnce.clear();
            this.dropsGeneration = generation;
            this.dropsTool = tool.getEnchantments();
        }
        int dugNow = 0;
        int looked = 0;
        while (true) {
            if (this.working < 0) {
                IntList order = this.order();
                if (order.isEmpty()) {
                    if (this.nextSweep()) {
                        continue;
                    }
                    break;
                }
                // the first it may dig, those it may not marked on the way - in one pass of the list, not a list made again
                // for each (every chunk left denied, that made 4,224 lists in one tick)
                int next = -1;
                for (int i = 0; i < order.size() && next < 0; i++) {
                    int cell = order.getInt(i);
                    if (this.mayDig(level, cell)) {
                        next = cell;
                    } else {
                        this.denied.set(cell);
                    }
                }
                if (next < 0) {
                    continue;
                }
                this.working = next;
                this.layer = NOT_STARTED;
            }
            int cell = this.working;
            if (!this.withinBorder(level, cell)) {
                // the world border drawn in over a cell begun (the review of 2026-12-05: it was dug on to its floor, past
                // the border): left as it is, passed over as a cell over the border is
                this.denied.set(cell);
                this.working = -1;
                this.layer = NOT_STARTED;
                this.setChanged();
                continue;
            }
            LevelChunk chunk = null;
            if (grid.size() == 16) {
                chunk = level.getChunkSource().getChunkNow(grid.minX(cell) >> 4, grid.minZ(cell) >> 4);
                if (chunk == null) {
                    break; // not in yet: its ticket brings it
                }
            }
            if (this.edgeCell != cell) {
                this.edgeCell = cell;
                this.edgeOf = this.touchesOutside(cell);
            }
            boolean edge = this.edgeOf;
            if (this.unseen.get(cell)) {
                // chosen by "chunks without machines" unloaded: looked into now it is in, and let go if a player's machine
                // stands in it, as that choice would have let it go
                int top = grid.top() != null ? grid.top() : level.getMaxY();
                dev.nooktech.chunk.PlayerMachines.Found found = dev.nooktech.chunk.PlayerMachines.in(level, grid.minX(cell), grid.minZ(cell),
                        grid.minX(cell) + grid.size() - 1, grid.minZ(cell) + grid.size() - 1, grid.floor(), top);
                if (found == dev.nooktech.chunk.PlayerMachines.Found.UNKNOWN) {
                    break;
                }
                this.unseen.clear(cell);
                this.setChanged();
                if (found == dev.nooktech.chunk.PlayerMachines.Found.SOME) {
                    this.chosen.clear(cell);
                    this.areaChanged = true;
                    this.done.clear(cell);
                    this.working = -1;
                    this.layer = NOT_STARTED;
                    this.edgeCell = -1;
                    continue;
                }
            }
            // waited for once a cell, as it starts on it or goes on with it after a load (a server's restart): until the
            // 2026-12-04 review only as it started, and a chunk half dug at a restart went on with its wall unlooked at
            if (this.readyCell != cell && chunk != null) {
                if (!level.areEntitiesLoaded(ChunkPos.pack(grid.minX(cell) >> 4, grid.minZ(cell) >> 4))) {
                    break; // its entities not in yet (they load after its blocks): a chest minecart, sand caught falling, would be missed
                }
                if (edge && !this.outsideLoaded(level, grid, cell)) {
                    // the chunks outside beside it not in yet (their tickets bring them, new land generated first): its
                    // wall would be passed by unlooked at - 145 cave mouths left open on a fresh 65 x 65 dig's wall
                    break;
                }
                this.readyCell = cell;
            }
            if (this.layer != NOT_STARTED && (this.step >= grid.area() || this.layer > (grid.top() != null ? grid.top() : level.getMaxY())
                    || this.layer < grid.floor() - 1)) {
                this.layer = NOT_STARTED; // a saved place no cell has (its data damaged): the cell begun again from its top
            }
            if (this.layer == NOT_STARTED) {
                // a chunk on the area's edge from as high as the land beside it outside, so a cave's mouth above its own
                // top is stopped too
                this.layer = edge ? Math.max(this.top(chunk, grid), this.outsideTop(level, grid, cell)) : this.top(chunk, grid);
                this.phase = 0;
                this.step = 0;
                this.setChanged();
            }
            if (this.layer < grid.floor()) {
                this.takeFalling(level, grid, cell, actor, tool);
                if (this.done.get(cell)) {
                    this.swept.set(cell);
                } else {
                    this.done.set(cell);
                    this.tidy = false;
                }
                this.working = -1;
                this.layer = NOT_STARTED;
                this.setChanged();
                continue;
            }
            if (this.step == 0 && this.phase == 0) {
                if (chunk != null && !edge) {
                    // a section of only air passed over whole - not on the area's edge, where the wall beside it is
                    // looked over at every height (passed over, a cave's mouth beside a big cave, and in its rounds
                    // over cleared chunks all but the floor, went unstopped: 511 after a 65 x 65 dig)
                    int index = chunk.getSectionIndex(this.layer);
                    if (index >= 0 && index < chunk.getSectionsCount() && chunk.getSection(index).hasOnlyAir()) {
                        this.layer = Math.max(grid.floor(), chunk.getSectionYFromSectionIndex(index) << 4) - 1;
                        continue;
                    }
                }
                this.takeEntities(level, grid, cell);
            }
            BlockPos pos = new BlockPos(grid.minX(cell) + this.step % grid.size(), this.layer, grid.minZ(cell) + this.step / grid.size());
            Step result = this.phase == 0 ? this.liquids(level, grid, cell, pos, budget - dugNow) : this.dig(level, chunk, pos, budget - dugNow, actor, tool);
            if (result == Step.OUT_OF_POWER) {
                this.credit(level);
                return TecStatus.NO_POWER;
            }
            if (result == Step.OUT_OF_TIME) {
                break;
            }
            if (result == Step.DUG) {
                dugNow++;
                if (this.sweep > 0) {
                    this.found++;
                }
            }
            if (++this.step >= grid.area()) {
                this.step = 0;
                if (this.phase == 0) {
                    this.phase = 1;
                } else {
                    this.phase = 0;
                    this.layer--;
                }
            }
            if (this.storeFull()) {
                break;
            }
            if (++looked % CLOCK_EVERY == 0 && System.nanoTime() > deadline) {
                break;
            }
        }
        this.credit(level);
        return TecStatus.QUARRYING;
    }

    /** Its owner's statistics and works, for the blocks dug this tick, at once. */
    private void credit(ServerLevel level) {
        this.keepPlain();
        if (this.quarried > 0) {
            dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.BLOCKS_QUARRIED, this.quarried);
            dev.nooktech.advancement.TecWorks.worked(level, this.owner(), dev.nooktech.advancement.TecWorks.Kind.QUARRY);
            this.quarried = 0;
        }
        this.setChanged();
    }

    /** The highest block in cell {@code cell}'s chunk ({@code chunk}, in play), or the test grid's top. */
    private int top(@Nullable LevelChunk chunk, Grid grid) {
        if (grid.top() != null) {
            return grid.top();
        }
        if (chunk == null) {
            return grid.floor() - 1;
        }
        int top = NOT_STARTED;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                top = Math.max(top, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
            }
        }
        return top;
    }

    /** Whether {@code pos} is its own block, or what serves it beside it ({@link Quarries#serves}: its containers, its power): never dug. */
    private boolean ownOrBeside(Level level, BlockPos pos) {
        return pos.equals(this.worldPosition) || Quarries.serves(level, this.worldPosition, pos);
    }

    /**
     * A place's first pass: at the chunk's edge, the liquid beside it outside the whole area walled off; and a liquid in
     * it taken out, a waterlogged block's water let out.
     */
    private Step liquids(ServerLevel level, Grid grid, int cell, BlockPos pos, int budget) {
        int local = this.step;
        int size = grid.size();
        boolean edge = local % size == 0 || local % size == size - 1 || local / size == 0 || local / size == size - 1;
        if (edge) {
            Step walled = this.wallOff(level, grid, cell, pos, budget);
            if (walled != Step.PASSED) {
                return walled;
            }
        }
        BlockState state = level.getBlockState(pos);
        if (state.getFluidState().isEmpty() || this.ownOrBeside(level, pos)) {
            return Step.PASSED;
        }
        BlockState into;
        if (state.getBlock() instanceof LiquidBlock) {
            into = Blocks.AIR.defaultBlockState();
        } else if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            into = state.setValue(BlockStateProperties.WATERLOGGED, false);
        } else {
            return Step.PASSED; // a liquid in a block that keeps it: dug with the block in the second pass
        }
        if (budget <= 0) {
            return Step.OUT_OF_TIME;
        }
        if (this.energyStored() < QuarryBlockEntity.LIQUID_FE) {
            this.rate = QuarryBlockEntity.LIQUID_FE;
            return Step.OUT_OF_POWER;
        }
        if (this.owner != null && !Permission.mayBreak(level, pos, Permission.actor(level, this.owner))) {
            return Step.PASSED;
        }
        if (!clear(level, pos, into)) {
            return Step.PASSED;
        }
        this.addEnergy(-QuarryBlockEntity.LIQUID_FE);
        this.spent += QuarryBlockEntity.LIQUID_FE;
        this.dug++;
        return Step.DUG;
    }

    /**
     * The liquid lying against {@code pos} from outside the whole area turned to its seal - cobblestone, stone, Fine Glass
     * ({@link Seal}) - (a waterlogged block's water let out), as the Quarry walls it: never inside the area - a chunk beside it to be dug has its liquid taken out when
     * it is dug, and liquid run into a chunk already cleared is taken out by the next round over it. Until 2026-12-03
     * it walled off the liquid outside its own chunk, and water run into a cleared chunk from the next became cobblestone
     * pillars in the hole, never dug again.
     * <p>
     * A cave's mouth there is stopped with its seal too, the same one cell outside (the user, 2026-12-03: 「おすすめで直して
     * いいです」, of the ways put to them): liquid that has not moved yet when the area is dug - a chunk never run before
     * keeps it waiting, and it starts once someone comes near - would run in by it later (after a whole-map dig and its
     * rounds left nothing, a player walking the rim for ten minutes brought 126 lava down the east wall). A mouth is an
     * opening - air, or what a liquid washes away (grass, vines, glow lichen) - under the ground of its column, so the
     * open air over the rim, under a tree and under anything built over it is left as it is.
     * <p>
     * What stands in a mouth and is no wall to a liquid - a torch, a mushroom, a cobweb, redstone dust: what the game's
     * liquids wash away ({@link #washedAway}) - is broken as a block dug and taken in, and the mouth stopped (the user,
     * 2026-12-22: 「いいよ、ふさいで」; until then such a cell was left, and a liquid could come in by it: a mineshaft's
     * torches and cobwebs where it crosses the pit's wall). What a block set there replaces (grass, vines) goes as it did.
     */
    private Step wallOff(ServerLevel level, Grid grid, int cell, BlockPos pos, int budget) {
        BlockState seal = this.sealState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(side);
            if (this.inArea(grid, next.getX(), next.getZ()) || !level.isLoaded(next) || !level.getWorldBorder().isWithinBounds(next)) {
                continue;
            }
            BlockState state = level.getBlockState(next);
            BlockState into;
            boolean taken = false;
            if (state.getFluidState().isEmpty()) {
                if (!mouth(level, next, state)) {
                    continue;
                }
                into = seal;
                taken = takenFromMouth(state);
            } else if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
                into = state.setValue(BlockStateProperties.WATERLOGGED, false);
            } else if (state.getDestroySpeed(level, next) >= 0 && !state.hasBlockEntity()) {
                into = seal;
            } else {
                continue;
            }
            if (!this.drawRights().couldBreak(level, this.worldPosition, next, this.owner) || this.anotherDigs(level, next)
                    || taken && this.ownOrBeside(level, next)) {
                continue;
            }
            // its seal set - a mouth stopped, or a liquid turned - is a block placed: asked as a placing too, so a claim
            // that forbids only placing keeps its air or its water (the 2026-12-04 review for a mouth; the 2026-12-05 one
            // for a liquid, and for a quarry of no one's, asked as Nookworks' anonymous player)
            if (into == seal && !Permission.mayPlace(level, next, side, Permission.actor(level, this.owner), into)) {
                continue;
            }
            if (budget <= 0) {
                return Step.OUT_OF_TIME;
            }
            if (this.energyStored() < QuarryBlockEntity.LIQUID_FE) {
                this.rate = QuarryBlockEntity.LIQUID_FE;
                return Step.OUT_OF_POWER;
            }
            if (taken) {
                // what stands in the mouth - a torch, a mushroom, a cobweb - broken as a block dug is, asked of its owner as
                // one is (once there is the time and the power), and taken in with what comes loose round it
                Player actor = Permission.actor(level, this.owner);
                if (this.owner != null && !Permission.mayBreak(level, next, actor) || !this.breakSlowly(level, next, state, actor, this.tool(level))) {
                    continue;
                }
            }
            if (!level.setBlock(next, into, Block.UPDATE_CLIENTS)) {
                continue;
            }
            this.addEnergy(-QuarryBlockEntity.LIQUID_FE);
            this.spent += QuarryBlockEntity.LIQUID_FE;
            if (this.sweep > 0) {
                this.found++;
            }
            this.setChanged();
        }
        return Step.PASSED;
    }

    /**
     * The natural terrain caves are cut through ({@code data/nooktech/tags/block/quarry_ground.json}, tools/gen_data.py):
     * with the dimension's own stone ({@link QuarrySeals#ground}), the only blocks {@link #mouth} takes for the ground over
     * a cave; a data pack adds its own.
     */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, dev.nooktech.NookTech.id("quarry_ground"));

    /**
     * Whether {@code state} at {@code pos}, just outside the area, is a cave's mouth onto it: an opening (air, what a block
     * set there replaces, or what a liquid would wash away - {@link #washedAway}, but for a block with a block entity,
     * the ground itself and what the machines never dig)
     * under the ground of its column - its highest block of natural terrain ({@link #GROUND}), so
     * neither the sky over the rim nor the room under a tree, a huge mushroom or anything built counts - or its dimension's
     * own stone (another mod's world's, no tag naming it). The ground was
     * first the highest block in the way with leaves left out, and the air under an oak's branch, a huge mushroom's cap
     * (the user, 2026-12-09: 「空間じゃないところ（木の下とか）まで丸石で埋めちゃう」「キノコの下もなってるね」), then, with
     * the parts of trees and huge mushrooms left out too, under a row of barrels over the rim (the same day: 「上に樽とか
     * あるとガラスできちゃうね」) was taken for a mouth and filled; a roofed room's air was too (2026-12-04, kept then
     * for want of a way to tell it from a cave's).
     */
    static boolean mouth(Level level, BlockPos pos, BlockState state) {
        // what a liquid washes away, but: a block with a block entity (a skull, a comparator: Nookworks' placing question
        // sets the seal there and back to ask, and would take it out and in again at each asking); the ground itself
        // (powder snow is terrain and washed away both: a grove's snow beside the pit stays snow); what is never dug
        if (!state.isAir() && !(state.canBeReplaced() && !state.hasBlockEntity())
                && !(washedAway(state) && !state.hasBlockEntity() && !QuarrySeals.ground(level, state) && !NotDug.leaves(state)
                        && state.getDestroySpeed(level, pos) >= 0)) {
            return false;
        }
        // down from the column's highest block (a GameTest's barrier roof, a tree, a build) to its terrain
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(pos.getX(), level.getHeight(Heightmap.Types.WORLD_SURFACE,
                pos.getX(), pos.getZ()) - 1, pos.getZ());
        while (at.getY() > pos.getY() && !QuarrySeals.ground(level, level.getBlockState(at))) {
            at.move(Direction.DOWN);
        }
        return pos.getY() < at.getY();
    }

    /**
     * Whether a flowing liquid would wash {@code state} away, by the game's own rule (FlowingFluid's canHoldAnyFluid): a
     * block of its tag that takes no liquid into itself - a torch, a mushroom, a cobweb, a carpet, a lever, redstone dust.
     * What takes water into itself (a rail, a sign, a ladder, scaffolding) is gone round by a flow: no opening.
     */
    static boolean washedAway(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && state.is(BlockTags.WASHED_AWAY_BY_FLUIDS)
                && !(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlockContainer);
    }

    /**
     * Whether what stands in a mouth ({@link #mouth}) is broken as a block dug and taken in before its seal is set: all
     * but air and what a block set there replaces.
     */
    static boolean takenFromMouth(BlockState state) {
        return !state.isAir() && !state.canBeReplaced();
    }

    /** Whether cell {@code cell} has outside the area on a side: the map's edge, its own chunk, one not chosen or denied. */
    private boolean touchesOutside(int cell) {
        int column = cell % SIDE;
        int row = cell / SIDE;
        return !this.clears(column - 1, row) || !this.clears(column + 1, row) || !this.clears(column, row - 1) || !this.clears(column, row + 1);
    }

    /** Whether the cell at {@code column}, {@code row} of the map is one it clears: on the map, chosen, not denied. */
    private boolean clears(int column, int row) {
        if (column < 0 || row < 0 || column >= SIDE || row >= SIDE) {
            return false;
        }
        int cell = row * SIDE + column;
        return this.chosen.get(cell) && !this.denied.get(cell);
    }

    /** The highest ground in the columns just outside cell {@code cell} on the area's side, where loaded; the floor for none. */
    private int outsideTop(ServerLevel level, Grid grid, int cell) {
        int top = grid.floor() - 1;
        int minX = grid.minX(cell);
        int minZ = grid.minZ(cell);
        int size = grid.size();
        int column = cell % SIDE;
        int row = cell / SIDE;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < size; i++) {
            int[][] beside = {
                    {column - 1, row, minX - 1, minZ + i}, {column + 1, row, minX + size, minZ + i},
                    {column, row - 1, minX + i, minZ - 1}, {column, row + 1, minX + i, minZ + size}};
            for (int[] side : beside) {
                if (!this.clears(side[0], side[1]) && level.isLoaded(at.set(side[2], 0, side[3]))) {
                    top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, side[2], side[3]) - 1);
                }
            }
        }
        return grid.top() != null ? Math.min(top, grid.top()) : top;
    }

    /**
     * Whether another Large Quarry in {@code level} clears the chunk {@code pos} is in: no wall set there, so two
     * areas side by side are not walled into each other's pits - the one that dug last left cobblestone pillars in the
     * other's (the 2026-12-04 review). Liquid between them is each one's to take out of its own chunks.
     */
    private boolean anotherDigs(ServerLevel level, BlockPos pos) {
        for (LargeQuarryBlockEntity other : Quarries.largeLoaded()) {
            if (other != this && !other.isRemoved() && other.level == level && other.inArea(other.grid(), pos.getX(), pos.getZ())) {
                return true;
            }
        }
        // and one not loaded now - a finished one far off has let its chunks go - by the dimension's index of areas
        return LargeQuarryAreas.of(level).unloadedDigs(level, this.worldPosition, pos.getX(), pos.getZ());
    }

    /** Whether another Large Quarry, loaded or not, digs where {@code pos} is: no wall set there. For tests. */
    public boolean anotherDigsForTest(BlockPos pos) {
        return this.level instanceof ServerLevel server && this.anotherDigs(server, pos);
    }

    /** Whether ({@code x}, {@code z}) lies in a chunk it clears: chosen and not denied (the Quarry's inArea). */
    private boolean inArea(Grid grid, int x, int z) {
        int column = Math.floorDiv(x - grid.originX(), grid.size());
        int row = Math.floorDiv(z - grid.originZ(), grid.size());
        if (column < 0 || row < 0 || column >= SIDE || row >= SIDE) {
            return false;
        }
        int cell = row * SIDE + column;
        return this.chosen.get(cell) && !this.denied.get(cell);
    }

    /**
     * A place's second pass: whatever is there dug, as the Quarry digs it - bedrock and what no tool breaks passed, its own
     * block and what stands beside it, and a block its owner may not break, asked of it alone (left standing). A block of
     * a gate's frame dug puts the gate out ({@link #tellGate}).
     */
    private Step dig(ServerLevel level, @Nullable LevelChunk chunk, BlockPos pos, int budget, Player actor, ItemStack tool) {
        BlockState state;
        if (chunk != null) {
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(pos.getY()));
            state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
        } else {
            state = level.getBlockState(pos);
        }
        if (state.isAir()) {
            return Step.PASSED;
        }
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || NotDug.leaves(state) || this.ownOrBeside(level, pos)) {
            return Step.PASSED;
        }
        boolean liquid = state.getBlock() instanceof LiquidBlock;
        int cost = liquid ? QuarryBlockEntity.LIQUID_FE : this.cost(hardness);
        if (!liquid) {
            this.blockCost = cost;
        }
        if (budget <= 0) {
            return Step.OUT_OF_TIME;
        }
        if (this.energyStored() < cost) {
            this.rate = cost;
            return Step.OUT_OF_POWER;
        }
        if (this.owner != null && (!Permission.mayBreak(level, pos, actor)
                || !dev.nooktech.ropeway.RopewayStationBlock.mayBreakWhole(level, pos, state, actor, pos))) {
            this.protectedLeft++;
            return Step.PASSED;
        }
        // its power paid and its drops taken only once it is gone: a change refused leaves the block and costs nothing
        if (liquid) {
            if (!clear(level, pos, Blocks.AIR.defaultBlockState())) {
                return Step.PASSED;
            }
        } else {
            if (state.hasBlockEntity() || state.getBlock() instanceof dev.nooktech.ropeway.RopewayStationBlock) {
                if (!this.breakSlowly(level, pos, state, actor, tool)) {
                    return Step.PASSED;
                }
            } else {
                if (!clear(level, pos, Blocks.AIR.defaultBlockState())) {
                    return Step.PASSED;
                }
                if (net.minecraft.world.level.portal.PortalShape.FRAME.test(state)) {
                    tellGate(level, pos);
                }
                ItemStack[] once = this.dropsOnce.get(state);
                if (once == null) {
                    once = PlainDrops.plain(level, state)
                            ? Block.getDrops(state, level, pos, null, actor, tool).stream().map(ItemStack::copy).toArray(ItemStack[]::new) : ROLLED;
                    this.dropsOnce.put(state, once);
                }
                if (once == ROLLED) {
                    for (ItemStack drop : Block.getDrops(state, level, pos, null, actor, tool)) {
                        this.take(drop);
                    }
                } else {
                    for (ItemStack drop : once) {
                        this.take(drop); // read only: counted, never changed
                    }
                }
            }
            this.lastDug = pos;
            this.lastState = state;
            this.quarried++;
        }
        this.addEnergy(-cost);
        this.spent += cost;
        this.dug++;
        return Step.DUG;
    }

    /**
     * A block with a block entity (a chest, a spawner, another's machine) or a Ropeway Station's frame broken as the
     * Quarry breaks one: its drops, what spills out of it or breaks beside it, and a Storage Barrel's spill still to come,
     * taken in.
     */
    private boolean breakSlowly(ServerLevel level, BlockPos pos, BlockState state, Player actor, ItemStack tool) {
        if (state.getBlock() instanceof dev.nooktech.ropeway.RopewayStationBlock
                && state.getValue(dev.nooktech.ropeway.RopewayStationBlock.PART) > 0) {
            BlockPos foot = pos.below(state.getValue(dev.nooktech.ropeway.RopewayStationBlock.PART));
            BlockState footState = level.getBlockState(foot);
            if (footState.is(state.getBlock()) && this.breakSlowly(level, foot, footState, actor, tool)
                    && !level.getBlockState(pos).is(state.getBlock())) {
                // its frame went with its foot, in the foot's own change: this block of it is dug. Asked to change
                // again - air into air - the level says no, which is no refusal (read as one, the station was taken
                // in unpaid and uncounted: seen 2026-12-26)
                return true;
            }
        }
        BlockEntity entity = level.getBlockEntity(pos);
        List<ItemStack> got = new ArrayList<>(Block.getDrops(state, level, pos, entity, actor, tool));
        AABB round = new AABB(pos).inflate(1.5);
        java.util.Set<ItemEntity> before = new java.util.HashSet<>(level.getEntitiesOfClass(ItemEntity.class, round));
        if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) {
            return false; // refused: it stands, nothing taken
        }
        for (ItemEntity spilled : level.getEntitiesOfClass(ItemEntity.class, round, e -> e.isAlive() && !before.contains(e))) {
            got.add(spilled.getItem().copy());
            spilled.discard();
        }
        got.addAll(dev.nookworks.storage.StorageSpill.takePending(level, pos));
        got.forEach(this::take);
        return true;
    }

    /**
     * The containers and decorations that are entities in cell {@code cell} at its layer, taken as the Quarry takes them:
     * a chest minecart or boat broken, item frames, paintings and armor stands, what they held and themselves taken in;
     * a fixed or invulnerable frame too, which no blow takes down ({@link QuarryBlockEntity#takeFrame}).
     */
    private void takeEntities(ServerLevel level, Grid grid, int cell) {
        AABB box = new AABB(grid.minX(cell), this.layer, grid.minZ(cell), grid.minX(cell) + grid.size(), this.layer + 3, grid.minZ(cell) + grid.size());
        List<Entity> found = level.getEntities((Entity) null, box, entity -> entity.isAlive() && (entity instanceof ItemFrame
                || !entity.isInvulnerable() && (entity instanceof VehicleEntity && entity instanceof ContainerEntity && !entity.isVehicle()
                        || entity instanceof HangingEntity || entity instanceof ArmorStand stand && !stand.isMarker() || entity instanceof RopeKnotEntity)));
        for (Entity entity : found) {
            BlockPos at = entity instanceof HangingEntity hanging ? hanging.getPos().relative(hanging.getDirection().getOpposite())
                    : entity instanceof RopeKnotEntity knot ? knot.getPos() : entity.blockPosition();
            if (!grid.contains(cell, at.getX(), at.getZ())) {
                continue;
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
                for (int i = 0; i < 2 && entity.isAlive(); i++) {
                    entity.hurtServer(level, blow, entity instanceof VehicleEntity ? 1000.0F : 1.0F);
                }
                if (entity.isAlive() && entity instanceof ItemFrame frame) {
                    QuarryBlockEntity.takeFrame(level, frame, this::take);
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
     * Sand or gravel caught falling anywhere in cell {@code cell}'s column, taken as the blocks they are, dug: a block
     * set falling in a chunk its tickets keep loaded but not running its entities (a buried chest broken beside it, an
     * ocean ruin's) hangs in the air until someone comes near, then lands in the cleared hole (267 on a 65 x 65 dig's
     * floor, after a walk round its rim). Asked of its owner's claims where it hangs, as a block is.
     */
    private void takeFalling(ServerLevel level, Grid grid, int cell, Player actor, ItemStack tool) {
        int top = grid.top() != null ? grid.top() + 3 : level.getMaxY() + 1;
        AABB box = new AABB(grid.minX(cell), grid.floor(), grid.minZ(cell), grid.minX(cell) + grid.size(), top, grid.minZ(cell) + grid.size());
        for (net.minecraft.world.entity.item.FallingBlockEntity falling : level.getEntitiesOfClass(net.minecraft.world.entity.item.FallingBlockEntity.class,
                box, Entity::isAlive)) {
            BlockPos at = falling.blockPosition();
            if (!grid.contains(cell, at.getX(), at.getZ()) || this.owner != null && !Permission.mayBreak(level, at, actor)) {
                continue; // (one beside it, touching its column, is the next cell's or outside the area)
            }
            for (ItemStack drop : Block.getDrops(falling.getBlockState(), level, at, null, actor, tool)) {
                this.take(drop);
            }
            falling.discard();
            if (this.sweep > 0) {
                this.found++;
            }
            this.setChanged();
        }
    }

    // ---------------------------------------------------------------- what it holds, and hands on

    /** Into what it holds, unless its discard filter marks it to void. */
    private void take(ItemStack stack) {
        if (stack.isEmpty() || this.discards(stack)) {
            return;
        }
        if (stack.isComponentsPatchEmpty()) {
            // a plain drop counted by its item, at an identity hash; into held at the end of the tick's digging
            this.plain.addTo(stack.getItem(), stack.getCount());
        } else {
            this.hold(ItemResource.of(stack), stack.getCount());
        }
        this.heldCount += stack.getCount();
    }

    /** {@code count} more of {@code kind} into {@link #held}: a kind with data of its own new there counted ({@link #dataKinds}). */
    private void hold(ItemResource kind, long count) {
        if (this.held.addTo(kind, count) == 0 && !kind.isComponentsPatchEmpty()) {
            this.dataKinds++;
        }
    }

    /** The plain drops of the tick's digging put into {@link #held}: a kind a hash of its components, not a block. */
    private void keepPlain() {
        if (this.plain.isEmpty()) {
            return;
        }
        for (it.unimi.dsi.fastutil.objects.Reference2LongMap.Entry<net.minecraft.world.item.Item> entry : this.plain.reference2LongEntrySet()) {
            this.hold(ItemResource.of(entry.getKey()), entry.getLongValue());
        }
        this.plain.clear();
    }

    /**
     * A block a gate's frame may be made of was dug at {@code dug}: what stands beside it that no tool breaks - the gate
     * itself, passed as bedrock is - is told that its neighbour is gone, as the level tells it, so a gate goes out with
     * its frame, in the area or beside it, as it does when the Quarry digs one (the user, 2026-12-22, with a picture of a
     * gate left lit in a dug pit, its frame gone: {@link #clear} tells nothing round a block). The rest of the gate goes
     * out by the game's own telling.
     */
    private static void tellGate(ServerLevel level, BlockPos dug) {
        BlockPos.MutableBlockPos beside = new BlockPos.MutableBlockPos();
        for (Direction side : Direction.values()) {
            beside.setWithOffset(dug, side);
            // only a chunk that is here now: one still coming in would be waited for, on this thread
            if (level.getChunkSource().getChunkNow(beside.getX() >> 4, beside.getZ() >> 4) == null) {
                continue;
            }
            BlockState state = level.getBlockState(beside);
            if (!state.isAir() && state.getDestroySpeed(level, beside) < 0) {
                BlockState now = state.updateShape(level, level, beside, side.getOpposite(), dug, Blocks.AIR.defaultBlockState(), level.getRandom());
                Block.updateOrDestroy(state, now, level, beside.immutable(), Block.UPDATE_ALL);
            }
        }
    }

    /** {@code pos} set to {@code into} with nothing round it updated, the clients told (the chunk's change list, as the level does). */
    private static boolean clear(ServerLevel level, BlockPos pos, BlockState into) {
        if (level.setBlock(pos, into, FAST)) {
            level.getChunkSource().blockChanged(pos);
            return true;
        }
        return false;
    }

    /**
     * What it holds that its discard filter marks, voided, as the Quarry's (QuarryBlockEntity#voidMarked; the user,
     * 2026-12-22): as the filter changes, and as it is loaded.
     */
    private void voidMarked() {
        var kinds = this.held.object2LongEntrySet().iterator();
        while (kinds.hasNext()) {
            var kind = kinds.next();
            if (this.discards(kind.getKey().toStack())) {
                this.heldCount -= kind.getLongValue();
                if (!kind.getKey().isComponentsPatchEmpty()) {
                    this.dataKinds--;
                }
                kinds.remove();
            }
        }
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

    /** What it holds for want of room, by kind (a copy). */
    public Object2LongLinkedOpenHashMap<ItemResource> held() {
        return new Object2LongLinkedOpenHashMap<>(this.held);
    }

    /** How many items it holds for want of room. */
    public long heldCount() {
        return this.heldCount;
    }

    /** How many of them it could not hand on: none while a redstone signal holds what it dug (QuarryBlockEntity#unsent). */
    public long unsent() {
        return this.holdsOutput() ? 0 : this.heldCount;
    }

    /** How many of the kinds it holds have data of their own: at {@link #MAX_DATA_KINDS} its store is full. */
    public int dataKinds() {
        return this.dataKinds;
    }

    /** What it holds, handed on: below, then at its sides, as much as each takes; with nothing moved, again a hopper's beat later. */
    private void flush(ServerLevel level, BlockPos pos) {
        if (this.held.isEmpty() || level.getGameTime() < this.retryAt || this.holdsOutput()) {
            return;
        }
        List<ResourceHandler<ItemResource>> outputs = this.outputs(level, pos);
        if (outputs.isEmpty()) {
            this.retryAt = level.getGameTime() + BEAT;
            return;
        }
        // FLUSH_KINDS of its kinds tried, from where the last handing on left off: every kind comes round, and a full output
        // costs a few kinds' trying a time, not all of them
        int kinds = this.held.size();
        int from = Math.floorMod(this.flushFrom, kinds);
        int trying = Math.min(FLUSH_KINDS, kinds);
        ItemResource[] tried = new ItemResource[trying];
        long[] counts = new long[trying];
        int n = 0;
        int index = 0;
        for (Object2LongMap.Entry<ItemResource> entry : this.held.object2LongEntrySet()) {
            if (Math.floorMod(index++ - from, kinds) < trying) {
                tried[n] = entry.getKey();
                counts[n++] = entry.getLongValue();
            }
        }
        // what went out of each kind, taken from what it holds only once the whole is committed: a container's handler
        // throwing halfway undoes the moving, and nothing is lost from its count (the 2026-12-04 review)
        it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<ItemResource> out = new it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<>();
        try (Transaction tx = Transaction.openRoot()) {
            // a kind into the first that takes it, the rest of it on into the next: a barrel filled before the next
            for (int k = 0; k < n; k++) {
                long left = counts[k];
                for (int i = 0; i < outputs.size() && left > 0; i++) {
                    int put = ResourceHandlerUtil.insertStacking(outputs.get(i), tried[k], (int) Math.min(Integer.MAX_VALUE, left), tx);
                    if (put > 0) {
                        out.addTo(tried[k], put);
                        left -= put;
                    }
                }
            }
            tx.commit();
        }
        this.flushFrom = from + trying;
        for (Object2LongMap.Entry<ItemResource> gone : out.object2LongEntrySet()) {
            long left = this.held.getLong(gone.getKey()) - gone.getLongValue();
            if (left <= 0) {
                this.held.removeLong(gone.getKey());
                if (!gone.getKey().isComponentsPatchEmpty()) {
                    this.dataKinds--;
                }
            } else {
                this.held.put(gone.getKey(), left);
            }
            this.heldCount -= gone.getLongValue();
        }
        if (!out.isEmpty()) {
            this.triedSince = 0;
            this.roundsMissed = 0;
            this.retryAt = 0;
            this.setChanged();
        } else if ((this.triedSince += trying) < kinds) {
            // the rest of its kinds tried next tick: room for one of them is not waited on
            this.retryAt = level.getGameTime() + 1;
        } else {
            // every kind tried and none taken: again a beat later, twice as long each round after, up to MOST_RETRY - and
            // a share of a beat of its own on each, so full quarries loaded together drift apart rather than all trying in
            // one tick
            this.triedSince = 0;
            this.roundsMissed = Math.min(this.roundsMissed + 1, 4);
            this.retryAt = level.getGameTime() + Math.min(MOST_RETRY, BEAT << (this.roundsMissed - 1)) + Math.floorMod(pos.hashCode(), BEAT);
        }
    }

    /**
     * Where it hands on what it digs, in order: below, then the sides; where a Long Hopper's intake stands, the containers
     * its line's outlets fill, straight (LongHopperIntakeBlockEntity#straightTargets) - a stack a tick through the intake
     * took a 65 x 65 dig some 27 hours - or, with no outlet of its line filling a container, the intake as any container.
     */
    private List<ResourceHandler<ItemResource>> outputs(ServerLevel level, BlockPos pos) {
        List<ResourceHandler<ItemResource>> outputs = new ArrayList<>();
        for (Direction side : OUTPUTS) {
            if (level.getBlockEntity(pos.relative(side)) instanceof dev.nooktech.hopper.LongHopperIntakeBlockEntity intake) {
                List<ResourceHandler<ItemResource>> line = intake.straightTargets(level);
                if (line != null) {
                    outputs.addAll(line);
                    continue;
                }
            }
            ResourceHandler<ItemResource> handler = outputAt(level, pos, side);
            if (handler != null) {
                outputs.add(handler);
            }
        }
        return outputs;
    }

    private boolean outputFound(ServerLevel level, BlockPos pos) {
        for (Direction side : OUTPUTS) {
            if (outputAt(level, pos, side) != null) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable ResourceHandler<ItemResource> outputAt(ServerLevel level, BlockPos pos, Direction side) {
        var handler = level.getCapability(Capabilities.Item.BLOCK, pos.relative(side), side.getOpposite());
        return handler != null ? handler : CartContainers.at(level, pos.relative(side), side.getOpposite());
    }

    // ---------------------------------------------------------------- tickets

    /** The chunks it keeps while it works: its own, the one it digs and the next few. */
    private LongSet wanted(BlockPos pos, IntList order) {
        LongSet wanted = new LongOpenHashSet();
        Grid grid = this.grid();
        wanted.add(ChunkPos.pack(pos));
        if (this.working >= 0) {
            wanted.add(ChunkPos.pack(grid.minX(this.working) >> 4, grid.minZ(this.working) >> 4));
            this.outsideBeside(grid, this.working, wanted);
        }
        int ahead = 0;
        int lookahead = this.sweep > 0 ? SWEEP_LOOKAHEAD : LOOKAHEAD;
        for (int i = 0; i < order.size() && ahead < lookahead; i++) {
            int cell = order.getInt(i);
            // a cell over the world border is passed over as it comes up: no ticket loads (or makes) its land meanwhile
            // (the review of 2026-12-05)
            if (cell != this.working && (this.level == null || this.level.getWorldBorder().isWithinBounds(
                    new AABB(grid.minX(cell), grid.floor(), grid.minZ(cell), grid.minX(cell) + grid.size(), grid.floor() + 1, grid.minZ(cell) + grid.size())))) {
                ahead++;
                wanted.add(ChunkPos.pack(grid.minX(cell) >> 4, grid.minZ(cell) >> 4));
                this.outsideBeside(grid, cell, wanted);
            }
        }
        return wanted;
    }

    /**
     * The chunks outside the area beside cell {@code cell}, put into {@code chunks}: loaded whole (generated, if new)
     * before it is worked and while it is, so the wall there is looked over, not passed by. In play only.
     */
    private void outsideBeside(Grid grid, int cell, LongSet chunks) {
        if (grid.size() != 16) {
            return;
        }
        int column = cell % SIDE;
        int row = cell / SIDE;
        int[][] beside = {{column - 1, row}, {column + 1, row}, {column, row - 1}, {column, row + 1}};
        for (int[] side : beside) {
            if (!this.clears(side[0], side[1])) {
                chunks.add(ChunkPos.pack((grid.minX(cell) >> 4) + side[0] - column, (grid.minZ(cell) >> 4) + side[1] - row));
            }
        }
    }

    /** Whether every chunk outside the area beside cell {@code cell} is loaded whole (in play; a test's grid always is). */
    private boolean outsideLoaded(ServerLevel level, Grid grid, int cell) {
        LongSet beside = new LongOpenHashSet();
        this.outsideBeside(grid, cell, beside);
        for (long chunk : beside) {
            if (level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) == null) {
                return false;
            }
        }
        return true;
    }

    /**
     * Keeps the chunks {@code wanted} and lets the rest go. One not in yet is not forced at once - NeoForge's forcing loads
     * (or makes) it on the server thread there and then, up to ten milliseconds a chunk with twenty of them at work (measured
     * 2026-12-05) - but asked to load with a ticket of its own (Quarries#AHEAD), off the thread, and forced once in; the
     * cell waits for it meanwhile (work).
     */
    private void reconcile(ServerLevel level, BlockPos pos, LongSet wanted) {
        if (this.granted.equals(wanted)) {
            return;
        }
        LongIterator kept = this.granted.iterator();
        while (kept.hasNext()) {
            long chunk = kept.nextLong();
            if (!wanted.contains(chunk)) {
                Quarries.TICKETS.forceChunk(level, pos, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, false);
                kept.remove();
            }
        }
        for (long chunk : wanted) {
            if (this.granted.contains(chunk)) {
                continue;
            }
            int x = ChunkPos.getX(chunk);
            int z = ChunkPos.getZ(chunk);
            if (level.getChunkSource().getChunkNow(x, z) == null) {
                // asked again each tick it waits (it lasts a moment past its loading if no longer asked for)
                level.getChunkSource().addTicketWithRadius(Quarries.AHEAD.get(), new ChunkPos(x, z), 0);
            } else {
                Quarries.TICKETS.forceChunk(level, pos, x, z, true, false);
                this.granted.add(chunk);
            }
        }
    }

    /** Keeps {@code chunks} and lets the rest go, as it does each tick with those it digs next. Public for tests. */
    public void keepOnly(LongSet chunks) {
        if (this.level instanceof ServerLevel server) {
            this.reconcile(server, this.worldPosition, chunks);
        }
    }

    /** The tickets the world's save held for it as it opened (Quarries): kept or let go of on its next tick. */
    void adopt(LongSet chunks) {
        this.granted.addAll(chunks);
    }

    /** The chunks it would keep working now: its own, the one it digs and the next {@link #LOOKAHEAD}. Public for tests. */
    public LongSet ticketsWanted() {
        return this.wanted(this.worldPosition, this.order());
    }

    /** Whether it holds a ticket on {@code chunk} now. */
    public boolean keeps(ChunkPos chunk) {
        return this.granted.contains(chunk.pack());
    }

    /** How many chunks it keeps loaded now. */
    public int keptCount() {
        return this.granted.size();
    }

    // ---------------------------------------------------------------- screen, Jade, saving

    @Override
    public void openScreen(Player player) {
        LargeQuarryMenu.open(player, this);
    }

    @Override
    public int guiEnergyRate() {
        return this.rate;
    }

    @Override
    public int guiExtra() {
        return this.pace;
    }

    /** Blocks it dug over the last second. */
    public int pace() {
        return this.pace;
    }

    /** Its status, what it waits for with its chunks let go, the chunks cleared, its pace, how its drops are set. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Component waitsFor = QuarryBlockEntity.letGoLine(this.letGo, this.machineStatus(), this.goOnAt);
        if (waitsFor != null) {
            lines.accept(waitsFor.copy().withColor(TecText.QUIET));
        }
        Component holds = QuarryBlockEntity.stillHolds(this.machineStatus(), this.unsent());
        if (holds != null) {
            lines.accept(holds.copy().withColor(TecText.WARN));
        }
        if (!this.chosen.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.large_quarry.cleared", TecText.number(this.clearedCount()), TecText.number(this.chosenCount()))
                    .withColor(TecText.QUIET));
        }
        if (this.machineStatus() == TecStatus.QUARRYING) {
            if (this.sweep > 0) {
                lines.accept(Component.translatable("gui.nooktech.large_quarry.sweeping", TecText.number(this.sweep)).withColor(TecText.QUIET));
            }
            lines.accept(Component.translatable("gui.nooktech.quarry.pace", TecText.number(this.pace)).withColor(TecText.QUIET));
        }
        if (this.protectedLeft > 0) {
            lines.accept(Component.translatable("gui.nooktech.quarry.protected_left", TecText.number(this.protectedLeft)).withColor(TecText.QUIET));
        }
        lines.accept(Component.translatable("gui.nooktech.large_quarry.drops_now", this.drops.label()).withColor(TecText.QUIET));
    }

    /** The time its last tick's digging took, in microseconds (a prototype's figure, for measuring it). */
    public int lastMicros() {
        return this.lastMicros;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[0];
    }

    /** A comparator reads what it holds back: 0 with nothing, 1 to 15 as it fills toward {@link #BUFFER_ITEMS}. */
    @Override
    public int comparatorSignal() {
        return this.heldCount <= 0 ? 0 : (int) Math.min(15, 1 + 14 * this.heldCount / BUFFER_ITEMS);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) {
            Quarries.loaded(this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        if (this.areaChanged) {
            this.indexArea(); // its area as it is, for those that wall beside it while it is away
        }
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel) { // a client's copy goes on the client's thread, and was never on the list
            Quarries.unloaded(this);
        }
    }

    @Override
    public void beforeCarried(ServerLevel level) {
        this.reconcile(level, this.worldPosition, new LongOpenHashSet());
        this.areaChanged = false;
        LargeQuarryAreas.of(level).remove(this.worldPosition); // set down again, it is indexed where it stands
    }

    /** Set down again, anywhere: its job is over, as the Quarry's (its map is drawn round its own chunk). */
    @Override
    public void afterPut(ServerLevel level, net.minecraft.world.level.block.Rotation rotation) {
        this.chosen.clear();
        this.areaChanged = true;
        this.done.clear();
        this.unseen.clear();
        this.denied.clear();
        this.swept.clear();
        this.sweep = 0;
        this.found = 0;
        this.tidy = false;
        this.started = false;
        this.goOn();
        this.working = -1;
        this.layer = NOT_STARTED;
        this.phase = 0;
        this.step = 0;
        this.setChanged();
    }

    /**
     * Broken, it lets go of its chunks. What it held back goes in its item (a keeper's, as its power), not on the ground:
     * a full store dropped was some two thousand stacks at once, the server standing still half a minute (the 2026-12-04
     * self-review).
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            this.reconcile(server, pos, new LongOpenHashSet());
            this.areaChanged = false;
            LargeQuarryAreas.of(server).remove(pos);
        }
    }

    /** What it holds, by kind. */
    private List<HeldKind> heldKinds() {
        List<HeldKind> list = new ArrayList<>();
        this.held.object2LongEntrySet().forEach(entry -> list.add(new HeldKind(entry.getKey(), entry.getLongValue())));
        return List.copyOf(list);
    }

    /** Holds {@code kinds} instead of what it held. */
    private void holdOnly(List<HeldKind> kinds) {
        this.held.clear();
        this.heldCount = 0;
        this.dataKinds = 0;
        for (HeldKind entry : kinds) {
            if (!entry.resource().isEmpty() && entry.count() > 0) {
                this.hold(entry.resource(), entry.count());
                this.heldCount += entry.count();
            }
        }
    }

    /** What it holds, into its item when it is broken (as its power is), and its own again when it is set down. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!this.held.isEmpty()) {
            components.set(TecComponents.LARGE_QUARRY_HELD.get(), this.heldKinds());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        List<HeldKind> kinds = components.get(TecComponents.LARGE_QUARRY_HELD.get());
        if (kinds != null) {
            this.holdOnly(kinds);
        }
    }

    /** What its item keeps as components is left out of the block's data copied with it (a creative pick). */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("held");
    }

    private static int[] cells(BitSet set) {
        return set.stream().toArray();
    }

    private static void cells(BitSet set, int[] cells) {
        set.clear();
        for (int cell : cells) {
            if (cell >= 0 && cell < CELLS && cell != CENTRE) {
                set.set(cell);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putIntArray("chunks", cells(this.chosen));
        output.putIntArray("cleared", cells(this.done));
        if (!this.unseen.isEmpty()) {
            output.putIntArray("unseen", cells(this.unseen));
        }
        output.putBoolean("tidy", this.tidy);
        output.putString("drops", this.drops.id());
        output.putString("seal", this.seal.id());
        if (this.sweep > 0) {
            output.putInt("sweep", this.sweep);
            output.putInt("found", this.found);
            output.putIntArray("swept", cells(this.swept));
        }
        output.putBoolean("started", this.started);
        if (this.letGo) {
            output.putBoolean("let_go", true);
            output.putInt("go_on_at", this.goOnAt);
        }
        output.putInt("working", this.working);
        output.putInt("layer", this.layer);
        output.putInt("phase", this.phase);
        output.putInt("step", this.step);
        List<ItemStack> filter = new ArrayList<>();
        for (int i = 0; i < DISCARDS; i++) {
            filter.add(this.discard.getItem(i));
        }
        output.store("discard", ItemStack.OPTIONAL_CODEC.listOf(), filter);
        if (!this.held.isEmpty()) {
            output.store("held", HeldKind.CODEC.listOf(), this.heldKinds());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        cells(this.chosen, input.getIntArray("chunks").orElse(new int[0]));
        this.areaChanged = true;
        cells(this.done, input.getIntArray("cleared").orElse(new int[0]));
        this.done.and(this.chosen);
        cells(this.unseen, input.getIntArray("unseen").orElse(new int[0]));
        this.unseen.and(this.chosen);
        this.unseen.andNot(this.done);
        this.denied.clear();
        // a quarry saved before its rounds over the cleared chunks has them due: its first Start goes over them
        this.tidy = input.getBooleanOr("tidy", false);
        this.drops = Drops.of(input.getStringOr("drops", Drops.PLAIN.id()));
        this.seal = Seal.of(input.getStringOr("seal", Seal.DUG.id()));
        this.sweep = this.tidy ? 0 : Math.max(0, Math.min(SWEEPS, input.getIntOr("sweep", 0)));
        this.found = this.sweep > 0 ? Math.max(0, input.getIntOr("found", 0)) : 0;
        cells(this.swept, this.sweep > 0 ? input.getIntArray("swept").orElse(new int[0]) : new int[0]);
        this.swept.and(this.done);
        this.started = input.getBooleanOr("started", false);
        this.letGo = this.started && input.getBooleanOr("let_go", false);
        this.goOnAt = this.letGo ? Math.max(0, input.getIntOr("go_on_at", 0)) : 0;
        this.waited = 0;
        this.working = input.getIntOr("working", -1);
        if (this.working < 0 || this.working >= CELLS || !this.chosen.get(this.working)
                || this.done.get(this.working) && (this.sweep == 0 || this.swept.get(this.working))) {
            this.working = -1;
        }
        this.layer = this.working < 0 ? NOT_STARTED : input.getIntOr("layer", NOT_STARTED);
        this.phase = input.getIntOr("phase", 0) == 1 ? 1 : 0;
        this.step = Math.max(0, input.getIntOr("step", 0));
        this.edgeCell = -1;
        this.readyCell = -1;
        List<ItemStack> filter = input.read("discard", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < DISCARDS; i++) {
            this.discard.setItem(i, i < filter.size() ? filter.get(i).copyWithCount(1) : ItemStack.EMPTY);
        }
        this.holdOnly(input.read("held", HeldKind.CODEC.listOf()).orElse(List.of()));
        this.voidMarked(); // held since before the filter looked at what it holds (1.5.0 and older)
    }
}
