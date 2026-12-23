package dev.nooktech.storage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The storage network (倉庫): Storage Terminals and Storage Cables joined face to face, and the containers touching them -
 * any block that offers its items to other mods (NeoForge's item capability) and is a store, not a machine: chests,
 * barrels, shulker boxes, Nookworks' Crate, Storage Barrels and Magnet Chest, other mods' containers; an Ender Chest shows
 * the inventory of whoever looks. Nothing is moved along the cables and nothing is kept in them: a terminal reaches into
 * the containers as a player at each would.
 * <p>
 * A network is found by walking its cables from a terminal, at most {@link #MAX_NODES} cables and terminals (so a run left
 * to wander a whole base stays cheap), and joins at most {@link #MAX_CONTAINERS} containers, the nearest first. The two
 * halves of a large chest are one container, as are two Ender Chests (one player's inventory).
 */
public final class StorageNetwork {
    public static final int MAX_CONTAINERS = 128;
    public static final int MAX_NODES = 4096;
    /** Blocks never joined as containers, for a pack to fill: a machine of another mod that offers its slots as a store would. */
    public static final TagKey<Block> NOT_STORAGE = TagKey.create(Registries.BLOCK, NookTech.id("not_storage"));
    /** Nookworks' stores, by block entity id: its other blocks with slots are machines, a kitchen, a trash can. */
    private static final Set<String> NOOKWORKS_STORES = Set.of("crate", "storage", "magnet_chest");
    /** The key of the one Ender Chest entry (what it shows is the viewer's own, wherever it stands). */
    public static final long ENDER_KEY = Long.MIN_VALUE;

    /**
     * A container joined to the network: where it stands, the face of it the network touches (asked for its slots from
     * there), and its key - its position, a large chest's by its lower half, {@link #ENDER_KEY} for the Ender Chest.
     */
    public record Member(BlockPos pos, Direction side, long key, boolean ender) {}

    /**
     * What a walk found: the containers in order, nearest first, how many more were left out, whether it ran long, and
     * whether a cable of it goes on into a chunk not loaded ({@code cut}: there is more of it than was seen).
     */
    public record Scan(List<Member> members, int leftOut, boolean tooLong, boolean cut) {
        public static final Scan EMPTY = new Scan(List.of(), 0, false, false);
    }

    /** Whether {@code state} is a part of the network itself: a cable or a terminal. */
    public static boolean isNode(BlockState state) {
        return state.getBlock() instanceof StorageCableBlock || state.getBlock() instanceof StorageTerminalBlock;
    }

    /** Walks the network from the terminal or cable at {@code start}. */
    public static Scan scan(Level level, BlockPos start) {
        return scan(level, List.of(start));
    }

    /**
     * Walks the network from each terminal or cable of {@code starts} at once (a reader's, {@link #readerStarts}: two
     * cables touching it that are not joined are one network to it), each container found once.
     */
    public static Scan scan(Level level, java.util.Collection<BlockPos> starts) {
        return walk(level, starts, null);
    }

    /**
     * What a cable says of its network when looked at (Jade): whether a Storage Terminal is on it, and how many containers
     * it joins, those past a terminal's most counted too; {@code whole} unless the walk ran long or a cable of it goes on
     * into a chunk not loaded - a terminal may stand further on than was seen.
     */
    public record Reach(boolean terminal, int containers, boolean whole) {
        /** Whether there is a thing to say: a terminal found, or all of the network seen and none on it. */
        public boolean sure() {
            return this.terminal || this.whole;
        }
    }

    /**
     * The network of the cable or terminal at {@code start}, for one looking at it (the user, 2026-12-22: chests joined by
     * cable alone showed in no terminal, and nothing said what was missing).
     */
    public static Reach reach(Level level, BlockPos start) {
        boolean[] terminal = new boolean[1];
        Scan scan = walk(level, List.of(start), terminal);
        return new Reach(terminal[0], scan.members().size() + scan.leftOut(), !scan.cut() && !scan.tooLong());
    }

    /** {@link #scan}; {@code terminal}, when given, is told whether a Storage Terminal is among what was walked. */
    private static Scan walk(Level level, java.util.Collection<BlockPos> starts, boolean @Nullable [] terminal) {
        if (starts.isEmpty()) {
            return Scan.EMPTY;
        }
        List<Member> members = new ArrayList<>();
        Set<Long> keys = new HashSet<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos start : starts) {
            if (seen.add(start)) {
                queue.add(start);
            }
        }
        int leftOut = 0;
        boolean tooLong = false;
        boolean cut = false;
        while (!queue.isEmpty()) {
            BlockPos node = queue.poll();
            BlockState nodeState = level.getBlockState(node);
            if (terminal != null && nodeState.getBlock() instanceof StorageTerminalBlock) {
                terminal[0] = true;
            }
            for (Direction dir : Direction.values()) {
                if (!StorageCableBlock.openTowards(nodeState, dir)) {
                    continue;
                }
                BlockPos next = node.relative(dir);
                if (seen.contains(next)) {
                    continue;
                }
                if (!level.isLoaded(next)) {
                    // a cable's side is open only toward something joined to it; a terminal's always is, and says nothing
                    cut |= nodeState.getBlock() instanceof StorageCableBlock;
                    continue;
                }
                BlockState there = level.getBlockState(next);
                if (isNode(there)) {
                    if (!StorageCableBlock.openTowards(there, dir.getOpposite())) {
                        continue;
                    }
                    if (seen.size() >= MAX_NODES) {
                        tooLong = true;
                        continue;
                    }
                    seen.add(next);
                    queue.add(next);
                    continue;
                }
                Member member = member(level, next, dir.getOpposite());
                if (member == null || !member.ender() && !unopened(level, next)
                        && voids(level.getCapability(Capabilities.Item.BLOCK, next, dir.getOpposite()))) {
                    continue;
                }
                if (!keys.add(member.key())) {
                    continue;
                }
                if (members.size() >= MAX_CONTAINERS) {
                    leftOut++;
                    continue;
                }
                members.add(member);
            }
        }
        return new Scan(List.copyOf(members), leftOut, tooLong, cut);
    }

    /**
     * Whether the network reached from {@code starts} (a reader's) has a Storage Terminal on it and a Stock Sensor reading
     * it: the quest book's control room. Its cables and terminals walked as {@link #scan} walks them, up to
     * {@link #MAX_NODES}.
     */
    public static boolean hasTerminalAndSensor(Level level, java.util.Collection<BlockPos> starts) {
        Set<BlockPos> seen = new HashSet<>(starts);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(starts);
        boolean terminal = false;
        boolean sensor = false;
        while (!queue.isEmpty() && !(terminal && sensor)) {
            BlockPos node = queue.poll();
            BlockState nodeState = level.getBlockState(node);
            terminal |= nodeState.getBlock() instanceof StorageTerminalBlock;
            for (Direction dir : Direction.values()) {
                BlockPos next = node.relative(dir);
                if (seen.contains(next) || !level.isLoaded(next)) {
                    continue;
                }
                BlockState there = level.getBlockState(next);
                if (there.getBlock() instanceof StockSensorBlock) {
                    sensor |= readerStarts(level, next, there).contains(node);
                    continue;
                }
                if (StorageCableBlock.openTowards(nodeState, dir) && isNode(there) && StorageCableBlock.openTowards(there, dir.getOpposite())
                        && seen.size() < MAX_NODES) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return terminal && sensor;
    }

    /**
     * Where a reader of the network at {@code pos} ({@link StorageReader}: a Stock Sensor, a Monitor Controller) reads it
     * through: the cables and terminals beside it, on a side it reads from, that are joined toward it (a cable cut there is
     * not). None for anything else.
     */
    public static List<BlockPos> readerStarts(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof StorageReader reader)) {
            return List.of();
        }
        List<BlockPos> starts = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (!reader.readsFrom(state, dir) || !level.isLoaded(next)) {
                continue;
            }
            BlockState there = level.getBlockState(next);
            if (isNode(there) && StorageCableBlock.openTowards(there, dir.getOpposite())) {
                starts.add(next.immutable());
            }
        }
        return starts;
    }

    /** The container at {@code pos}, touched on its {@code side}; null if what stands there is no store of the network's. */
    public static @Nullable Member member(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.ENDER_CHEST)) {
            return new Member(pos.immutable(), side, ENDER_KEY, true);
        }
        if (!isStorage(level, pos, state, side)) {
            return null;
        }
        return new Member(pos.immutable(), side, key(pos, state), false);
    }

    /** Whether the block at {@code pos} joins a network as a container, touched on its {@code side}. */
    public static boolean isStorage(Level level, BlockPos pos, BlockState state, @Nullable Direction side) {
        if (state.is(Blocks.ENDER_CHEST)) {
            return true;
        }
        if (isNode(state) || state.is(NOT_STORAGE)) {
            return false;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null || !isStore(entity)) {
            return false;
        }
        return level.getCapability(Capabilities.Item.BLOCK, pos, state, entity, side) != null;
    }

    /**
     * Whether {@code entity} is a store: never a machine - Nookworks' (the add-on's among them), a furnace, a brewing
     * stand, a crafter, a hopper, a dropper or a dispenser of anyone's; of vanilla's and Nookworks' only what holds
     * things to keep them (vanilla's jukebox, lectern and campfire hold one thing for their use); of another mod's anything.
     */
    public static boolean isStore(BlockEntity entity) {
        if (entity instanceof MachineBlockEntity || entity instanceof AbstractFurnaceBlockEntity || entity instanceof BrewingStandBlockEntity
                || entity instanceof CrafterBlockEntity || entity instanceof HopperBlockEntity || entity instanceof DispenserBlockEntity) {
            return false;
        }
        Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
        String namespace = id == null ? "" : id.getNamespace();
        return switch (namespace) {
            case "minecraft" -> entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity || entity instanceof ShulkerBoxBlockEntity
                    || entity instanceof ChiseledBookShelfBlockEntity || entity instanceof DecoratedPotBlockEntity || entity instanceof ShelfBlockEntity;
            case "nookworks" -> NOOKWORKS_STORES.contains(id.getPath());
            // the add-on's own: its machines never, its plain chest of a magnet yes (r21 review, D03-2: the cable refused it)
            case NookTech.MODID -> "short_range_magnet_chest".equals(id.getPath());
            default -> true;
        };
    }

    /** A container's key: its position, a large chest's that of its lower half (by position), so its two halves are one. */
    public static long key(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            return Math.min(pos.asLong(), other.asLong());
        }
        return pos.asLong();
    }

    /** The slots of {@code member} as {@code viewer} reaches them: an Ender Chest's are the viewer's own; null if gone. */
    public static @Nullable ResourceHandler<ItemResource> handler(Level level, Member member, @Nullable Player viewer) {
        if (member.ender()) {
            return viewer == null || !level.getBlockState(member.pos()).is(Blocks.ENDER_CHEST) ? null
                    : VanillaContainerWrapper.of(viewer.getEnderChestInventory());
        }
        BlockState state = level.getBlockState(member.pos());
        BlockEntity entity = level.getBlockEntity(member.pos());
        if (entity == null || entity.isRemoved() || !isStore(entity)) {
            return null;
        }
        return level.getCapability(Capabilities.Item.BLOCK, member.pos(), state, entity, member.side());
    }

    /** A container as a terminal routes items into and out of it: its slots, its settings, its place in the walk. */
    public record Link(Member member, ResourceHandler<ItemResource> handler, StorageSettings settings, int order) {
        public boolean holds(ItemResource resource) {
            return ResourceHandlerUtil.contains(this.handler, resource);
        }

        public long amountOf(ItemResource resource) {
            long amount = 0;
            for (int i = 0; i < this.handler.size(); i++) {
                if (this.handler.getResource(i).equals(resource)) {
                    amount = plus(amount, this.handler.getAmountAsLong(i));
                }
            }
            return amount;
        }
    }

    /**
     * Puts up to {@code amount} of {@code resource} into {@code links}: first into those that hold some already, then into
     * any, each time by their insert priority, highest first (the walk's order between equals); a stack fills the slots
     * holding its like before an empty one. Returns how many went in.
     */
    public static int insert(List<Link> links, ItemResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0) {
            return 0;
        }
        List<Link> ordered = new ArrayList<>(links);
        ordered.sort(Comparator.comparingInt((Link link) -> -link.settings().insert()).thenComparingInt(Link::order));
        int moved = 0;
        try (Transaction tx = Transaction.open(transaction)) {
            // priority first: within each priority, those holding it already, then the rest
            for (int from = 0; from < ordered.size() && moved < amount; ) {
                int priority = ordered.get(from).settings().insert();
                int to = from;
                while (to < ordered.size() && ordered.get(to).settings().insert() == priority) {
                    to++;
                }
                List<Link> group = ordered.subList(from, to);
                for (Link link : group) {
                    if (moved < amount && link.holds(resource)) {
                        moved += ResourceHandlerUtil.insertStacking(link.handler(), resource, amount - moved, tx);
                    }
                }
                for (Link link : group) {
                    if (moved < amount) {
                        moved += ResourceHandlerUtil.insertStacking(link.handler(), resource, amount - moved, tx);
                    }
                }
                from = to;
            }
            tx.commit();
        }
        return moved;
    }

    /**
     * Takes up to {@code amount} of {@code resource} out of {@code links}, by their extract priority, highest first (the
     * walk's order between equals). Returns how many came out.
     */
    public static int extract(List<Link> links, ItemResource resource, int amount, TransactionContext transaction) {
        if (resource.isEmpty() || amount <= 0) {
            return 0;
        }
        List<Link> ordered = new ArrayList<>(links);
        ordered.sort(Comparator.comparingInt((Link link) -> -link.settings().extract()).thenComparingInt(Link::order));
        int moved = 0;
        try (Transaction tx = Transaction.open(transaction)) {
            for (Link link : ordered) {
                if (moved >= amount) {
                    break;
                }
                if (link.holds(resource)) {
                    moved += link.handler().extract(resource, amount - moved, tx);
                }
            }
            tx.commit();
        }
        return moved;
    }

    /** How many of {@code resource} {@code links} hold together. */
    public static long count(List<Link> links, ItemResource resource) {
        long total = 0;
        for (Link link : links) {
            total = plus(total, link.amountOf(resource));
        }
        return total;
    }

    /** Two counts together, no more than a count can be: a bottomless store of another mod says the most there is. */
    static long plus(long a, long b) {
        long sum = a + b;
        return sum < 0 && a >= 0 && b >= 0 ? Long.MAX_VALUE : sum;
    }

    /** A probe for {@link #voids}: something any store takes. */
    private static final ItemResource PROBE = ItemResource.of(net.minecraft.world.item.Items.COBBLESTONE);

    /**
     * A container whose loot is not rolled yet: {@link #voids} is not asked of it. Its probe would roll the loot with no
     * player there - for a cable only looked at beside a dungeon's chest (the review of 2026-12-22) - and it is no trash
     * can.
     */
    private static boolean unopened(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RandomizableContainer loot && loot.getLootTable() != null;
    }

    /**
     * Whether {@code handler} takes things in and keeps nothing - a trash can of a mod #not_storage does not name: asked
     * with a stone put in and taken back at once, it took it, yet holds no stone at all. Not one that already holds stone
     * and takes more without holding more: a drawer of cobblestone full to its void upgrade, which keeps what it has.
     */
    public static boolean voids(@Nullable ResourceHandler<ItemResource> handler) {
        if (handler == null) {
            return false;
        }
        try (Transaction ask = Transaction.openRoot()) { // never committed
            int took = handler.insert(PROBE, 1, ask);
            return took > 0 && stone(handler) == 0;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static long stone(ResourceHandler<ItemResource> handler) {
        long held = 0;
        for (int i = 0; i < handler.size(); i++) {
            if (handler.getResource(i).equals(PROBE)) {
                held += handler.getAmountAsLong(i);
            }
        }
        return held;
    }

    /** Why a container may not be reached: {@link #FREE}, inside a claim its terminal's owner may not break ({@link #CLAIMED}), or locked by a key ({@link #KEYED}). */
    public static final int FREE = 0;
    public static final int CLAIMED = 1;
    public static final int KEYED = 2;

    /**
     * The other half of a large chest at {@code pos}, whose handler is the two halves' one: asked of a claim as the half a
     * cable meets is (the terminal, and the Stock Sensor's and Monitor's counts); null for anything else.
     */
    public static @Nullable BlockPos otherHalf(BlockState state, BlockPos pos) {
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                ? pos.relative(ChestBlock.getConnectedDirection(state)) : null;
    }

    /**
     * Whether the terminal's owner could take from the container at {@code at} for its claims: Nookworks' DrawRights asks it
     * as taking (Permission.mayTake), so a Storage Barrel too full to break by hand is no claim to it (Nookworks 1.3).
     */
    private static boolean mayReach(net.minecraft.server.level.ServerLevel level, StorageTerminalBlockEntity terminal, BlockPos at) {
        return terminal.drawRights().couldBreak(level, terminal.getBlockPos(), at, terminal.owner());
    }

    /**
     * Whether {@code terminal} may reach into {@code member} for {@code viewer}: only where its owner could break the
     * container (Nookworks' DrawRights, as its own blocks take from others: claims, spawn protection; a terminal of no owner
     * as Nookworks' own of none) - a Storage Barrel too full to break by hand counted as any other - and only a container
     * {@code viewer} could open (vanilla's lock, a large chest's either half).
     */
    public static int guard(net.minecraft.server.level.ServerLevel level, StorageTerminalBlockEntity terminal, Member member, Player viewer) {
        if (member.ender()) {
            return FREE;
        }
        if (!mayReach(level, terminal, member.pos())) {
            return CLAIMED;
        }
        BlockState state = level.getBlockState(member.pos());
        if (!opens(level.getBlockEntity(member.pos()), viewer)) {
            return KEYED;
        }
        BlockPos other = otherHalf(state, member.pos());
        if (other != null) {
            if (!mayReach(level, terminal, other)) {
                return CLAIMED;
            }
            if (!opens(level.getBlockEntity(other), viewer)) {
                return KEYED;
            }
        }
        return FREE;
    }

    private static boolean opens(@Nullable BlockEntity entity, Player viewer) {
        return !(entity instanceof net.minecraft.world.level.block.entity.BaseContainerBlockEntity container) || container.canOpen(viewer);
    }

    private StorageNetwork() {}
}
