package dev.nooktech.deck;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.databank.BankUser;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.monitor.SongSource;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.NookworksConfig;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Tape Deck (テープデッキ; the user, 2026-11-22: one of the machines that use what a Data Bank has collected): a
 * jukebox on power that plays from a list. Alone, its list is the one disc in its slot, kept there as a jukebox keeps
 * it. Beside a Data Bank with power, the list is that disc and every disc the bank has learnt - on tape, so to say:
 * any of them played at a click, none taken out or put in. A track over, the next follows as its mode says: the same
 * again, the next in the list, or one at random.
 * <p>
 * A song is started and stopped as a jukebox's is - the game's own events at its place - so it is heard as far as a
 * jukebox, a client plays it as a record, and the Monitor's visualizer, joined by Audio Cable or standing against it,
 * shows it ({@link SongSource}). A redstone signal picks a track by its strength when it changes, as the Data Bank's
 * signal picks a mob: strength 1 the first of its list, 2 the second. A comparator reads the song playing as off a
 * jukebox. 5 FE/t while it plays; no gear - a tape runs at its one speed. It counts as one of its bank's uses.
 */
public class TapeDeckBlockEntity extends TecMachineBlockEntity implements BankUser, SongSource, dev.nookworks.carry.CarryAware {
    public static final int DISC = 0;
    public static final int FE_PER_TICK = 5;
    public static final int CAPACITY = 10_000;
    /**
     * What it takes in a tick: its own little and the whole of what a Data Bank beside it may draw on it - a hundred a
     * use, six at most. At 200 a bank serving two machines through a playing deck drew 205, and its discs cut out every
     * twenty seconds (r2, Gemini I-06).
     */
    public static final int MAX_INSERT = 1_280;
    /** Ticks a song is given past its length before the next, as a jukebox waits. */
    private static final int TAIL = 20;
    private static final int[] NO_SLOTS = {};

