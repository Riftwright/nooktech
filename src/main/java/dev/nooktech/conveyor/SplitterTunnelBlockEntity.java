package dev.nooktech.conveyor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.Clamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A Splitter Tunnel's splitting (SplitterTunnelBlock), on its Sorting Tunnel's belt and outlets: whatever comes in, of
 * any kind, goes left, straight on or right in the shares set on its screen, three that always make 100 (the user,
 * 2026-11-25: 「流れてきたものを、種類関係なく右に●％、左に●％、まっすぐ●％みたいな感じで分ける」 - cobblestone half to
 * gravel and half to sand, and of that sand 30 % on to glass).
 * <p>
 * Each item is given its way as it comes in - along its run, or off the side outlet of a Sorting Tunnel beside it - or,
 * set down, dropped or thrown onto it, where it lies ({@link #ridesOn}), and keeps it till it is out ({@link #ways}, told
 * to the client, which carries it round the same way). How the ways are dealt: the plain tunnel draws each item's at
 * random by the shares; the Precision one at random or in turn ({@link #inTurn}: a smooth weighted round, so 30 % is
 * exactly 3 in every 10), a run of {@link #batch} items (1 to 64) one way before the next is dealt - both in its Settings
 * tab (the user: 「わりつけはランダム/準繰りを選択できるようにしたい」「１～64個まで」). A stack coming in is split as its
 * items are dealt, each part its own item on the belt with its own way.
 * <p>
 * An item given its way is kept from merging with those beside it till it is out ({@link #keep}): two of a kind dealt
 * different ways, side by side under the roof, would have become one, going one way. Kept, it may still be picked up (a
 * hand clearing a jam at its entrance, a magnet). Its mark ({@link #MARK}) lets one left so by a tunnel unloaded or broken,
 * or saved so, be let go again ({@link Loaded}).
 * <p>
 * A way that cannot take what was dealt to it holds the entrance shut, as a Sorting Tunnel holds for a full side: the
 * shares are kept, never made up by sending it elsewhere.
 * <p>
 * Saved: {@code split_shares} (left, straight, right), {@code split_lock} (-1 none, else 0 to 2), {@code split_in_turn},
 * {@code split_batch}, and the dealing under way: {@code split_way}, {@code split_left_in_run}, {@code split_credit}.
 */
public class SplitterTunnelBlockEntity extends SortingTunnelBlockEntity {
    /** The three ways, as the shares and the sliders stand: left, straight on, right. */
    public static final int LEFT = 0;
    public static final int STRAIGHT = 1;
    public static final int RIGHT = 2;
    public static final int NO_LOCK = -1;
    public static final int MOST_BATCH = 64;
    /**
     * An item kept from merging while it goes its way, in its persistent data: true if it was one that never despawns
     * before (kept, it never does - the game's ItemEntity#isMergable - and let go, it lives on as it did).
     */
    private static final String MARK = "nooktech_split";
    private static final int UNLIMITED_LIFETIME = -32768;

    private final int[] shares = {0, 100, 0};
    private int lock = NO_LOCK;
    private boolean inTurn;
    private int batch = 1;
    /** The way being dealt now, and how many more of its run go that way before the next is dealt. */
    private int way = STRAIGHT;
    /** The ways it has dealt to since it was loaded, a bit each (not saved). */
    private int waysDealt;
    private static final int ALL_WAYS = 0b111;
    private int leftInRun;
    /** The smooth weighted round's credit, a way each. */
    private final int[] credit = new int[3];
    /** The way each item come in goes, by its entity id: kept till it is gone from here; told to the client. */
    private final Map<Integer, Integer> ways = new HashMap<>();

    public SplitterTunnelBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.SPLITTER_TUNNEL.get(), pos, state);
    }

    // ---- its shares ----

    public int share(int way) {
        return this.shares[way];
    }

    public int[] shares() {
        return this.shares.clone();
    }

    public int lock() {
        return this.lock;
    }

    /** Whether it deals in turn: the Precision's choice; the plain one always at random. */
    public boolean inTurn() {
        return this.tier().configurable && this.inTurn;
    }

    /** How many go one way before the next is dealt: the Precision's choice; the plain one one at a time. */
    public int batch() {
        return this.tier().configurable ? this.batch : 1;
    }

    /**
     * {@code shares} with {@code way}'s set to {@code value} (0 to 100), the others moved to keep the three at 100 (the user:
     * 「真ん中を下げるとその分右が増える」): with one locked, the third alone gives or takes; with none, a side gives to or
     * takes from straight on first, and straight on from the right first - each the other's after that runs out. A locked
     * way is not moved, and none goes past what the others can give. The screen works it out as the menu does.
     */
    public static int[] adjusted(int[] shares, int lock, int way, int value) {
        int[] out = shares.clone();
        if (way == lock || way < 0 || way > 2) {
            return out;
        }
        int[] order;
        if (lock != NO_LOCK) {
            order = new int[] {3 - lock - way};
        } else if (way == STRAIGHT) {
            order = new int[] {RIGHT, LEFT};
        } else {
            order = new int[] {STRAIGHT, 2 - way};
        }
        int room = 0;
        for (int other : order) {
            room += out[other];
        }
        int target = Clamp.clamp(value, 0, out[way] + room);
        int change = target - out[way];
        out[way] = target;
        // a rise taken from the others in order; a fall given to the first of them
        if (change > 0) {
            for (int other : order) {
                int take = Math.min(change, out[other]);
                out[other] -= take;
                change -= take;
            }
        } else if (change < 0) {
            out[order[0]] -= change;
        }
        return out;
    }

    /**
     * {@code shares} split evenly (the user, 2026-11-29: 「均等割り付けボタン」): with no lock 33, 34 straight on, 33; with one,
     * the other two the same of what it leaves - straight on the odd point where it is one of them, else the left. The
     * screen works it out as the menu does.
     */
    public static int[] even(int[] shares, int lock) {
        if (lock < LEFT || lock > RIGHT) {
            return new int[] {33, 34, 33};
        }
        int[] out = shares.clone();
        int rest = 100 - out[lock];
        int first = lock == LEFT ? STRAIGHT : LEFT;
        int second = lock == RIGHT ? STRAIGHT : RIGHT;
        // the odd point to straight on where it shares, else to the left (the way read first)
        int more = first == STRAIGHT || second == STRAIGHT ? STRAIGHT : LEFT;
        int less = more == first ? second : first;
        out[less] = rest / 2;
        out[more] = rest - rest / 2;
        return out;
    }

    /** Its shares split evenly ({@link #even}). */
    public void setEven() {
        this.setShares(even(this.shares, this.lock));
    }

    /** {@code way}'s share set to {@code value}, the others moved to keep 100 ({@link #adjusted}). */
    public void setShare(int way, int value) {
        this.setShares(adjusted(this.shares, this.lock, way, value));
    }

    private void setShares(int[] now) {
        if (!java.util.Arrays.equals(now, this.shares)) {
            System.arraycopy(now, 0, this.shares, 0, 3);
            java.util.Arrays.fill(this.credit, 0);
            this.leftInRun = 0;
            this.listsChanged();
        }
    }

    /** {@code way}'s lock pressed: locked, any other lock let go; pressed again, let go (the user: ロックは1つしか押せず). */
    public void pressLock(int way) {
        if (way < 0 || way > 2) {
            return;
        }
        this.lock = this.lock == way ? NO_LOCK : way;
        this.listsChanged();
    }

    public void setInTurn(boolean inTurn) {
        if (this.tier().configurable && this.inTurn != inTurn) {
            this.inTurn = inTurn;
            this.leftInRun = 0;
            this.listsChanged();
        }
    }

    public void setBatch(int batch) {
        int now = Clamp.clamp(batch, 1, MOST_BATCH);
        if (this.tier().configurable && this.batch != now) {
            this.batch = now;
            this.leftInRun = Math.min(this.leftInRun, now);
            this.listsChanged();
        }
    }

    // ---- dealing ----

    /** The way dealt next: at random by the shares, or the smooth weighted round's. */
    private int deal(ServerLevel level) {
        if (this.inTurn()) {
            int best = STRAIGHT;
            for (int w = 0; w < 3; w++) {
                this.credit[w] += this.shares[w];
                if (this.shares[w] > 0 && (this.shares[best] == 0 || this.credit[w] > this.credit[best])) {
                    best = w;
                }
            }
            this.credit[best] -= 100;
            return best;
        }
        int roll = level.getRandom().nextInt(100);
        for (int w = 0; w < 3; w++) {
            roll -= this.shares[w];
            if (roll < 0) {
                return w;
            }
        }
        return STRAIGHT;
    }

    /**
     * The way {@code item}, coming in now, goes: the one it was given, or, new here, its items dealt now - the run under
     * way first - and split into a part for each way dealt, each its own item where it lies, given its way. A part split
     * off while the item is still on a Splitter Tunnel before this one - at its end, or at its side outlet - goes that
     * one's way there too, as the item it came from does: given none there, it went straight on, off its way to this one
     * where that was out at a side.
     */
    @Override
    protected @Nullable Direction sideFor(ServerLevel level, ItemEntity item) {
        Integer given = this.ways.get(item.getId());
        if (given != null) {
            return this.direction(given);
        }
        ItemStack stack = item.getItem();
        if (stack.isEmpty()) {
            return null;
        }
        SplitterTunnelBlockEntity before = level.getBlockEntity(item.blockPosition()) instanceof SplitterTunnelBlockEntity there && there != this
                ? there : null;
        Integer wayBefore = before == null ? null : before.ways.get(item.getId());
        int[] dealt = new int[3];
        int first = -1;
        for (int n = stack.getCount(); n > 0;) {
            if (this.leftInRun <= 0) {
                this.way = this.deal(level);
                this.leftInRun = this.batch();
            }
            int take = Math.min(n, this.leftInRun);
            dealt[this.way] += take;
            first = first < 0 ? this.way : first;
            this.leftInRun -= take;
            n -= take;
        }
        for (int w = 0; w < 3; w++) {
            if (w == first || dealt[w] == 0) {
                continue;
            }
            ItemEntity part = new ItemEntity(level, item.getX(), item.getY(), item.getZ(), stack.copyWithCount(dealt[w]), 0.0, 0.0, 0.0);
            keep(part);
            level.addFreshEntity(part);
            this.ways.put(part.getId(), w);
            if (wayBefore != null) {
                before.ways.put(part.getId(), wayBefore);
                before.listsChanged();
            }
        }
        item.setItem(stack.copyWithCount(dealt[first]));
        keep(item);
        this.ways.put(item.getId(), first);
        this.listsChanged();
        // every way dealt to since it was loaded: all three, the quest book's, for those near
        for (int w = 0; w < 3; w++) {
            if (dealt[w] > 0) {
                this.waysDealt |= 1 << w;
            }
        }
        if (this.waysDealt == ALL_WAYS) {
            dev.nooktech.advancement.TecTriggers.didNear(level, this.worldPosition, dev.nooktech.advancement.TecTriggers.SPLIT_THREE_WAYS);
        }
        return this.direction(first);
    }

    /**
     * What a Sorting Tunnel beside it puts out onto it is dealt as it comes, as what comes along its run is: at its
     * entrance - the side outlet's edge - held there while its entrance is shut or its way cannot take it (the
     * self-check of 2026-11-28: a side outlet's items were never dealt, and all went straight on).
     */
    @Override
    protected boolean admitsFromSide(Level level, Entity entity, int sign) {
        return this.admits(level, entity, sign);
    }

    /**
     * An item riding it, carried forward, that it never dealt - set down from above (a Long Hopper outlet over it),
     * dropped or thrown on, kept from a save - is dealt where it lies, as it would have been coming in: the run under
     * way, a stack split, kept from merging; it goes its way from there (the self-check of 2026-11-28: such items all
     * went straight on whatever the shares). Not a part a tunnel after it split off at its end, which that one keeps
     * ({@link #keptElsewhere}): it goes on there as dealt. Nothing holds an item already inside: one whose side cannot
     * take it waits at that side's edge, as anything let in does once its side fills.
     */
    @Override
    protected void ridesOn(ServerLevel level, ItemEntity item, int sign) {
        if (sign > 0 && !this.ways.containsKey(item.getId()) && !item.getItem().isEmpty() && !this.keptElsewhere(level, item)) {
            this.sideFor(level, item);
        }
    }

    /**
     * {@code item} kept from merging while it goes its way: an item that never despawns merges with none (the game's
     * ItemEntity#isMergable) - yet is picked up as any, as one that may never be picked up (the first way, 2026-11-25) was
     * not: one dropped off a side onto open ground, or waiting at a full side, was out of every hand's and magnet's reach
     * (the 2026-11-26 review). Marked so it is let go again ({@link #letGo}); one kept by the tunnel before it, marked
     * already, is left as it is.
     */
    private static void keep(ItemEntity item) {
        if (!item.getPersistentData().contains(MARK)) {
            item.getPersistentData().putBoolean(MARK, item.getAge() == UNLIMITED_LIFETIME);
            item.setUnlimitedLifetime();
        }
    }

    /**
     * {@code item} out of its way: merged and despawning as any again - a dropped item's five minutes from now (the
     * user, 2026-12-22; the game's own way back from "never", ItemEntity#setExtendedLifetime, gives ten, so its age is set
     * through mixin.ItemEntityAccess), or never, as before, if it never despawned. Its age and not the age it goes at
     * (NeoForge's lifespan): two piles merge to the younger age, so what is dropped onto a pile let go keeps its own
     * time (the night review of 2026-12-22, where the lifespan was tried and taken back).
     */
    static void letGo(ItemEntity item) {
        if (item.getPersistentData().contains(MARK)) {
            boolean unlimited = item.getPersistentData().getBooleanOr(MARK, false);
            item.getPersistentData().remove(MARK);
            if (!unlimited) {
                ((dev.nooktech.mixin.ItemEntityAccess) item).nooktech$setAge(0);
            }
        }
    }

    /** Whether {@code item} is kept by it, going its way. */
    public boolean keeps(ItemEntity item) {
        return this.ways.containsKey(item.getId());
    }

    /**
     * Where an item given its way is still its: its own cell and the one before its entrance, where what waits for a full
     * side stands, up to half a block over them. Out of it - on the belt after, off a side, on the ground - it is let go.
     */
    private AABB keptSpace() {
        BlockPos behind = this.worldPosition.relative(this.facing().getOpposite());
        return new AABB(this.worldPosition).minmax(new AABB(behind)).expandTowards(0.0, 0.5, 0.0);
    }

    /**
     * Whether a Splitter Tunnel other than this one keeps {@code item}: the one after, which deals what comes to it while it
     * is still in this one's cell, or one beside. Only the last to keep an item lets it go.
     */
    private boolean keptElsewhere(ServerLevel level, ItemEntity item) {
        BlockPos at = item.blockPosition();
        for (BlockPos near : new BlockPos[] {at, at.north(), at.south(), at.east(), at.west()}) {
            if (!near.equals(this.worldPosition) && level.isLoaded(near) && level.getBlockEntity(near) instanceof SplitterTunnelBlockEntity other
                    && other.keeps(item)) {
                return true;
            }
        }
        return false;
    }

    /** The side a way goes out at, or null for straight on. */
    private @Nullable Direction direction(int way) {
        return way == LEFT ? this.facing().getCounterClockWise() : way == RIGHT ? this.facing().getClockWise() : null;
    }

    /** Carried forward, an item goes the way it was given (the client as the server told it); driven backward, along. */
    @Override
    protected @Nullable Direction aside(Entity entity, int sign) {
        if (sign <= 0 || !(entity instanceof ItemEntity)) {
            return null;
        }
        Integer given = this.ways.get(entity.getId());
        return given == null ? null : this.direction(given);
    }

    /** What waits at its entrance waits for the side its hold names. */
    @Override
    protected @Nullable Direction heldSide() {
        return switch (this.hold()) {
            case RIGHT -> this.facing().getClockWise();
            case LEFT -> this.facing().getCounterClockWise();
            default -> null;
        };
    }

    /**
     * Its ways let go of, now and then, for items gone or gone on from it ({@link #keptSpace}), each let go to merge again
     * unless the tunnel after keeps it now. What it kept before it was saved is let go as it is loaded ({@link Loaded}):
     * their ways are not saved, an entity's id being the world's of the day.
     */
    @Override
    protected void watch(ServerLevel level) {
        super.watch(level);
        if (Math.floorMod(level.getGameTime() + this.worldPosition.hashCode(), 20) != 0 || this.ways.isEmpty()) {
            return;
        }
        AABB space = this.keptSpace();
        boolean changed = false;
        for (Iterator<Map.Entry<Integer, Integer>> it = this.ways.entrySet().iterator(); it.hasNext();) {
            Entity entity = level.getEntity(it.next().getKey());
            if (entity == null || !entity.isAlive() || !space.contains(entity.position())) {
                it.remove();
                if (entity instanceof ItemEntity item && item.isAlive() && !this.keptElsewhere(level, item)) {
                    letGo(item);
                }
                changed = true;
            }
        }
        if (changed) {
            this.listsChanged();
        }
    }

    /** Broken, or its chunk let go: the items it keeps are let go to merge and be picked up again. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        this.letGoAll();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.letGoAll();
    }

    private void letGoAll() {
        if (this.level instanceof ServerLevel server) {
            List<Integer> ids = List.copyOf(this.ways.keySet());
            this.ways.clear();
            for (int id : ids) {
                if (server.getEntity(id) instanceof ItemEntity item && !this.keptElsewhere(server, item)) {
                    letGo(item);
                }
            }
        }
    }

    /**
     * An item loaded kept, as it was when its chunk was saved (the game saves its entities before it tells a block entity
     * its chunk is let go): let go, its way not saved, so it never stays kept.
     */
    @EventBusSubscriber(modid = dev.nooktech.NookTech.MODID)
    public static final class Loaded {
        private Loaded() {}

        @SubscribeEvent
        static void loaded(EntityJoinLevelEvent event) {
            if (event.loadedFromDisk() && !event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity item) {
                letGo(item);
            }
        }
    }

    // ---- read ----

    /** Its shares in short, after its belt's lines: "Left 30 % · Straight 50 % · Right 20 %". */
    @Override
    protected void readSettings(Consumer<Component> lines) {
        lines.accept(Component.translatable("gui.nooktech.splitter_tunnel.shares", this.shares[LEFT], this.shares[STRAIGHT], this.shares[RIGHT])
                .withColor(TecText.QUIET));
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new SplitterTunnelMenu(containerId, inventory, this);
    }

    // ---- saved, and told to the client ----

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.saveSplit(output);
        output.putInt("split_way", this.way);
        output.putInt("split_left_in_run", this.leftInRun);
        output.putIntArray("split_credit", this.credit.clone());
    }

    private void saveSplit(ValueOutput output) {
        output.putIntArray("split_shares", this.shares.clone());
        output.putInt("split_lock", this.lock);
        output.putBoolean("split_in_turn", this.inTurn);
        output.putInt("split_batch", this.batch);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.getIntArray("split_shares").filter(read -> read.length == 3 && read[0] >= 0 && read[1] >= 0 && read[2] >= 0
                && read[0] + read[1] + read[2] == 100).ifPresent(read -> System.arraycopy(read, 0, this.shares, 0, 3));
        this.lock = Clamp.clamp(input.getIntOr("split_lock", NO_LOCK), NO_LOCK, RIGHT);
        this.inTurn = input.getBooleanOr("split_in_turn", false);
        this.batch = Clamp.clamp(input.getIntOr("split_batch", 1), 1, MOST_BATCH);
        this.way = Clamp.clamp(input.getIntOr("split_way", STRAIGHT), LEFT, RIGHT);
        this.leftInRun = Math.max(0, input.getIntOr("split_left_in_run", 0));
        input.getIntArray("split_credit").filter(read -> read.length == 3).ifPresent(read -> System.arraycopy(read, 0, this.credit, 0, 3));
        input.getIntArray("split_ways").ifPresent(read -> {
            this.ways.clear();
            for (int i = 0; i + 1 < read.length; i += 2) {
                this.ways.put(read[i], read[i + 1]);
            }
        });
    }

    /** Its shares and settings, and the way each item in it goes, for the client, which carries each round its way. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        int[] given = new int[this.ways.size() * 2];
        int i = 0;
        for (Map.Entry<Integer, Integer> entry : this.ways.entrySet()) {
            given[i++] = entry.getKey();
            given[i++] = entry.getValue();
        }
        tag.putIntArray("split_ways", given);
        tag.putIntArray("split_shares", this.shares.clone());
        tag.putInt("split_lock", this.lock);
        tag.putBoolean("split_in_turn", this.inTurn);
        tag.putInt("split_batch", this.batch);
        return tag;
    }
}
