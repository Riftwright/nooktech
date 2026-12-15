package dev.nooktech.databank;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.enchanting.EnchanterBlockEntity;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.Readout;
import dev.nookworks.spawner.SpawnerLinkReceiverBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Mob Data Bank (モブデータバンク): a tape cabinet set beside a Spawner Link Receiver, the Spawner Controller standing
 * on that receiver. It only stores - registering, browsing and switching are done on the controller's own screen, its
 * "Data Bank" page ({@link DataBankExtension}) - and it draws its power from the receiver's store, so one power line runs both.
 * <ul>
 * <li>Its book: a mob comes in by its spawn egg fed into the page's slot (used up, one an egg), only one a spawner can be
 * set to ({@link MobBook}); a boss or a mob not to be taken out comes in when its owner kills one
 * ({@link DataBankKills}), and is never set on a spawner.</li>
 * <li>Switching: a mob of the book clicked sets every spawner the receiver reaches to it (vanilla's own way, as an egg on
 * a spawner does), for {@link #SWITCH_FE} FE from the receiver, at most once in {@link #COOLDOWN} ticks; the mobs already
 * out stay. Or by redstone: the strength it reads picks a mob from its map, set on the page.</li>
 * <li>Power: {@link #STANDING_FE} FE a tick while it stands, taken every {@link #PERIOD} ticks. Without it for
 * {@link #DATA_LIFE} ticks of game time (ten hours) it loses everything - the bosses too - the gap reckoned from the game
 * time it last had power. Its chunk unloaded while it had power, the clock stands till it loads (the user, 2026-11-04:
 * a server's owner a day away loses nothing); unloaded without power, or lying in a chest, the hours count.</li>
 * <li>Enchantments (the user, 2026-11-05): an enchanted book put in its slot on the Enchanter's Data Bank tab is read
 * into it while it has power, used up, each of its
 * enchantments kept at the highest level it has had, a treasure one as any other (「宝箱に入っているかどうかで記憶できる
 * かどうか決まるなんて、不自然」). An Enchanter beside it is shown them on its screen and puts the one chosen on. The bank
 * keeps them as it keeps its book - in its item when broken, lost with the rest after ten hours without power - so one
 * bank serves a spawner, an Enchanter or both; by both at once its standing power is twice (「データバンクの電気代は2倍」).
 * Beside an Enchanter alone it draws on the Enchanter's store.</li>
 * </ul>
 * Its owner is who set it down (Nookworks' DrawRights.Owned, filled in by Nookworks as for its own blocks).
 */
public class MobDataBankBlockEntity extends BlockEntity implements Readout, DrawRights.Owned, dev.nookworks.carry.CarryAware {
    /** FE a tick while it stands (the user, 2026-11-03: about 100). */
    public static final int STANDING_FE = 100;
    /** FE a switch of the mob costs (about 10,000). */
    public static final int SWITCH_FE = 10_000;
    /** It takes its standing power this often, in ticks. */
    public static final int PERIOD = 10;
    /** Ticks of game time without power after which its data is lost: ten hours. */
    public static final long DATA_LIFE = 720_000L;
    /**
     * How lately it must have had power, in ticks, for its chunk to be saved as one that went while it had it: five
     * minutes. Its power's source is often further off and stops ticking first, its own chunk a few seconds after - an
     * Enchanter's store lasts it ten: saved as without power then, ten hours somewhere else took a whole collection whose
     * power was never cut (the review of 2026-12-14).
     */
    static final long LATELY = 6_000L;
    /** Ticks at least between two switches: five seconds. */
    public static final int COOLDOWN = 100;
    /** Strengths of redstone it maps to mobs: 0 to 15. */
    public static final int STRENGTHS = 16;

    /** What became of the last thing asked of it, for the page to say. */
    public enum Result {
        NONE, SWITCHED, ALREADY, NOT_KNOWN, NOT_SPAWNABLE, NO_POWER, NO_POWER_TO_SWITCH, COOLDOWN, NO_SPAWNERS, REGISTERED, MAPPED;

        public static Result byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NONE;
        }
    }

    private final SimpleContainer eggs = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            MobDataBankBlockEntity.this.setChanged();
        }
    };
    /** The slot an enchanted book is put in to be learnt, from the Enchanter's Data Bank tab. */
    private final SimpleContainer books = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            MobDataBankBlockEntity.this.setChanged();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.is(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        }
    };
    /**
     * The slots a thing to collect is put in to be learnt, one a kind ({@link Collected.Kind}'s order), from the Data Bank
     * tab of the machine that uses that kind.
     */
    private final SimpleContainer collecting = new SimpleContainer(Collected.Kind.values().length) {
        @Override
        public void setChanged() {
            super.setChanged();
            MobDataBankBlockEntity.this.setChanged();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return MobDataBankBlockEntity.this.level != null
                    && Collected.Kind.values()[slot].accepts(stack, MobDataBankBlockEntity.this.level.recipeAccess());
        }
    };
    /** What it has collected, a kind each, in the order learnt (items' ids). */
    private final Map<Collected.Kind, Set<Identifier>> collected = new java.util.EnumMap<>(Collected.Kind.class);
    private final Set<Identifier> book = new LinkedHashSet<>();
    /** The enchantments it has learnt, each at the highest level learnt, in id order. */
    private final Map<Identifier, Integer> enchantments = new TreeMap<>();
    private final @Nullable Identifier[] map = new Identifier[STRENGTHS];
    private long lastPowered = Long.MIN_VALUE;
    private long killsSeen = Long.MIN_VALUE;
    private long lastSwitch = Long.MIN_VALUE;
    private @Nullable Identifier lastMob;
    /** The strength it read last; -1 before it has read any. */
    private int redstoneSignal = -1;
    /** A mob its redstone picked that waits for the cooldown (or the power) to be set. */
    private @Nullable Identifier pending;
    private boolean powered;
    /** What a comparator read from it at its last period, -1 before its first. */
    private int signal = -1;
    /** Loaded from a save made while it had power: its first tick takes the time its chunk lay unloaded as powered. */
    private boolean resumePowered;
    private int linked;
    /** Counted up at every change the page shows (the book, the map, the last mob), so a screen open on it is sent it again. */
    private int revision;
    private Result result = Result.NONE;
    private long resultAt = Long.MIN_VALUE;
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();

    public MobDataBankBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.MOB_DATA_BANK.get(), pos, state);
    }

    // ---------------------------------------------------------------- where it stands

    /** The Spawner Link Receiver beside it, which it draws on and whose spawners it switches; null when there is none. */
    public @Nullable SpawnerLinkReceiverBlockEntity receiver() {
        if (this.level == null) {
            return null;
        }
        for (Direction dir : Direction.values()) {
            if (this.level.getBlockEntity(this.worldPosition.relative(dir)) instanceof SpawnerLinkReceiverBlockEntity receiver
                    && this.joined(receiver)) {
                return receiver;
            }
        }
        return null;
    }

    /**
     * Whether it and {@code next} - a receiver, an Enchanter or a machine using its collections, beside it - may work
     * together: what it holds goes to {@code next} (its book, its collections, the things in its slots) and its power
     * comes from {@code next}, so each one's owner must be let take from the other's place, asked as Nookworks' pipes
     * and cables ask (DrawRights: the same owner, or one a claim lets in; kept five minutes a place). Unasked, a machine
     * set against another's bank from outside their claim used their collections, took what lay in their slots and
     * added to the power they pay - and a receiver or an Enchanter set so took the bank from its owner's own (r2,
     * Gemini C-02). A client has no say (its screens show what the server sends).
     */
    private boolean joined(BlockEntity next) {
        if (!(this.level instanceof ServerLevel server)) {
            return true;
        }
        BlockPos there = next.getBlockPos();
        return DrawRights.mayMove(server, this.worldPosition, this, there, next) && DrawRights.mayMove(server, there, next, this.worldPosition, this);
    }

    /** The Enchanter beside it, which it shows its enchantments to; null when there is none. */
    public @Nullable EnchanterBlockEntity enchanter() {
        if (this.level == null) {
            return null;
        }
        for (Direction dir : Direction.values()) {
            if (this.level.getBlockEntity(this.worldPosition.relative(dir)) instanceof EnchanterBlockEntity enchanter && this.joined(enchanter)) {
                return enchanter;
            }
        }
        return null;
    }

    /**
     * The bank beside the Enchanter at {@code enchanter} whose own {@link #enchanter()} it is - the one it pays - the first
     * in the game's order of sides; null for none. A bank belongs to one Enchanter, as to one receiver: one between
     * several served them all for one standing power (r21 review, T09-3).
     */
    public static @Nullable MobDataBankBlockEntity besideEnchanter(Level level, BlockPos enchanter) {
        for (Direction dir : Direction.values()) {
            if (level.getBlockEntity(enchanter.relative(dir)) instanceof MobDataBankBlockEntity bank) {
                EnchanterBlockEntity own = bank.enchanter();
                if (own != null && own.getBlockPos().equals(enchanter)) {
                    return bank;
                }
            }
        }
        return null;
    }

    /**
     * The machines beside it that use its collections ({@link BankUser}: a Powered Smithing Table, a Powered Loom, a Tape
     * Deck), in the game's order of sides.
     */
    public List<BankUser> users() {
        List<BankUser> users = new ArrayList<>();
        if (this.level != null) {
            for (Direction dir : Direction.values()) {
                BlockEntity next = this.level.getBlockEntity(this.worldPosition.relative(dir));
                if (next instanceof BankUser user && this.joined(next)) {
                    users.add(user);
                }
            }
        }
        return users;
    }

    /**
     * The bank a machine at {@code user} uses: the first beside it, in the game's order of sides, that counts it among
     * its {@link #users()} - so one it may work with; null for none. One bank serves every machine it touches
     * (DECISIONS, 2026-11-22), each for one standing power more.
     */
    public static @Nullable MobDataBankBlockEntity besideUser(Level level, BlockPos user) {
        BlockEntity machine = level.getBlockEntity(user);
        for (Direction dir : Direction.values()) {
            if (level.getBlockEntity(user.relative(dir)) instanceof MobDataBankBlockEntity bank && (machine == null || bank.joined(machine))) {
                return bank;
            }
        }
        return null;
    }

    /**
     * How many it serves: a receiver's spawners, an Enchanter and each machine using its collections, each one; its
     * standing power is that many times.
     */
    public int uses() {
        return (this.receiver() != null ? 1 : 0) + (this.enchanter() != null ? 1 : 0) + this.users().size();
    }

    /**
     * The bank of the receiver at {@code receiver}, or null: the first beside it (sides in the game's order) whose own
     * {@link #receiver()} that receiver is - the one its controller works. A bank between two receivers belongs to the
     * first it finds, the one it draws on and switches; the other's controller has none (it showed the bank's page, but a
     * switch there set and charged the first receiver's spawners).
     */
    public static @Nullable MobDataBankBlockEntity beside(Level level, BlockPos receiver) {
        for (Direction dir : Direction.values()) {
            if (level.getBlockEntity(receiver.relative(dir)) instanceof MobDataBankBlockEntity bank) {
                SpawnerLinkReceiverBlockEntity own = bank.receiver();
                if (own != null && own.getBlockPos().equals(receiver)) {
                    return bank;
                }
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- what it holds

    /** The slot a spawn egg is fed into. */
    public SimpleContainer eggs() {
        return this.eggs;
    }

    /** The slot an enchanted book is learnt from (the Enchanter's Data Bank tab). */
    public SimpleContainer books() {
        return this.books;
    }

    /** The slots a thing to collect is learnt from, one a kind (a machine's Data Bank tab). */
    public SimpleContainer collecting() {
        return this.collecting;
    }

    /** What it has collected of {@code kind}, in the order learnt. */
    public Set<Identifier> collected(Collected.Kind kind) {
        return java.util.Collections.unmodifiableSet(this.collected.getOrDefault(kind, Set.of()));
    }

    /** Whether it has {@code item} in its collection of {@code kind}. */
    public boolean has(Collected.Kind kind, net.minecraft.world.item.Item item) {
        return this.collected(kind).contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item));
    }

    /** Collects {@code item} without its slot or power, for tests. */
    public void collectForTest(Collected.Kind kind, net.minecraft.world.item.Item item) {
        this.collected.computeIfAbsent(kind, k -> new LinkedHashSet<>()).add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item));
        this.changed();
    }

    public Set<Identifier> book() {
        return java.util.Collections.unmodifiableSet(this.book);
    }

    public boolean knows(EntityType<?> type) {
        return this.book.contains(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    /** The mob mapped to redstone strength {@code strength}, or null. */
    public @Nullable Identifier mapped(int strength) {
        return strength >= 0 && strength < STRENGTHS ? this.map[strength] : null;
    }

    public @Nullable Identifier lastMob() {
        return this.lastMob;
    }

    /**
     * Whether it has power: as its last period found, and, loaded again, as it had when its chunk went, till its first
     * period decides - read as without power for those few ticks, a Tape Deck beside it playing one of its discs found
     * its track gone and stopped for good (2026-12-14).
     */
    public boolean powered() {
        return this.powered || this.resumePowered;
    }

    public int linked() {
        return this.linked;
    }

    public int revision() {
        return this.revision;
    }

    public Result result() {
        return this.result;
    }

    /** Ticks since its last result, for how long the page shows it. */
    public long resultAge(long now) {
        return this.resultAt == Long.MIN_VALUE ? Long.MAX_VALUE : now - this.resultAt;
    }

    /** Ticks till it may switch again. */
    public int cooldownLeft(long now) {
        return this.lastSwitch == Long.MIN_VALUE ? 0 : (int) Math.max(0, Math.min(COOLDOWN, this.lastSwitch + COOLDOWN - now));
    }

    /** Ticks since it last switched its spawners, or -1 for never. */
    public long sinceSwitch(long now) {
        return this.lastSwitch == Long.MIN_VALUE ? -1 : Math.max(0, now - this.lastSwitch);
    }

    /** Ticks its data is kept for still without power (all of {@link #DATA_LIFE} while it has power). */
    public long dataLeft(long now) {
        if (this.powered || this.lastPowered == Long.MIN_VALUE) {
            return DATA_LIFE;
        }
        return Math.max(0, DATA_LIFE - (now - this.lastPowered));
    }

    /**
     * What a comparator reads from it (its block asks): 15 while it has power; without, the hours its data is kept for
     * still, rounded up - 10 when the power has just gone, 1 in its last hour - and 0 with nothing to keep, or all lost
     * (the user, 2026-11-25: 「通電中 15 / 停電中 10 9 8 7…」, a watch on its power).
     */
    public int comparatorSignal(long now) {
        if (this.powered) {
            return 15;
        }
        if (!this.hasData()) {
            return 0;
        }
        long hour = DATA_LIFE / 10;
        return (int) Math.min(10, (this.dataLeft(now) + hour - 1) / hour);
    }

    /** Whether it holds anything its lost power would take: a mob in its book, one mapped, an enchantment learnt, a thing collected. */
    public boolean hasData() {
        return !this.book.isEmpty() || Arrays.stream(this.map).anyMatch(java.util.Objects::nonNull) || !this.enchantments.isEmpty()
                || this.collected.values().stream().anyMatch(set -> !set.isEmpty());
    }

    /** The enchantments it has learnt, each at the highest level learnt, in id order. */
    public Map<Identifier, Integer> enchantments() {
        return java.util.Collections.unmodifiableMap(this.enchantments);
    }

    /** The highest level of {@code enchantment} it has learnt; 0 for none. */
    public int learnt(Identifier enchantment) {
        return this.enchantments.getOrDefault(enchantment, 0);
    }

    /**
     * Reads the enchanted book {@code stack} into it, with power: each of its enchantments kept at the higher of its level
     * and the one already learnt. The enchantments it learnt anew or to a higher level; none when it had no power or the
     * book taught it nothing (the book is then not used up).
     */
    public List<EnchantmentInstance> learn(ItemStack stack) {
        List<EnchantmentInstance> learnt = new ArrayList<>();
        if (!this.powered) {
            return learnt;
        }
        for (var entry : stack.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).entrySet()) {
            Optional<Identifier> id = entry.getKey().unwrapKey().map(key -> key.identifier());
            int level = entry.getIntValue();
            if (id.isPresent() && level > this.learnt(id.get())) {
                this.enchantments.put(id.get(), level);
                learnt.add(new EnchantmentInstance(entry.getKey(), level));
            }
        }
        if (!learnt.isEmpty()) {
            this.changed();
        }
        return learnt;
    }

    /** Learns {@code enchantment} at {@code level} without a book or power, for tests. */
    public void learnForTest(Identifier enchantment, int level) {
        this.enchantments.merge(enchantment, level, Math::max);
        this.changed();
    }

    /** FE a switch costs, at the server's power setting. */
    public static int switchCost() {
        return MachineTuning.energy(SWITCH_FE);
    }

    /** FE a tick it takes standing, at the server's power setting. */
    public static int standingCost() {
        return MachineTuning.energy(STANDING_FE);
    }

    /** Whether the receiver beside it holds a switch's power. */
    public boolean canPaySwitch() {
        SpawnerLinkReceiverBlockEntity receiver = this.receiver();
        return receiver != null && receiver.energy().getAmountAsLong() >= switchCost();
    }

    // ---------------------------------------------------------------- working

    public static void serverTick(Level level, BlockPos pos, BlockState state, MobDataBankBlockEntity bank) {
        if (level instanceof ServerLevel server) {
            bank.tick(server);
        }
    }

    private void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (this.lastPowered == Long.MIN_VALUE) {
            this.lastPowered = now; // new: its ten hours start now
            this.setChanged();
        }
        if (this.resumePowered) {
            this.resumePowered = false;
            this.powered = true; // as it had it; its first period says whether it has it still
            this.lastPowered = Math.max(this.lastPowered, now); // it had power when its chunk went: that time is not lost
            this.setChanged();
        }
        if (this.killsSeen == Long.MIN_VALUE) {
            this.killsSeen = now; // its owner's kills from before it was set down are not its own
            this.setChanged();
        }
        if (Math.floorMod(now + this.worldPosition.asLong(), PERIOD) == 0) {
            this.period(level, now);
        }
        if (this.powered) {
            this.takeEgg(level);
            this.takeBook(level);
            this.takeCollected(level);
            this.takeKills(level, now);
        }
        this.readRedstone(level, now);
    }

    /**
     * One power period: the gap since it last had power reckoned first - after a chunk loads, the hours it lay unloaded
     * are in it if it had no power then - and its data lost past {@link #DATA_LIFE}; then it takes its standing power from the receiver, if the
     * receiver holds it. Public for tests.
     */
    public void period(ServerLevel level, long now) {
        if (!this.powered && now - this.lastPowered >= DATA_LIFE && this.hasData()) {
            this.lose();
        }
        if (Math.floorMod(now, 1200L) < PERIOD) {
            // its collections' advancements caught up once a minute, for an owner who was away when a thing was learnt
            for (Collected.Kind kind : Collected.Kind.values()) {
                this.collectedOne(level, kind);
            }
        }
        if (!this.book.isEmpty()) {
            // its owner's advancements caught up whenever they are on: its last page taken in while they were away (an
            // egg fed by another, a boss kill taken in later) awarded nothing, and none comes after a whole book (r21 round 3, T2-5)
            this.registeredOne(level);
        }
        SpawnerLinkReceiverBlockEntity receiver = this.receiver();
        EnchanterBlockEntity enchanter = this.enchanter();
        // serving a receiver's spawners and an Enchanter both, it takes twice its standing power
        long cost = (long) standingCost() * PERIOD * Math.max(1, this.uses());
        boolean had = false;
        if (receiver != null) {
            long stored = receiver.energy().getAmountAsLong();
            if (stored >= cost) {
                receiver.energy().set((int) (stored - cost));
                had = true;
            }
            this.linked = receiver.spawners(level).size();
        } else {
            this.linked = 0;
            had = enchanter != null && enchanter.drawForBank(cost);
            if (!had && enchanter == null) {
                // beside neither: it draws on a machine that uses its collections, the first that holds it
                for (BankUser user : this.users()) {
                    if (user.drawForBank(cost)) {
                        had = true;
                        break;
                    }
                }
            }
        }
        if (had) {
            this.lastPowered = now;
            this.setChanged();
        }
        this.setPowered(level, had);
        int signal = this.comparatorSignal(now);
        if (signal != this.signal) {
            this.signal = signal; // its power come or gone, an hour passed, or its data lost
            level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        }
    }

    private void setPowered(ServerLevel level, boolean on) {
        this.powered = on;
        BlockState state = this.getBlockState();
        if (state.hasProperty(MachineBlockEntity.RUNNING) && state.getValue(MachineBlockEntity.RUNNING) != on) {
            level.setBlock(this.worldPosition, state.setValue(MachineBlockEntity.RUNNING, on), Block.UPDATE_ALL);
        }
    }

    /** Ten hours without power: everything goes, the bosses with the rest (the user: 「ハードディスクってそういうもんじゃない？」). */
    private void lose() {
        this.book.clear();
        Arrays.fill(this.map, null);
        this.enchantments.clear();
        this.collected.clear();
        this.lastMob = null;
        this.pending = null;
        // the kills made before its data went went with it
        this.killsSeen = Math.max(this.killsSeen, this.lastPowered + DATA_LIFE);
        this.changed();
    }

    private void changed() {
        this.revision++;
        this.setChanged();
    }

    /**
     * A book in its slot read, with power: what it teaches learnt and the book used up; one that teaches nothing new stays
     * to be taken back (the user, 2026-11-05: books learnt in a screen, as the eggs are, not by a click on the bank).
     */
    private void takeBook(ServerLevel level) {
        ItemStack held = this.books.getItem(0);
        if (held.isEmpty() || this.learn(held).isEmpty()) {
            return;
        }
        held.shrink(1);
        this.books.setChanged();
        level.playSound(null, this.worldPosition, TecSounds.MOB_DATA_BANK_REWIND.get(), SoundSource.BLOCKS, 0.8F, 1.2F);
    }

    /**
     * A thing in one of its collecting slots learnt, with power, and used up - one at a time; one it has already, or that
     * is not of that slot's kind, stays to be taken back.
     */
    private void takeCollected(ServerLevel level) {
        for (Collected.Kind kind : Collected.Kind.values()) {
            ItemStack held = this.collecting.getItem(kind.ordinal());
            if (held.isEmpty() || !kind.accepts(held, level.recipeAccess()) || this.has(kind, held.getItem())) {
                continue;
            }
            this.collected.computeIfAbsent(kind, k -> new LinkedHashSet<>()).add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()));
            held.shrink(1);
            this.collecting.setChanged();
            level.playSound(null, this.worldPosition, TecSounds.MOB_DATA_BANK_REGISTER.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            this.changed();
            this.collectedOne(level, kind);
        }
    }

    /**
     * Its owner's part of "Full Archive" for its collection of {@code kind}, once it holds every one of the game's own
     * (the advancement asks for all three kinds in banks of theirs, a criterion each: templates, patterns, discs).
     */
    private void collectedOne(ServerLevel level, Collected.Kind kind) {
        var player = this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
        if (player != null && kind.vanillaWhole(this.collected(kind), level.recipeAccess())) {
            TecTriggers.didCriterion(player, TecTriggers.FULL_ARCHIVE, archivePart(kind));
        }
    }

    /** The criterion of "Full Archive" that a whole collection of {@code kind} meets. */
    public static String archivePart(Collected.Kind kind) {
        return switch (kind) {
            case TEMPLATES -> "templates";
            case PATTERNS -> "patterns";
            case DISCS -> "discs";
        };
    }

    /** An egg in its slot: its mob registered and the egg used up, one at a time; one of a mob it knows stays to be taken back. */
    private void takeEgg(ServerLevel level) {
        ItemStack egg = this.eggs.getItem(0);
        if (egg.isEmpty()) {
            return;
        }
        EntityType<?> type = MobBook.registers(egg);
        if (type == null || this.knows(type)) {
            return;
        }
        this.book.add(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type));
        egg.shrink(1);
        this.eggs.setChanged();
        // heard as its own (the sound check of 2026-11-14: an egg went in silent, a book learnt rewinding)
        level.playSound(null, this.worldPosition, TecSounds.MOB_DATA_BANK_REGISTER.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        this.answer(level, Result.REGISTERED);
        this.changed();
        this.registeredOne(level);
    }

    /** Its owner's kills since it last looked, taken into its book. */
    private void takeKills(ServerLevel level, long now) {
        if (this.owner == null || DataBankKills.latest(level.getServer(), this.owner) < this.killsSeen) {
            return;
        }
        boolean added = false;
        for (Map.Entry<Identifier, Long> kill : DataBankKills.since(level.getServer(), this.owner, this.killsSeen).entrySet()) {
            MobBook.Page page = MobBook.page(kill.getKey());
            if (page != null && !page.kind().spawnable() && this.book.add(kill.getKey())) {
                added = true;
            }
        }
        this.killsSeen = now;
        this.setChanged();
        if (added) {
            this.changed();
            this.registeredOne(level);
        }
    }

    /** A mob newly in its book: its owner earns the first registration's advancement, and the challenge with vanilla's book whole. */
    private void registeredOne(ServerLevel level) {
        var player = this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
        if (player == null) {
            return;
        }
        TecTriggers.did(player, TecTriggers.MOB_REGISTERED);
        if (MobBook.vanillaWhole(MobBook.pages(), this.book)) {
            TecTriggers.did(player, TecTriggers.BOOK_WHOLE);
        }
    }

    /** Whether the switch under way is its redstone map's (the quest book's switch by signal). */
    private boolean switchingByRedstone;

    /**
     * A machine beside it used something of its collections - a template, a pattern, a disc - for {@code judge} (the quest
     * book's), the judge its owner's and the day's work of the bank's (TecWorks).
     */
    public void lent(ServerLevel level, String judge) {
        TecTriggers.didOwner(level, this.owner, judge);
        dev.nooktech.advancement.TecWorks.worked(level, this.owner, dev.nooktech.advancement.TecWorks.Kind.DATA_BANK);
    }

    /** The strength it reads now picks a mob from its map when it changes; the switch waits for the cooldown and power. */
    private void readRedstone(ServerLevel level, long now) {
        int signal = level.getBestNeighborSignal(this.worldPosition);
        if (signal != this.redstoneSignal) {
            this.redstoneSignal = signal;
            this.setChanged();
            Identifier wanted = this.mapped(signal);
            if (wanted != null) {
                this.pending = wanted;
            }
        }
        if (this.pending != null && this.powered && this.cooldownLeft(now) == 0) {
            this.switchingByRedstone = true;
            Result done;
            try {
                done = this.switchTo(level, this.pending);
            } finally {
                this.switchingByRedstone = false;
            }
            if (done != Result.NO_POWER_TO_SWITCH && done != Result.COOLDOWN && done != Result.NO_POWER) {
                this.pending = null;
            }
        }
    }

    /**
     * Sets every spawner the receiver beside it reaches to {@code mob}: one of its book a spawner can be set to, while it
     * has power, after the cooldown, for {@link #switchCost()} FE from the receiver - nothing paid when every spawner is on
     * that mob already. The mobs already out stay. Its rewind sounds.
     */
    public Result switchTo(ServerLevel level, Identifier mob) {
        long now = level.getGameTime();
        MobBook.Page page = MobBook.page(mob);
        if (page == null || !this.book.contains(mob)) {
            return this.answer(level, Result.NOT_KNOWN);
        }
        if (!page.kind().spawnable()) {
            return this.answer(level, Result.NOT_SPAWNABLE);
        }
        SpawnerLinkReceiverBlockEntity receiver = this.receiver();
        if (!this.powered || receiver == null) {
            return this.answer(level, Result.NO_POWER);
        }
        if (this.cooldownLeft(now) > 0) {
            return this.answer(level, Result.COOLDOWN);
        }
        List<SpawnerBlockEntity> spawners = receiver.spawners(level);
        if (spawners.isEmpty()) {
            return this.answer(level, Result.NO_SPAWNERS);
        }
        List<SpawnerBlockEntity> change = new ArrayList<>();
        for (SpawnerBlockEntity spawner : spawners) {
            if (!mob.equals(spawnerMob(level, spawner))) {
                change.add(spawner);
            }
        }
        if (change.isEmpty()) {
            if (!mob.equals(this.lastMob)) {
                this.lastMob = mob;
                this.changed();
            }
            return this.answer(level, Result.ALREADY);
        }
        long stored = receiver.energy().getAmountAsLong();
        int cost = switchCost();
        if (stored < cost) {
            return this.answer(level, Result.NO_POWER_TO_SWITCH);
        }
        receiver.energy().set((int) (stored - cost));
        for (SpawnerBlockEntity spawner : change) {
            spawner.setEntityId(page.type(), level.getRandom());
            BlockState state = spawner.getBlockState();
            level.sendBlockUpdated(spawner.getBlockPos(), state, state, Block.UPDATE_ALL);
        }
        this.lastSwitch = now;
        this.lastMob = mob;
        this.changed();
        level.playSound(null, this.worldPosition, TecSounds.MOB_DATA_BANK_REWIND.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        // its owner's: spawners switched (by redstone, the quest book's second), and a day's work of the bank
        TecTriggers.didOwner(level, this.owner, TecTriggers.SPAWNER_SWITCHED);
        if (this.switchingByRedstone) {
            TecTriggers.didOwner(level, this.owner, TecTriggers.BANK_REDSTONE);
        }
        dev.nooktech.advancement.TecWorks.worked(level, this.owner, dev.nooktech.advancement.TecWorks.Kind.DATA_BANK);
        return this.answer(level, Result.SWITCHED);
    }

    /**
     * The mob {@code spawner} is set to spawn next, by its id, or null for none: read off what it sends its players (its
     * display entity is made once and kept, so it still shows the mob before a switch until the spawner is loaded again).
     */
    public static @Nullable Identifier spawnerMob(ServerLevel level, SpawnerBlockEntity spawner) {
        return spawner.getUpdateTag(level.registryAccess()).getCompound("SpawnData").flatMap(data -> data.getCompound("entity"))
                .flatMap(entity -> entity.getString("id")).map(Identifier::tryParse).orElse(null);
    }

    /** Maps redstone strength {@code strength} to {@code mob} (null clears it): only one of its book a spawner can be set to. */
    public Result map(ServerLevel level, int strength, @Nullable Identifier mob) {
        if (strength < 0 || strength >= STRENGTHS) {
            return Result.NONE;
        }
        if (mob != null) {
            MobBook.Page page = MobBook.page(mob);
            if (page == null || !this.book.contains(mob)) {
                return this.answer(level, Result.NOT_KNOWN);
            }
            if (!page.kind().spawnable()) {
                return this.answer(level, Result.NOT_SPAWNABLE);
            }
        }
        this.map[strength] = mob;
        this.changed();
        return this.answer(level, Result.MAPPED);
    }

    /** The answer to what its page asks while it has no power. */
    public Result noPower(Level level) {
        return this.answer(level, Result.NO_POWER);
    }

    private Result answer(Level level, Result result) {
        this.result = result;
        this.resultAt = level.getGameTime();
        return result;
    }

    // ---------------------------------------------------------------- for tests

    /** Puts {@code mob} in its book, as an egg or a kill would. For tests. */
    public void registerForTest(EntityType<?> type) {
        this.book.add(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type));
        this.changed();
    }

    /** Sets the game time it last had power. For tests. */
    public void setLastPoweredForTest(long at) {
        this.lastPowered = at;
        this.setChanged();
    }

    /** Whether it was loaded from a save made while it had power and has not ticked since. For tests. */
    public boolean resumesPowered() {
        return this.resumePowered;
    }

    public long lastPowered() {
        return this.lastPowered;
    }

    /** The mob its redstone picked that waits for the cooldown or the power, or null. */
    public @Nullable Identifier pending() {
        return this.pending;
    }

    // ---------------------------------------------------------------- its owner

    @Override
    public @Nullable UUID owner() {
        return this.owner;
    }

    @Override
    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    @Override
    public DrawRights drawRights() {
        return this.drawRights;
    }

    // ---------------------------------------------------------------- Jade

    /** Its state in its page's words, and how much of the book it holds. */
    public Component status(long now) {
        if (this.uses() == 0) {
            return Component.translatable("gui.nooktech.mob_data_bank.status.no_receiver");
        }
        if (!this.powered) {
            return this.hasData() ? Component.translatable("gui.nooktech.mob_data_bank.status.no_power", TecText.duration(this.dataLeft(now)))
                    : Component.translatable("gui.nooktech.mob_data_bank.status.no_power.empty");
        }
        long cost = (long) standingCost() * Math.max(1, this.uses());
        return this.receiver() != null ? Component.translatable("gui.nooktech.mob_data_bank.status.running", TecText.number(this.linked), TecText.number(cost))
                : this.enchanter() != null ? Component.translatable("gui.nooktech.mob_data_bank.status.running.enchanter", TecText.number(cost))
                : Component.translatable("gui.nooktech.mob_data_bank.status.running.machines", TecText.number(cost));
    }

    @Override
    public void readout(Consumer<Component> lines) {
        long now = this.level == null ? 0 : this.level.getGameTime();
        boolean bad = this.uses() == 0 || !this.powered;
        lines.accept(this.status(now).copy().withColor(bad ? TecText.BAD : TecText.GOOD));
        int[] count = MobBook.count(MobBook.pages(), this.book, null);
        lines.accept(Component.translatable("gui.nooktech.mob_data_bank.count", count[0], count[1]).withColor(TecText.QUIET));
        if (!this.enchantments.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.mob_data_bank.enchantments", TecText.number(this.enchantments.size()))
                    .withColor(TecText.QUIET));
        }
        for (Collected.Kind kind : Collected.Kind.values()) {
            int held = this.collected(kind).size();
            if (held > 0) {
                lines.accept(Component.translatable("gui.nooktech.mob_data_bank.collected." + kind.key(), TecText.number(held)).withColor(TecText.QUIET));
            }
        }
    }

    // ---------------------------------------------------------------- taken away

    /** Taken away, an egg left in its slot drops. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            Containers.dropContents(this.level, pos, this.eggs);
            Containers.dropContents(this.level, pos, this.books);
            Containers.dropContents(this.level, pos, this.collecting);
        }
    }

    // ---------------------------------------------------------------- saving, and its item

    private MobData data() {
        List<String> mapped = new ArrayList<>();
        for (Identifier mob : this.map) {
            mapped.add(mob == null ? "" : mob.toString());
        }
        return new MobData(List.copyOf(this.book), mapped, this.lastPowered, this.killsSeen, Optional.ofNullable(this.lastMob),
                this.enchantments, new Collected(List.copyOf(this.collected(Collected.Kind.TEMPLATES)),
                        List.copyOf(this.collected(Collected.Kind.PATTERNS)), List.copyOf(this.collected(Collected.Kind.DISCS))));
    }

    private void restore(MobData data) {
        this.book.clear();
        this.book.addAll(data.book());
        Arrays.fill(this.map, null);
        for (int i = 0; i < Math.min(STRENGTHS, data.redstoneMap().size()); i++) {
            this.map[i] = data.redstoneMap().get(i).isEmpty() ? null : Identifier.tryParse(data.redstoneMap().get(i));
        }
        this.lastPowered = data.lastPowered();
        this.killsSeen = data.killsSeen();
        this.lastMob = data.lastMob().orElse(null);
        this.enchantments.clear();
        this.enchantments.putAll(data.enchantments());
        this.collected.clear();
        for (Collected.Kind kind : Collected.Kind.values()) {
            if (!data.collected().of(kind).isEmpty()) {
                this.collected.put(kind, new LinkedHashSet<>(data.collected().of(kind)));
            }
        }
        this.revision++;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("mob_data", MobData.CODEC, this.data());
        output.putLong("last_switch", this.lastSwitch);
        output.putInt("redstone_signal", this.redstoneSignal);
        boolean lately = this.level != null && this.lastPowered != Long.MIN_VALUE && this.level.getGameTime() - this.lastPowered < LATELY;
        output.putBoolean("powered", this.powered || this.resumePowered || lately); // saved again before its first tick, still so
        output.storeNullable("pending_mob", Identifier.CODEC, this.pending);
        ContainerHelper.saveAllItems(output.child("eggs"), this.eggs.getItems());
        ContainerHelper.saveAllItems(output.child("books"), this.books.getItems());
        ContainerHelper.saveAllItems(output.child("collecting"), this.collecting.getItems());
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.read("mob_data", MobData.CODEC).ifPresent(this::restore);
        this.lastSwitch = input.getLongOr("last_switch", Long.MIN_VALUE);
        this.redstoneSignal = input.getIntOr("redstone_signal", -1);
        // saved with power (an old save says nothing: its unloaded hours count, as they did)
        this.resumePowered = input.getBooleanOr("powered", false);
        // a switch its redstone picked that still waited (an old save has none: nothing waits)
        this.pending = input.read("pending_mob", Identifier.CODEC).orElse(null);
        this.eggs.getItems().set(0, ItemStack.EMPTY);
        input.child("eggs").ifPresent(saved -> ContainerHelper.loadAllItems(saved, this.eggs.getItems()));
        this.books.getItems().set(0, ItemStack.EMPTY);
        input.child("books").ifPresent(saved -> ContainerHelper.loadAllItems(saved, this.books.getItems()));
        this.collecting.getItems().replaceAll(stack -> ItemStack.EMPTY);
        input.child("collecting").ifPresent(saved -> ContainerHelper.loadAllItems(saved, this.collecting.getItems()));
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }

    /**
     * Set down again after being carried (Nookworks' carried blocks: the Hand Truck, a rope): its book, map, enchantments,
     * eggs and books came with it, as into its item when it is broken, and so does its clock - the time it went without
     * power on the way counts, as lying in a chest does, not as a chunk left loaded with power (it joins whatever receiver
     * or Enchanter it is set beside).
     */
    @Override
    public void afterPut(net.minecraft.server.level.ServerLevel level, net.minecraft.world.level.block.Rotation rotation) {
        this.resumePowered = false;
    }

    /** Its book goes into its item when it is broken (the loot table copies it), with the time it last had power. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (this.hasData()) {
            components.set(TecComponents.MOB_DATA.get(), this.data());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        MobData data = components.get(TecComponents.MOB_DATA.get());
        if (data != null) {
            this.restore(data);
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("mob_data");
    }
}
