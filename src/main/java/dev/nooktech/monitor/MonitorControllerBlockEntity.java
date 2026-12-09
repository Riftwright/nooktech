package dev.nooktech.monitor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mojang.serialization.Codec;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.storage.StockReader;
import dev.nookworks.NookworksConfig;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.photo.CameraItem;
import dev.nookworks.photo.Photo;
import dev.nookworks.photo.PhotoPrints;
import dev.nookworks.photo.Photos;
import dev.nookworks.poster.Posters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Unit;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Monitor Controller's machine: it finds the screen it drives (MonitorLayout, looked at again every half second),
 * keeps it on for {@link #cost} - a light 1 FE a tick for each panel - and holds what it shows: up to {@link #SLOTS}
 * photos (Nookworks' photos printed as posters), shown one after another, and its settings ({@link MonitorSettings}).
 * Without the power, stopped by redstone, or with no screen, the screen is the plain white of a screen with nothing on it.
 * Once it has gone dark for want of power it comes on again only with a second's worth stored, so a supply a little
 * short of its draw does not have it flicker.
 * <p>
 * The client is told what it needs to draw the screen - its size, whether it is on, the settings, the photos and which
 * is up - each time any of it changes; the photos' pictures it asks Nookworks for itself.
 * <p>
 * On its stock page it holds up to {@link MonitorSettings#STOCK_LINES} items as ghosts (copies of one, never taken from the
 * player) and counts each across the storage network of a Storage Cable touching it on any side (StockReader: twice a
 * second while the screen is on and shows them, the network walked again every two seconds, only the containers its owner
 * could take from), the counts told to the client as they change. It is joined by touching the cable, as a container is,
 * not by being a part of the network: the cable plugs into it, and no network is walked on through it.
 * <p>
 * On its visualizer page it listens to the jukeboxes and note blocks joined to it (VisualizerSources: touching it, or
 * along Audio Cable), looked for again every second while the page is up. A client is told which record is playing and
 * when it began - of the jukeboxes joined, the nearest that plays - and works out the sound's shape itself from the
 * record's own file; each note a joined note block sounds is sent to the clients watching, as it sounds.
 */
public class MonitorControllerBlockEntity extends TecMachineBlockEntity {
    public static final int SLOTS = 9;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: the largest screen's draw five times over, as the Chunk Loader takes its square's. */
    public static final int MAX_INSERT = 1_000;
    /** The seconds' worth it must have stored to come on again after it went dark for want of power. */
    public static final int START_TICKS = 20;
    /** How often it looks again for its screen, in ticks. */
    public static final int RESCAN = 10;
    /** Its nine photo places in a row, as its screen shows them (MonitorMenu): only for the add-on's machine info. */
    public static final TecLayout LAYOUT = new TecLayout("monitor_controller", TecLayout.Gauge.NONE, 0, 0, -1, -1, photoSpots(), List.of(),
            false, false);

    /** One line of its stock page: the ghost slot it is of, its item, how many the network holds, its threshold, whether under it. */
    public record StockLine(int slot, ItemStack item, long count, int threshold, boolean low) {}

    /** What it is doing, for its screen and Jade. */
    public enum State {
        ON, NO_POWER, REDSTONE, NO_SCREEN;

        public static State byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NO_SCREEN;
        }
    }

    private MonitorSettings settings = MonitorSettings.DEFAULT;
    private MonitorLayout.Rect rect = MonitorLayout.Rect.NONE;
    /** The screen the quest book's "big screen" asks for: 4 panels across and 3 down, or more. */
    private static final int BIG_WIDTH = 4;
    private static final int BIG_HEIGHT = 3;
    private boolean on;
    private State state = State.NO_SCREEN;
    /** The photo up now, of those it has (its place among them, not its slot). */
    private int slide;
    private int slideTicks;
    private int rescan;
    private int rate;
    private boolean sync = true;
    /** Whether the cables round it have been fitted to it since it was loaded (fitCables). Not saved. */
    private boolean cablesFitted;
    private int[] lastPhotos = new int[0];
    /** The stock page's items: ghosts, one of each, never dropped. */
    private final SimpleContainer stock = new SimpleContainer(MonitorSettings.STOCK_LINES) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            MonitorControllerBlockEntity.this.stockChanged();
        }
    };
    private final StockReader reader = new StockReader();
    /** How many of each stock item the network held when last counted (on a client, as it was told). */
    private long[] stockCounts = new long[MonitorSettings.STOCK_LINES];
    /** Whether a cable joined toward it stood beside it when last walked, and how many containers it counted in. */
    private boolean stockJoined;
    private int stockContainers;
    /** Counted again on its next tick: its stock items changed. */
    private boolean stockSoon = true;
    /** How often it looks again for the sources of its visualizer page, in ticks. */
    public static final int SOURCES_EVERY = 20;
    /** The jukeboxes and note blocks joined to it when last looked for (the server's; not saved). */
    private VisualizerSources.Found sources = VisualizerSources.Found.NONE;
    private int sourcesIn;
    /** Whether it is among the loaded controllers VisualizerSources keeps. Not saved. */
    private boolean listed;
    /** The notes of joined note blocks it has shown since it was loaded (for tests). */
    private int notesHeard;
    /** The record playing on its nearest playing jukebox - its sound event's id, or none - and the game time it began. */
    private String song = "";
    private long songStarted;
    /** How many jukeboxes and note blocks are joined (on a client, as it was told). */
    private int jukeboxCount;
    private int noteCount;

    // ---- what the client keeps of it, to draw ----
    private int[] shownPhotos = new int[0];
    /** The photo up before this one, and when (the client's game time) the change came: the new one fades in over it. */
    private int previousPhoto;
    private long slideChangedAt = Long.MIN_VALUE / 2;

    public MonitorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.MONITOR_CONTROLLER.get(), pos, state, SLOTS, CAPACITY, MAX_INSERT, 0);
    }

    private static List<TecLayout.Spot> photoSpots() {
        List<TecLayout.Spot> spots = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            spots.add(new TecLayout.Spot(MonitorMenu.SLOT_X + i * 18, MonitorMenu.SLOT_Y, false, false, true));
        }
        return List.copyOf(spots);
    }

    @Override
    public TecLayout layout() {
        return LAYOUT;
    }

    /** The number of the photo printed as {@code stack} (Nookworks' poster of a photo), or 0 for anything else. */
    public static int photoOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        PhotoPrints.Print print = PhotoPrints.parse(Posters.idOf(stack));
        return print == null ? 0 : print.photo();
    }

    /**
     * A photo taken onto the screen from a camera: the whole photo as a print (its 4 x 3), marked a screen copy
     * (TecComponents.SCREEN_COPY). The user, 2026-11-04: a photo printed would be hung as a poster; the camera's photos
     * should go onto the monitor as they are, as the Printing Press lists them (「印刷してからモニターに入れる意味がわからん」).
     */
    public static ItemStack screenCopy(int photo) {
        ItemStack stack = Posters.item(PhotoPrints.id(photo, new Photo.Size(4, 3)));
        stack.set(TecComponents.SCREEN_COPY.get(), Unit.INSTANCE);
        return stack;
    }

    public static boolean isScreenCopy(ItemStack stack) {
        return stack.has(TecComponents.SCREEN_COPY.get());
    }

    /** The most camera photos the screen lists: two rows of five. */
    public static final int CAMERA_SHOWN = 10;

    /**
     * The photos in the cameras {@code player} carries, newest first, each once, at most {@link #CAMERA_SHOWN}: what the
     * screen's camera list shows, and what its buttons count by.
     */
    public static List<Integer> cameraPhotos(Player player) {
        List<Integer> out = new ArrayList<>();
        for (ItemStack stack : player.getInventory()) {
            if (stack.getItem() instanceof CameraItem) {
                List<Integer> kept = CameraItem.photos(stack);
                for (int i = kept.size() - 1; i >= 0 && out.size() < CAMERA_SHOWN; i--) {
                    if (!out.contains(kept.get(i))) {
                        out.add(kept.get(i));
                    }
                }
            }
        }
        return out;
    }

    /** Whether photo {@code photo} is on the screen already, printed or from a camera. */
    public boolean showing(int photo) {
        for (int i = 0; i < SLOTS; i++) {
            if (photoOf(this.getItem(i)) == photo) {
                return true;
            }
        }
        return false;
    }

    /**
     * Photo {@code photo}, in a camera {@code player} carries, put on the screen in its first empty photo place, as a
     * screen copy. Marked printed with Nookworks (Photos.printed): from now on it is shown to whoever sees the screen, as
     * a print on a wall is, and stays when the camera lets it go. False if they carry no camera holding it, it is up
     * already, or every place is taken.
     */
    public boolean takeFromCamera(ServerPlayer player, int photo) {
        int slot = this.firstEmptySlot();
        if (slot < 0 || this.showing(photo) || !Photos.carries(player, photo) || Photos.get(player.level().getServer(), photo) == null) {
            return false;
        }
        Photos.printed(player.level().getServer(), photo);
        this.setItem(slot, screenCopy(photo));
        return true;
    }

    /**
     * The power a screen of {@code panels} panels draws a tick, by Nookworks' power setting (1 FE a panel by default):
     * standing draws follow Nookworks' energy use alone, as the Data Bank's does: divided by its work time as a job's
     * share is, they grew cheaper as machines were set slower (r21 review, T08-3, D10-6).
     */
    public static int cost(int panels) {
        return panels <= 0 ? 0 : Math.max(1, (int) Math.ceil(panels * MachineTuning.factor(NookworksConfig.MACHINE_ENERGY)));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MonitorControllerBlockEntity controller) {
        controller.tick((ServerLevel) level, pos, state);
    }

    private void tick(ServerLevel level, BlockPos pos, BlockState blockState) {
        if (!this.cablesFitted) {
            this.cablesFitted = true;
            blockState = fitCables(level, pos, blockState);
        }
        if (!this.listed) {
            this.listed = true;
            VisualizerSources.loaded(this);
        }
        if (--this.rescan <= 0) {
            this.rescan = RESCAN;
            MonitorLayout.Rect found = MonitorLayout.find(level, pos, blockState.getValue(MonitorControllerBlock.FACING));
            if (!found.equals(this.rect)) {
                this.rect = found;
                this.sync = true;
            }
        }
        int panels = this.rect.panels();
        this.rate = cost(panels);
        boolean nowOn = false;
        State now;
        if (panels == 0) {
            now = State.NO_SCREEN;
        } else if (!this.redstoneAllows()) {
            now = State.REDSTONE;
        } else if (this.energyStored() >= (this.on ? this.rate : Math.min(this.rate * START_TICKS, CAPACITY))) {
            this.addEnergy(-this.rate);
            nowOn = true;
            now = State.ON;
        } else {
            now = State.NO_POWER;
        }
        this.state = now;
        if (nowOn != this.on) {
            this.on = nowOn;
            this.sync = true;
        }
        int[] photos = this.photos();
        if (!Arrays.equals(photos, this.lastPhotos)) {
            this.lastPhotos = photos;
            this.sync = true;
        }
        int count = photos.length;
        if (this.slide >= Math.max(1, count)) {
            this.slide = 0;
            this.slideTicks = 0;
            this.sync = true;
        }
        if (this.on && this.settings.mode() == MonitorSettings.PHOTOS && count > 1 && ++this.slideTicks >= this.settings.intervalTicks()) {
            this.slideTicks = 0;
            this.slide = (this.slide + 1) % count;
            this.sync = true;
        }
        if (this.on && this.settings.mode() == MonitorSettings.STOCK
                && (this.stockSoon || Math.floorMod(level.getGameTime() + pos.hashCode(), StockReader.COUNT_EVERY) == 0)) {
            this.stockSoon = false;
            this.countStock(level, pos, blockState);
        }
        this.listen(level);
        this.setStatus(switch (now) {
            case ON -> TecStatus.RUNNING;
            case NO_POWER -> TecStatus.NO_POWER;
            case REDSTONE -> TecStatus.REDSTONE;
            case NO_SCREEN -> TecStatus.NOT_FORMED;
        });
        this.showLamp(level, pos);
        boolean synced = this.sync;
        if (this.sync) {
            this.sync = false;
            this.setChanged();
            level.sendBlockUpdated(pos, blockState, blockState, Block.UPDATE_CLIENTS);
        }
        // judged as what it shows changes, and now and then besides, for one who comes to a screen showing the same: each
        // controller in a tick of its own (its stock counted so too, as a Stock Sensor's is), not all of them in one
        boolean due = Math.floorMod(level.getGameTime() + pos.hashCode(), JUDGE_EVERY) == 0;
        if (synced || due) {
            this.judge(level, pos, blockState, count, due);
        }
    }

    /**
     * Whether a photo it shows was taken in Nookworks' If (Photos#dimensionOf: a photo of before dimensions were kept is of
     * none): the pack's challenge of a memory of the dead world, shown at home.
     */
    private boolean showsTheIf(ServerLevel level) {
        for (int photo : this.photos()) {
            if (dev.nookworks.photo.Photos.dimensionOf(level.getServer(), photo).filter(dev.nookworks.ifworld.IfWorld.KEY::equals).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** How often (ticks) a screen showing something steady is looked at for the quest book's judges. */
    private static final int JUDGE_EVERY = 40;

    /**
     * Something on the screen - photos, text or a sign, a network's stock, a record's sound: the quest book's judge of that
     * page for those near it, of a big screen, and of a control room (a stock page counting a network with a Storage
     * Terminal and a Stock Sensor on it too).
     */
    private void judge(ServerLevel level, BlockPos pos, BlockState blockState, int count, boolean due) {
        boolean showing = this.on && switch (this.settings.mode()) {
            case MonitorSettings.PHOTOS -> count > 0;
            case MonitorSettings.STOCK -> !this.stock.isEmpty() && this.stockJoined;
            case MonitorSettings.VISUALIZER -> !this.song.isEmpty();
            default -> !this.settings.shownLines().isEmpty() || this.settings.symbol() != MonitorSymbols.NONE;
        };
        // the If's photos at home: its owner's, whoever stands at it
        if (showing && this.settings.mode() == MonitorSettings.PHOTOS && this.owner() != null && this.showsTheIf(level)) {
            TecTriggers.didOwner(level, this.owner(), TecTriggers.IF_SLIDESHOW);
        }
        if (showing && TecTriggers.anyNear(level, pos)) {
            TecTriggers.didNear(level, pos, switch (this.settings.mode()) {
                case MonitorSettings.PHOTOS -> TecTriggers.MONITOR_PHOTO;
                case MonitorSettings.STOCK -> TecTriggers.MONITOR_STOCK;
                case MonitorSettings.VISUALIZER -> TecTriggers.MONITOR_SOUND;
                default -> TecTriggers.MONITOR_TEXT;
            });
            if (this.rect.width() >= BIG_WIDTH && this.rect.height() >= BIG_HEIGHT) {
                TecTriggers.didNear(level, pos, TecTriggers.MONITOR_BIG);
            }
            // the network walked for a control room only now and then, not at each change of its counts, and only for one
            // near who has not yet earned it (the review of 2026-12-05: twenty stock pages on a network of 4,096 cables
            // walked it in one tick every two seconds, a twentieth of a second, for players who had it)
            if (this.settings.mode() == MonitorSettings.STOCK && due && TecTriggers.anyNearLacking(level, pos, TecTriggers.CONTROL_ROOM)
                    && dev.nooktech.storage.StorageNetwork.hasTerminalAndSensor(level, dev.nooktech.storage.StorageNetwork.readerStarts(level, pos, blockState))) {
                TecTriggers.didNear(level, pos, TecTriggers.CONTROL_ROOM);
            }
        }
    }

    /**
     * Its visualizer page's sources looked for (every {@link #SOURCES_EVERY} ticks, and at once when a cable near it is
     * laid or taken up), and the record playing found: the first of its jukeboxes, nearest first, that plays. The client
     * is told when the record or its start changes, or how many sources are joined. With the page not up, or the screen
     * off, it listens to nothing.
     */
    private void listen(ServerLevel level) {
        if (!this.on || this.settings.mode() != MonitorSettings.VISUALIZER) {
            if (!this.song.isEmpty() || this.jukeboxCount != 0 || this.noteCount != 0) {
                this.sources = VisualizerSources.Found.NONE;
                this.song = "";
                this.songStarted = 0;
                this.jukeboxCount = 0;
                this.noteCount = 0;
                this.sync = true;
            }
            this.sourcesIn = 0;
            return;
        }
        if (--this.sourcesIn <= 0) {
            this.sourcesIn = SOURCES_EVERY;
            this.sources = VisualizerSources.walk(level, this.worldPosition);
            if (this.sources.jukeboxes().size() != this.jukeboxCount || this.sources.notes().size() != this.noteCount) {
                this.jukeboxCount = this.sources.jukeboxes().size();
                this.noteCount = this.sources.notes().size();
                this.sync = true;
            }
        }
        String playing = "";
        long started = 0;
        for (BlockPos at : this.sources.jukeboxes()) {
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.JukeboxBlockEntity jukebox
                    && jukebox.getSongPlayer().isPlaying() && jukebox.getSongPlayer().getSong() != null) {
                playing = jukebox.getSongPlayer().getSong().soundEvent().value().location().toString();
                started = level.getGameTime() - jukebox.getSongPlayer().getTicksSinceSongStarted();
                break;
            }
            // the Tape Deck, which plays as a jukebox does
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof SongSource source && source.playingSong() != null) {
                playing = source.playingSong();
                started = source.songStarted();
                break;
            }
        }
        // the start told again only when it has moved (the game's ticks frozen and let go): a tick or two is the two
        // block entities' order within a tick
        if (!playing.equals(this.song) || !playing.isEmpty() && Math.abs(started - this.songStarted) > 2) {
            this.song = playing;
            this.songStarted = started;
            this.sync = true;
        }
    }

    /**
     * Whether redstone lets it run, a jukebox beside it left out of the reckoning: a jukebox gives a full signal of its own
     * while it plays, and one set against the controller is there to be listened to - it would switch the screen off for
     * as long as its record ran. A signal through any other side counts as ever.
     */
    @Override
    protected boolean redstoneAllows() {
        if (this.level == null) {
            return false;
        }
        boolean signal = false;
        for (Direction dir : Direction.values()) {
            BlockPos next = this.worldPosition.relative(dir);
            if (!(this.level.getBlockState(next).getBlock() instanceof net.minecraft.world.level.block.JukeboxBlock) && this.level.hasSignal(next, dir)) {
                signal = true;
                break;
            }
        }
        return this.redstone.allows(signal);
    }

    /** Its sources are looked for again on its next tick: a cable near it laid or taken up, a test's blocks set down. */
    public void sourcesSoon() {
        this.sourcesIn = 0;
    }

    /** Whether the note block at {@code pos} is joined to it and its visualizer page is up and on. */
    public boolean listensTo(BlockPos pos) {
        return this.on && this.settings.mode() == MonitorSettings.VISUALIZER && this.sources.notes().contains(pos);
    }

    /** A joined note block sounded {@code note} (0 to 24) on {@code instrument}: told to the clients watching its chunk. */
    void noteHeard(ServerLevel level, net.minecraft.world.level.block.state.properties.NoteBlockInstrument instrument, int note) {
        this.notesHeard++;
        MonitorNetwork.Note told = new MonitorNetwork.Note(this.worldPosition, instrument.ordinal(), note);
        // only to a connection that takes the packet: one that does not (a test's stand-in player) would fail the send, and
        // with it the note block's own event
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(net.minecraft.world.level.ChunkPos.containing(this.worldPosition), false)) {
            if (player.connection.hasChannel(MonitorNetwork.Note.TYPE)) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, told);
            }
        }
    }

    /** The notes it has shown since it was loaded. */
    public int notesHeard() {
        return this.notesHeard;
    }

    /** The record its visualizer shows: its sound event's id, or empty for none. */
    public String song() {
        return this.song;
    }

    /** The game time the record its visualizer shows began. */
    public long songStarted() {
        return this.songStarted;
    }

    /** The jukeboxes joined to it, as last looked for. */
    public int jukeboxCount() {
        return this.jukeboxCount;
    }

    /** The note blocks joined to it, as last looked for. */
    public int noteCount() {
        return this.noteCount;
    }

    @Override
    public void setRemoved() {
        VisualizerSources.unloaded(this);
        this.listed = false;
        super.setRemoved();
    }

    /** Counts its stock items across its network; the client told if any count, or whether it is joined, changed. */
    private void countStock(ServerLevel level, BlockPos pos, BlockState blockState) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < MonitorSettings.STOCK_LINES; i++) {
            items.add(this.stock.getItem(i));
        }
        long[] counts = this.reader.count(level, pos, blockState, this, items, this.settings.matchModes());
        if (!Arrays.equals(counts, this.stockCounts) || this.reader.joined() != this.stockJoined
                || this.reader.containers() != this.stockContainers) {
            this.stockCounts = counts;
            this.stockJoined = this.reader.joined();
            this.stockContainers = this.reader.containers();
            this.sync = true;
        }
    }

    private void stockChanged() {
        this.stockSoon = true;
        this.sync = true;
        this.setChanged();
    }

    /** Its stock page's items: ghost slots, set and cleared on its screen. */
    public SimpleContainer stockSlots() {
        return this.stock;
    }

    /** Sets stock line {@code line}'s item to a copy of one of {@code stack} (empty clears it). */
    public void setStockItem(int line, ItemStack stack) {
        this.stock.setItem(line, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    /** Something beside it changed: a cable laid or cut beside it, and its network is walked and counted again at once. */
    /**
     * Its sockets and the cables round it fitted to each other at its first tick after loading, for a world saved before a
     * Storage Cable ran on into it and before it drew Nookworks' Energy Cable: a Storage Cable's side toward it saved as
     * a plug is made a run (its flange stood out at the face, ahead of the controller's own socket), and its own sides
     * read again (an Energy Cable beside it, joined, drawn on into it). A side in a chunk not loaded is left as it is.
     * Returns its state as it now is.
     */
    private static BlockState fitCables(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState fitted = state;
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (!level.isLoaded(next)) {
                continue;
            }
            BlockState there = level.getBlockState(next);
            net.minecraft.world.level.block.state.properties.EnumProperty<dev.nooktech.storage.StorageCableBlock.Side> side =
                    dev.nooktech.storage.StorageCableBlock.SIDES.get(dir.getOpposite());
            if (there.getBlock() instanceof dev.nooktech.storage.StorageCableBlock && there.getValue(side) == dev.nooktech.storage.StorageCableBlock.Side.PLUG) {
                there = there.setValue(side, dev.nooktech.storage.StorageCableBlock.Side.CABLE);
                level.setBlock(next, there, Block.UPDATE_CLIENTS);
            }
            fitted = fitted.setValue(MonitorControllerBlock.CABLED.get(dir), MonitorControllerBlock.plugOf(there, dir));
        }
        if (fitted != state) {
            level.setBlock(pos, fitted, Block.UPDATE_CLIENTS);
        }
        return fitted;
    }

    public void lookAgain() {
        if (this.level != null && this.reader.besideChanged(this.level, this.worldPosition, this.getBlockState())) {
            this.stockSoon = true;
        }
    }

    /**
     * The lines its stock page shows: each item set, in the order of its slots, with how many the network held when last
     * counted, its threshold, and whether it is under it (red on the screen).
     */
    public List<StockLine> stockLines() {
        List<StockLine> lines = new ArrayList<>();
        for (int i = 0; i < MonitorSettings.STOCK_LINES; i++) {
            ItemStack item = this.stock.getItem(i);
            if (item.isEmpty()) {
                continue;
            }
            long count = i < this.stockCounts.length ? this.stockCounts[i] : 0;
            int threshold = this.settings.threshold(i);
            lines.add(new StockLine(i, item, count, threshold, threshold > 0 && count < threshold));
        }
        return lines;
    }

    /** How many of stock line {@code slot}'s item the network held when last counted (on a client, as it was told). */
    public long stockCount(int slot) {
        return slot >= 0 && slot < this.stockCounts.length ? this.stockCounts[slot] : 0;
    }

    /** Whether a Storage Cable joined toward it stood beside it when it last walked its network. */
    public boolean stockJoined() {
        return this.stockJoined;
    }

    /** The containers it counted in when it last walked its network. */
    public int stockContainers() {
        return this.stockContainers;
    }

    /** The photos it holds, in the order of its places, empty ones left out. */
    public int[] photos() {
        if (this.level != null && this.level.isClientSide()) {
            return this.shownPhotos;
        }
        int[] out = new int[SLOTS];
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            int photo = photoOf(this.getItem(i));
            if (photo > 0) {
                out[n++] = photo;
            }
        }
        return Arrays.copyOf(out, n);
    }

    /** The first photo place with nothing in it; -1 if all are taken. */
    public int firstEmptySlot() {
        for (int i = 0; i < SLOTS; i++) {
            if (this.getItem(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /** The photo up now (its number), or 0 for none. */
    public int currentPhoto() {
        int[] photos = this.photos();
        return photos.length == 0 ? 0 : photos[Math.min(this.slide, photos.length - 1)];
    }

    /** The slot of the photo up now, or -1 for none: its screen marks it. */
    public int currentSlot() {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (photoOf(this.getItem(i)) > 0 && n++ == this.slide) {
                return i;
            }
        }
        return -1;
    }

    public MonitorSettings settings() {
        return this.settings;
    }

    /** Sets what it shows (from its screen), made sound first. */
    public void setSettings(MonitorSettings settings) {
        MonitorSettings next = settings.sanitized();
        if (next.equals(this.settings)) {
            return;
        }
        if (next.interval() != this.settings.interval()) {
            this.slideTicks = 0;
        }
        if (next.mode() != this.settings.mode() || !next.matches().equals(this.settings.matches())) {
            this.stockSoon = true;
        }
        if (next.mode() != this.settings.mode()) {
            this.sourcesIn = 0;
        }
        this.settings = next;
        this.sync = true;
        this.setChanged();
    }

    public MonitorLayout.Rect rect() {
        return this.rect;
    }

    /** Whether its screen is on. */
    public boolean isOn() {
        return this.on;
    }

    public State state() {
        return this.state;
    }

    public int slide() {
        return this.slide;
    }

    /** On the client: the photo up before this one, fading out under it. */
    public int previousPhoto() {
        return this.previousPhoto;
    }

    /** On the client: the game time the photo up now came up. */
    public long slideChangedAt() {
        return this.slideChangedAt;
    }

    public Direction facing() {
        return this.getBlockState().getValue(MonitorControllerBlock.FACING);
    }

    /** Looks for its screen again on its next tick (a test's panels set down). */
    public void rescanSoon() {
        this.rescan = 0;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= 0 && slot < SLOTS && photoOf(stack) > 0 && !isScreenCopy(stack);
    }

    @Override
    public void openScreen(Player player) {
        MonitorMenu.open(player, this);
    }

    @Override
    public int guiEnergyRate() {
        return this.rate;
    }

    /** Its line as Jade and its screen say it: on (with its size and draw), dark for want of power, stopped, or no screen. */
    @Override
    public Component status() {
        return line(this.state, this.rect, this.rate);
    }

    /** What a controller in {@code state} driving {@code rect} at {@code rate} FE a tick says. */
    public static Component line(State state, MonitorLayout.Rect rect, int rate) {
        return switch (state) {
            case ON -> Component.translatable("gui.nooktech.monitor.status.on", rect.width(), rect.height(), TecText.number(rate))
                    .withColor(TecStatus.RUNNING.colour());
            case NO_POWER -> TecStatus.NO_POWER.line(LAYOUT, 0, 0, rate).copy().withColor(TecStatus.NO_POWER.colour());
            case REDSTONE -> TecStatus.REDSTONE.line(LAYOUT, 0, 0, rate).copy().withColor(TecStatus.REDSTONE.colour());
            case NO_SCREEN -> Component.translatable("gui.nooktech.monitor.status.no_screen").withColor(TecText.WARN);
        };
    }

    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        int[] photos = this.photos();
        if (this.settings.mode() == MonitorSettings.PHOTOS && photos.length > 0) {
            lines.accept(Component.translatable("gui.nooktech.monitor.jade.photo", Math.min(this.slide, photos.length - 1) + 1, photos.length)
                    .withColor(TecText.QUIET));
        }
        if (this.settings.mode() == MonitorSettings.STOCK) {
            List<StockLine> stock = this.stockLines();
            long low = stock.stream().filter(StockLine::low).count();
            if (!this.stockJoined) {
                lines.accept(Component.translatable("gui.nooktech.monitor.jade.stock_not_joined").withColor(TecText.WARN));
            } else if (!stock.isEmpty()) {
                lines.accept(Component.translatable("gui.nooktech.monitor.jade.stock", stock.size(), low)
                        .withColor(low > 0 ? TecText.BAD : TecText.QUIET));
            }
        }
        if (this.settings.mode() == MonitorSettings.VISUALIZER && this.on) {
            lines.accept(this.jukeboxCount + this.noteCount == 0
                    ? Component.translatable("gui.nooktech.monitor.jade.no_sources").withColor(TecText.WARN)
                    : Component.translatable("gui.nooktech.monitor.jade.sources", this.jukeboxCount, this.noteCount).withColor(TecText.QUIET));
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("monitor", MonitorSettings.CODEC, this.settings);
        output.putInt("slide", this.slide);
        ContainerHelper.saveAllItems(output.child("stock_items"), this.stock.getItems());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        boolean client = this.level != null && this.level.isClientSide();
        int before = client ? this.currentPhoto() : 0;
        super.loadAdditional(input);
        this.settings = input.read("monitor", MonitorSettings.CODEC).orElse(MonitorSettings.DEFAULT);
        this.slide = Math.max(0, input.getIntOr("slide", 0));
        for (int i = 0; i < MonitorSettings.STOCK_LINES; i++) {
            this.stock.getItems().set(i, ItemStack.EMPTY);
        }
        input.child("stock_items").ifPresent(saved -> ContainerHelper.loadAllItems(saved, this.stock.getItems()));
        input.read("stock_counts", Codec.LONG.listOf()).ifPresent(counts -> {
            this.stockCounts = new long[MonitorSettings.STOCK_LINES];
            for (int i = 0; i < Math.min(counts.size(), this.stockCounts.length); i++) {
                this.stockCounts[i] = counts.get(i);
            }
        });
        this.stockJoined = input.getBooleanOr("stock_joined", this.stockJoined);
        this.stockContainers = input.getIntOr("stock_containers", this.stockContainers);
        // what a client is told (getUpdateTag) comes in here too
        input.getIntArray("shown_photos").ifPresent(photos -> this.shownPhotos = photos);
        input.getInt("screen_width").ifPresent(width -> this.rect = new MonitorLayout.Rect(width, input.getIntOr("screen_height", 0)));
        this.on = input.getBooleanOr("on", false);
        this.song = input.getStringOr("visualizer_song", "");
        this.songStarted = input.getLongOr("visualizer_started", 0L);
        this.jukeboxCount = input.getIntOr("visualizer_jukeboxes", 0);
        this.noteCount = input.getIntOr("visualizer_notes", 0);
        if (client && before != this.currentPhoto()) {
            this.previousPhoto = before;
            this.slideChangedAt = this.level.getGameTime();
        }
    }

    /**
     * A client is told what it draws the screen with: its size, whether it is on, the settings, the photos and which is up,
     * the stock items and their counts.
     */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.store("monitor", MonitorSettings.CODEC, this.settings);
        output.putInt("slide", this.slide);
        output.putIntArray("shown_photos", this.photos());
        output.putInt("screen_width", this.rect.width());
        output.putInt("screen_height", this.rect.height());
        output.putBoolean("on", this.on);
        ContainerHelper.saveAllItems(output.child("stock_items"), this.stock.getItems());
        output.store("stock_counts", Codec.LONG.listOf(), Arrays.stream(this.stockCounts).boxed().toList());
        output.putBoolean("stock_joined", this.stockJoined);
        output.putInt("stock_containers", this.stockContainers);
        output.putString("visualizer_song", this.song);
        output.putLong("visualizer_started", this.songStarted);
        output.putInt("visualizer_jukeboxes", this.jukeboxCount);
        output.putInt("visualizer_notes", this.noteCount);
        return output.buildResult();
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Broken: its screen copies of camera photos go with it (they were never prints), its prints drop as a machine's slots do. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        for (int i = 0; i < SLOTS; i++) {
            if (isScreenCopy(this.getItem(i))) {
                this.setItem(i, ItemStack.EMPTY);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }
}
