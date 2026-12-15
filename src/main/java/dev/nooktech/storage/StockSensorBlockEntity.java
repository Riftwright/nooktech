package dev.nooktech.storage;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.block.entity.Named;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.Readout;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Stock Sensor's count: one item set on its screen (a ghost, a copy of one, never taken from the player) and a count.
 * It counts that item across the network of the cable at its back (StockReader: the containers its owner could take
 * from, twice a second, the network walked again every two seconds) and gives a redstone signal - 15 while the network
 * holds fewer than the count, 0 at the count or more ({@link Mode#BELOW}), or a strength in proportion, 15 with none and
 * 0 at the count, rounded ({@link Mode#PROPORTION}). With no item set, or no cable at its back, it gives none.
 * <p>
 * It keeps who set it down (Nookworks' DrawRights.Owned, filled in by Nookworks as for its own blocks), so a stranger's
 * sensor on a cable reaching into a claim counts nothing of the containers there, as a terminal shows nothing of them.
 */
public class StockSensorBlockEntity extends BlockEntity implements MenuProvider, Named, Readout, DrawRights.Owned {
    public static final int DEFAULT_COUNT = 64;
    /** The largest count it takes: a million, more than 128 large chests hold of anything stackable. */
    public static final int MOST = 1_000_000;

    /** How its signal follows the count. */
    public enum Mode {
        /** 15 below the count, 0 at it or above. */
        BELOW,
        /** 15 with none, falling in step to 0 at the count. */
        PROPORTION;

        public static Mode byId(int id) {
            return id == 1 ? PROPORTION : BELOW;
        }
    }

    /** Where it stands, for its screen and Jade. */
    public enum State {
        /** No cable or terminal joined toward its back. */
        NOT_JOINED,
        /** No item set to count. */
        NO_FILTER,
        /** Fewer than the count on the network. */
        BELOW,
        /** The count or more. */
        ENOUGH,
        /** Fewer than the count in the part of its network that is loaded: its signal stays as it was. */
        PART_AWAY;

        public static State byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : NOT_JOINED;
        }

        public MachineStatus.Tone tone() {
            return switch (this) {
                case NOT_JOINED, PART_AWAY -> MachineStatus.Tone.WARN;
                case NO_FILTER -> MachineStatus.Tone.QUIET;
                case BELOW -> MachineStatus.Tone.BAD;
                case ENOUGH -> MachineStatus.Tone.GOOD;
            };
        }
    }

    private final SimpleContainer filter = new SimpleContainer(1) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            StockSensorBlockEntity.this.settingsChanged();
        }
    };
    private final StockReader reader = new StockReader();
    private int count = DEFAULT_COUNT;
    private Mode mode = Mode.BELOW;
    private StockMatch match = StockMatch.WEAR_IGNORED;
    private int signal;
    private long held;
    private State state = State.NOT_JOINED;
    /** Counted again on its next tick, not at its next beat: its settings changed, or the world beside it. */
    private boolean soon = true;
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();

    public StockSensorBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.STOCK_SENSOR.get(), pos, state);
    }

    // ---------------------------------------------------------------- what it counts

    /** Its item: a ghost slot, set and cleared on its screen. */
    public SimpleContainer filterSlot() {
        return this.filter;
    }

    public ItemStack filter() {
        return this.filter.getItem(0);
    }

    /** Sets its item to a copy of one of {@code stack} (empty clears it). */
    public void setFilter(ItemStack stack) {
        this.filter.setItem(0, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    public int count() {
        return this.count;
    }

    public void setCount(int count) {
        int next = Math.clamp(count, 1, MOST);
        if (next != this.count) {
            this.count = next;
            this.settingsChanged();
        }
    }

    public Mode mode() {
        return this.mode;
    }

    public void setMode(Mode mode) {
        if (mode != this.mode) {
            this.mode = mode;
            this.settingsChanged();
        }
    }

    /** What counts as its item: wear ignored, exact, or the item alone. */
    public StockMatch match() {
        return this.match;
    }

    public void setMatch(StockMatch match) {
        if (match != this.match) {
            this.match = match;
            this.settingsChanged();
        }
    }

    /** The signal it gives now, on every side, and a comparator reads off it. */
    public int signal() {
        return this.signal;
    }

    /** How many of its item its network held when it last counted. */
    public long held() {
        return this.held;
    }

    public State state() {
        return this.state;
    }

    /** The containers it counted in, when it last walked its network. */
    public int containers() {
        return this.reader.containers();
    }

    /** For tests: the containers it is to take for out of the loaded world (null: none). */
    public void useTestAway(@Nullable Predicate<BlockPos> away) {
        this.reader.useTestAway(away);
        this.soon = true;
    }

    private void settingsChanged() {
        this.soon = true;
        this.setChanged();
    }

    /**
     * Turned to face another way (the Wrench): its back is against something else now, so its network is walked and
     * counted again at once, whatever was there (r24 review, Gemini's suggestion 3: it read the old one for a while).
     */
    public void turned() {
        this.reader.forget();
        this.soon = true;
    }

    /** Something beside it changed: a cable laid or cut at its back, and its network is walked and counted again at once. */
    public void lookAgain() {
        if (this.level != null && this.reader.besideChanged(this.level, this.worldPosition, this.getBlockState())) {
            this.soon = true;
        }
    }

    /**
     * The strength it gives with {@code held} of its item on the network, its count {@code count}: below it, 15, else 0;
     * in proportion, 15 with none, 0 at the count or more, and between in step, rounded.
     */
    public static int strength(long held, int count, Mode mode) {
        if (held >= count) {
            return 0;
        }
        if (mode == Mode.BELOW) {
            return 15;
        }
        return (int) Math.clamp(Math.round(15.0 * (count - Math.max(0, held)) / count), 0, 15);
    }

    // ---------------------------------------------------------------- counting

    public static void serverTick(Level level, BlockPos pos, BlockState state, StockSensorBlockEntity sensor) {
        // its beat spread by where it stands, so a wall of sensors does not all count on one tick
        if (sensor.soon || Math.floorMod(level.getGameTime() + pos.hashCode(), StockReader.COUNT_EVERY) == 0) {
            sensor.soon = false;
            sensor.work((ServerLevel) level, pos, state);
        }
    }

    /** What it held, of which item, count and match, when it last read short: the restock is judged against it. Not saved. */
    private record Short(ItemStack item, int count, StockMatch match, long held) {
        boolean matches(ItemStack now, int count, StockMatch match) {
            return ItemStack.isSameItemSameComponents(this.item, now) && this.count == count && this.match == match;
        }
    }

    private @Nullable Short short_;

    private void work(ServerLevel level, BlockPos pos, BlockState blockState) {
        ItemStack item = this.filter();
        long[] counts = this.reader.count(level, pos, blockState, this, List.of(item), List.of(this.match));
        this.held = item.isEmpty() ? 0 : counts[0];
        if (!this.reader.joined()) {
            this.state = State.NOT_JOINED;
        } else if (item.isEmpty()) {
            this.state = State.NO_FILTER;
        } else if (this.held < this.count && !this.reader.whole()) {
            // part of its network out of the loaded world: what is there is not known, and a store left behind is not an
            // empty one. Its signal stays as it was till it is all seen again (the review of 2026-12-14, 03-6)
            this.state = State.PART_AWAY;
            return;
        } else {
            this.state = this.held < this.count ? State.BELOW : State.ENOUGH;
        }
        if (this.state == State.BELOW) {
            this.short_ = new Short(item.copy(), this.count, this.match, this.held);
        }
        int next = this.state == State.BELOW || this.state == State.ENOUGH ? strength(this.held, this.count, this.mode) : 0;
        if (next != this.signal) {
            // a "below" signal stopped by the stock come back - more of the same item held than while it was short, its
            // count and match as they were (not its item cleared, its cable cut, its count lowered): something its owner
            // set up made up what ran short - the quest book's restock
            if (this.mode == Mode.BELOW && this.signal > 0 && next == 0 && this.state == State.ENOUGH && this.short_ != null
                    && this.short_.matches(item, this.count, this.match) && this.held > this.short_.held()) {
                dev.nooktech.advancement.TecTriggers.didOwner(level, this.owner(), dev.nooktech.advancement.TecTriggers.SENSOR_RESTOCKED);
            }
            this.signal = next;
            this.setChanged();
            boolean lit = next > 0;
            if (blockState.getValue(StockSensorBlock.LIT) != lit) {
                level.setBlock(pos, blockState.setValue(StockSensorBlock.LIT, lit), Block.UPDATE_ALL);
            }
            level.updateNeighborsAt(pos, blockState.getBlock());
            level.updateNeighbourForOutputSignal(pos, blockState.getBlock());
        }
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

    // ---------------------------------------------------------------- its screen and Jade

    /** Its status line: what it counts and how many there are of the count, or why it counts nothing. */
    public static Component line(State state, ItemStack item, long held, int count) {
        return switch (state) {
            case NOT_JOINED -> Component.translatable("gui.nooktech.stock_sensor.status.not_joined");
            case NO_FILTER -> Component.translatable("gui.nooktech.stock_sensor.status.no_filter");
            case PART_AWAY -> Component.translatable("gui.nooktech.stock_sensor.status.part_away");
            case BELOW, ENOUGH -> Component.translatable(state == State.BELOW ? "gui.nooktech.stock_sensor.status.below"
                    : "gui.nooktech.stock_sensor.status.enough", item.getHoverName(), TecText.number(held), TecText.number(count));
        };
    }

    /** What Jade shows of it (Nookworks' plugin reads it): its status in its tone, then the signal it gives and how. */
    @Override
    public void readout(Consumer<Component> lines) {
        lines.accept(line(this.state, this.filter(), this.held, this.count).copy().withColor(TecText.colour(this.state.tone())));
        lines.accept(Component.translatable(this.mode == Mode.BELOW ? "gui.nooktech.stock_sensor.jade.below" : "gui.nooktech.stock_sensor.jade.proportion",
                this.signal).withColor(TecText.QUIET));
    }

    @Override
    public Component getDisplayName() {
        return this.getName();
    }

    /**
     * Its place, for the client's menu, whichever way the screen is opened: a spectator's click opens it with no writer of
     * its own, and the client, reading a place that was never sent, was disconnected (r21 review, T01-1, X05-1).
     */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.worldPosition);
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new StockSensorMenu(containerId, inventory, this);
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("filter"), this.filter.getItems());
        output.putInt("count", this.count);
        output.putBoolean("proportional", this.mode == Mode.PROPORTION);
        output.putInt("match_mode", this.match.id());
        output.putInt("signal", this.signal);
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.filter.getItems().set(0, ItemStack.EMPTY);
        input.child("filter").ifPresent(saved -> ContainerHelper.loadAllItems(saved, this.filter.getItems()));
        this.count = Math.clamp(input.getIntOr("count", DEFAULT_COUNT), 1, MOST);
        this.mode = input.getBooleanOr("proportional", false) ? Mode.PROPORTION : Mode.BELOW;
        this.match = StockMatch.byId(input.getIntOr("match_mode", 0));
        this.signal = Math.clamp(input.getIntOr("signal", 0), 0, 15);
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        this.soon = true;
    }
}