    /** What follows a track that is over. Saved by name; listed in the order its button turns through. */
    public enum Mode {
        ALL, ONE, SHUFFLE;

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static Mode byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : ALL;
        }
    }

    private Mode mode = Mode.ALL;
    /** The disc whose song it plays or last played, by its item's id; null before any. */
    private @Nullable Identifier track;
    private boolean playing;
    /** The game time the song playing began. */
    private long startedAt;
    /** The strength it read last; -1 before it has read any. */
    private int redstoneSignal = -1;

    public TapeDeckBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.TAPE_DECK.get(), pos, state, 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.TAPE_DECK;
    }

    @Override
    public void openScreen(Player player) {
        TapeDeckMenu.open(player, this);
    }

    public @Nullable MobDataBankBlockEntity bank() {
        return this.level == null ? null : MobDataBankBlockEntity.besideUser(this.level, this.worldPosition);
    }

    @Override
    public boolean drawForBank(long cost) {
        return this.payBank(cost);
    }

    public Mode mode() {
        return this.mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
        this.setChanged();
    }

    /** Its list: the disc in its slot, then every disc a bank with power beside it has learnt, each once. */
    public List<Item> tracks() {
        List<Item> tracks = new ArrayList<>();
        ItemStack own = this.items.get(DISC);
        if (own.has(DataComponents.JUKEBOX_PLAYABLE)) {
            tracks.add(own.getItem());
        }
        MobDataBankBlockEntity bank = this.bank();
        if (bank != null && bank.powered()) {
            for (Identifier id : bank.collected(Collected.Kind.DISCS)) {
                Item disc = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
                if (disc != Items.AIR && !tracks.contains(disc)) {
                    tracks.add(disc);
                }
            }
        }
        return tracks;
    }

    /** The disc whose song it plays, or last played; null for none. */
    public @Nullable Item track() {
        return this.track == null ? null : BuiltInRegistries.ITEM.getOptional(this.track).orElse(null);
    }

    public boolean playing() {
        return this.playing;
    }

    /** The song of {@code disc}; null for what a jukebox does not play. */
    public static @Nullable Holder<JukeboxSong> song(@Nullable Item disc) {
        return disc == null ? null : JukeboxSong.fromStack(new ItemStack(disc)).orElse(null);
    }

    /** Ticks the song playing has run; 0 while none plays. */
    public long elapsed() {
        return this.playing && this.level != null ? Math.max(0, this.level.getGameTime() - this.startedAt) : 0;
    }

    /**
     * Power a playing tick draws, the server's energy setting on it: by Nookworks' energy use alone, as a standing draw
     * is (the Storage Terminal's). A song is as long at any work time: divided by the work time as a job's share is, a
     * song cost four times its power where machines were set four times as fast, and a quarter where as slow - what
     * Codex's review of 2026-12-26 found of Nookworks' Motor idling (NW-12; the user of this: 「直していい」).
     */
    public static int cost() {
        return (int) Math.ceil(FE_PER_TICK * MachineTuning.factor(NookworksConfig.MACHINE_ENERGY));
    }

    /**
     * Plays {@code disc} from its start, if it is in its list and it has power; any song playing is cut off. Whether it
     * plays.
     */
    public boolean play(ServerLevel level, Item disc) {
        Holder<JukeboxSong> song = song(disc);
        if (song == null || !this.tracks().contains(disc) || this.energyStored() < cost() || !this.redstoneAllows()) {
            return false;
        }
        Item was = this.track();
        if (was != null && was != disc && !this.backing) {
            this.heard.addLast(was);
            while (this.heard.size() > HEARD_KEPT) {
                this.heard.pollFirst();
            }
        }
        this.backing = false;
        this.track = BuiltInRegistries.ITEM.getKey(disc);
        this.playing = true;
        // a disc of the bank's played, not the one in its own slot: lent by the bank
        if (this.items.get(DISC).getItem() != disc && this.bank() instanceof MobDataBankBlockEntity bank) {
            bank.lent(level, dev.nooktech.advancement.TecTriggers.TAPE_FROM_BANK);
        }
        this.startedAt = level.getGameTime();
        level.levelEvent(null, LevelEvent.SOUND_PLAY_JUKEBOX_SONG, this.worldPosition,
                level.registryAccess().lookupOrThrow(Registries.JUKEBOX_SONG).getId(song.value()));
        this.changedSong(level);
        return true;
    }

    /** Stops the song playing. */
    public void stop(ServerLevel level) {
        if (!this.playing) {
            return;
        }
        this.playing = false;
        level.levelEvent(LevelEvent.SOUND_STOP_JUKEBOX_SONG, this.worldPosition, 0);
        this.changedSong(level);
    }

    private void changedSong(ServerLevel level) {
        this.setChanged();
        level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
    }

    /** The track {@code by} places on from the one playing (or last played) in its list, wrapping; null with an empty list. */
    public @Nullable Item step(int by) {
        List<Item> tracks = this.tracks();
        if (tracks.isEmpty()) {
            return null;
        }
        int at = tracks.indexOf(this.track());
        return tracks.get(at < 0 ? 0 : Math.floorMod(at + by, tracks.size()));
    }

    /** The track that follows the one just over, as its mode says. */
    private @Nullable Item following(ServerLevel level) {
        List<Item> tracks = this.tracks();
        if (tracks.isEmpty()) {
            return null;
        }
        return switch (this.mode) {
            case ONE -> tracks.contains(this.track()) ? this.track() : tracks.get(0);
            case ALL -> this.step(1);
            case SHUFFLE -> this.shuffled(level);
        };
    }

    /**
     * The tracks played before, the latest last, for the back key while shuffling: back goes to the one heard before, as
     * a player's shuffle does. Not saved; kept short.
     */
    private final java.util.ArrayDeque<Item> heard = new java.util.ArrayDeque<>();
    private static final int HEARD_KEPT = 32;

    /** A track picked at random from its list, never the one now playing while there are others. */
    private @Nullable Item shuffled(ServerLevel level) {
        List<Item> tracks = new java.util.ArrayList<>(this.tracks());
        if (tracks.size() > 1) {
            tracks.remove(this.track());
        }
        return tracks.isEmpty() ? null : tracks.get(level.getRandom().nextInt(tracks.size()));
    }

    /**
     * What the next key plays: the next in the list, or, shuffling, one picked at random (the user, 2026-11-23: 「シャッ
     * フル再生を選択中に ▶| を押すと、次のレコードもランダムに選ばれるようにしたほうがいい」).
     */
    public @Nullable Item next(ServerLevel level) {
        return this.mode == Mode.SHUFFLE ? this.shuffled(level) : this.step(1);
    }

    /** What the back key plays: the one before in the list, or, shuffling, the one heard before (the list's if none). */
    public @Nullable Item previous() {
        if (this.mode == Mode.SHUFFLE) {
            List<Item> tracks = this.tracks();
            while (!this.heard.isEmpty()) {
                Item before = this.heard.pollLast();
                if (before != this.track() && tracks.contains(before)) {
                    this.backing = true;
                    return before;
                }
            }
        }
        return this.step(-1);
    }

    /** Set while the back key's track starts: it is not noted as heard, so back goes on further back. */
    private boolean backing;

    public static void serverTick(Level level, BlockPos pos, BlockState state, TapeDeckBlockEntity deck) {
        ServerLevel server = (ServerLevel) level;
        deck.readRedstone(server);
        if (deck.playing) {
            Holder<JukeboxSong> song = song(deck.track());
            int cost = cost();
            if (song == null || !deck.tracks().contains(deck.track())) {
                deck.stop(server); // its disc taken out, its bank gone
            } else if (deck.energyStored() < cost || !deck.redstoneAllows()) {
                deck.stop(server);
            } else {
                deck.addEnergy(-cost);
                if (deck.elapsed() >= song.value().lengthInTicks() + TAIL) {
                    Item next = deck.following(server);
                    deck.stop(server);
                    if (next != null) {
                        deck.play(server, next);
                    }
                }
            }
        }
        deck.setStatus(deck.playing ? TecStatus.RUNNING : deck.tracks().isEmpty() ? TecStatus.NO_TRACKS
                : !deck.redstoneAllows() ? TecStatus.REDSTONE : deck.energyStored() < cost() ? TecStatus.NO_POWER : TecStatus.IDLE);
        deck.showLamp(level, pos);
    }

    /** A redstone signal that changes picks a track by its strength: 1 the first of its list, 2 the second, and so on. */
    private void readRedstone(ServerLevel level) {
        int signal = level.getBestNeighborSignal(this.worldPosition);
        if (signal == this.redstoneSignal) {
            return;
        }
        boolean first = this.redstoneSignal < 0;
        this.redstoneSignal = signal;
        this.setChanged();
        List<Item> tracks = this.tracks();
        if (!first && signal >= 1 && signal <= tracks.size()) {
            this.play(level, tracks.get(signal - 1));
        }
    }

    // ---------------------------------------------------------------- what others read of it

    @Override
    public @Nullable String playingSong() {
        Holder<JukeboxSong> song = this.playing ? song(this.track()) : null;
        return song == null ? null : song.value().soundEvent().value().location().toString();
    }

    @Override
    public long songStarted() {
        return this.startedAt;
    }

    /** As a jukebox's: the song playing's own strength; 0 while none plays. */
    @Override
    public int comparatorSignal() {
        Holder<JukeboxSong> song = this.playing ? song(this.track()) : null;
        return song == null ? 0 : song.value().comparatorOutput();
    }

    @Override
    public int guiEnergyRate() {
        return cost();
    }

    @Override
    public int guiProgress() {
        return (int) Math.min(this.elapsed(), this.guiProgressMax());
    }

    @Override
    public int guiProgressMax() {
        Holder<JukeboxSong> song = this.playing ? song(this.track()) : null;
        return song == null ? 0 : song.value().lengthInTicks();
    }

    /** Its status, and the song playing. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Holder<JukeboxSong> song = this.playing ? song(this.track()) : null;
        if (song != null) {
            lines.accept(Component.translatable("gui.nooktech.jade.tape_deck.playing", song.value().description()).withColor(TecText.QUIET));
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == DISC && stack.has(DataComponents.JUKEBOX_PLAYABLE);
    }

    /** Nothing goes in or out by a hopper: its disc is set by hand, as its list is its bank's. */
    @Override
    public int[] getSlotsForFace(Direction side) {
        return NO_SLOTS;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    /** Broken, its song stops with it. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.playing && this.level != null && !this.level.isClientSide()) {
            this.level.levelEvent(LevelEvent.SOUND_STOP_JUKEBOX_SONG, pos, 0);
        }
    }

    /** Carried off, its song stops where it stood (it is not broken, so {@link #preRemoveSideEffects} is not asked), and is not taken up where it is put. */
    @Override
    public void beforeCarried(ServerLevel level) {
        if (this.playing) {
            level.levelEvent(LevelEvent.SOUND_STOP_JUKEBOX_SONG, this.worldPosition, 0);
        }
    }

    @Override
    public void afterPut(ServerLevel level, net.minecraft.world.level.block.Rotation rotation) {
        this.playing = false;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("mode", this.mode.key());
        if (this.track != null) {
            output.putString("track", this.track.toString());
        }
        output.putBoolean("playing", this.playing);
        output.putLong("started_at", this.startedAt);
        output.putInt("redstone_signal", this.redstoneSignal);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String mode = input.getStringOr("mode", "all");
        this.mode = Mode.ALL;
        for (Mode each : Mode.values()) {
            if (each.key().equals(mode)) {
                this.mode = each;
            }
        }
        this.track = Identifier.tryParse(input.getStringOr("track", ""));
        if (this.track != null && this.track.getPath().isEmpty()) {
            this.track = null;
        }
        this.playing = input.getBooleanOr("playing", false);
        this.startedAt = input.getLongOr("started_at", 0L);
        this.redstoneSignal = input.getIntOr("redstone_signal", -1);
    }
}
