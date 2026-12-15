package dev.nooktech.conveyor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.hopper.LongHopperOutletBlockEntity;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.block.entity.Named;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.sorter.SorterSettings;
import dev.nookworks.sorter.SorterTags;
import dev.nookworks.sorter.SorterTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import dev.nooktech.registry.TecItems;

/**
 * A Sorting Tunnel's sorting (SortingTunnelBlock), on top of the belt it is: a list for its right and one for its left,
 * ghosts as a Nookworks sorter's filter, nine each ({@link #LIST}), each entry matched as the sorter it follows matches (Nookworks' SorterSettings: the same item, components
 * aside - or, on the Precision Sorting Tunnel with Exact on, the same condition too - and a tag or a mod entry catching
 * everything in it). An item either list catches is turned aside as it comes in, round a quarter circle to that side's
 * outlet (ConveyorBeltBlockEntity's way out of a side), and goes out there: onto a belt running beside it, which carries
 * it on; into the chest, hopper or machine standing there; else, with nothing there, off the side, dropping as an item
 * - as Nookworks' sorters throw onto open ground. What neither list catches rides through; one caught by both goes right.
 * Either list may be set to Exclude (the user, 2026-11-25: 「石炭だけ直進、それ以外は左へ。みたいな仕分けができない」, on both
 * tunnels): then what it does not name goes that way, and what it names does not - an empty list so set takes all.
 * <p>
 * Where it goes cannot take it - a belt beside piled up as a Long Hopper outlet counts a pile, a full container, a block
 * standing there, a belt running into its side - it is held at the tunnel's entrance, on the belt before it, and the
 * entrance stays shut behind it until its side can take it ({@link Hold}), so the line backs up and nothing is ever let
 * through that was set to go aside (the user: 「意図しないアイテムが流れていって意図しない機械やラインに入ってしまう方が詰まり
 * ますし、修理も大変」). A redstone signal shuts its entrance as well (its redstone mode, Nookworks', Settings tab), and
 * driven backward it lets nothing in: it sorts only the way it was laid.
 * <p>
 * Saved: {@code right_list}, {@code left_list}, {@code right_exclude}, {@code left_exclude}, {@code exact},
 * {@code redstone_mode}; told to the client with what it
 * holds back and why, so the client carries what it turns aside round its way out and holds at its entrance what it
 * holds.
 */
public class SortingTunnelBlockEntity extends ConveyorBeltBlockEntity implements MenuProvider, Named {
    /**
     * Entries in each list, on both tunnels: nine, the Item Sorter's filter - two lists hold the Precision Sorter's
     * eighteen between them, and the Precision's tag and mod entries reach further than an item's. Two lists of eighteen
     * made its screen 255 px tall, past the 240 the game's smallest window shows (the Precision Sorter's is 232).
     */
    public static final int LIST = 9;
    /** Ticks between looks at whether what it holds back can go now. */
    private static final int LOOK_EVERY = 4;
    /** How near its entrance what it holds back lies, its middle from the entrance's: a quarter block and a little. */
    private static final double AT_ENTRANCE = 0.4;
    /** Matching for the Sorting Tunnel, as the Item Sorter's: no switches. */
    private static final SorterSettings PLAIN = new SorterSettings();

    /** Why its entrance is shut, if it is. */
    public enum Hold {
        /** Open: what comes lets itself in. */
        NONE,
        /** An item for its right waits: the right side cannot take it now. */
        RIGHT,
        /** An item for its left waits. */
        LEFT,
        /** Its redstone mode stops it. */
        STOPPED,
        /** Its run is driven backward: it sorts only the way it was laid. */
        BACKWARD;

        static Hold byName(String name) {
            for (Hold hold : values()) {
                if (hold.name().equalsIgnoreCase(name)) {
                    return hold;
                }
            }
            return NONE;
        }
    }

    private final SimpleContainer right = this.list();
    private final SimpleContainer left = this.list();
    /** Its Exact switch (MATCH_COMPONENTS), the Precision Sorting Tunnel's; the other switches stay off. */
    private final SorterSettings settings = new SorterSettings();
    private RedstoneMode redstone = RedstoneMode.DEFAULT;
    /** Whether each list is set to Exclude: what it does not name goes that way. */
    private boolean rightExclude;
    private boolean leftExclude;
    private Hold hold = Hold.NONE;
    /** What waits at its entrance for its side (a copy): shown on its screen and in Jade. */
    private ItemStack waiting = ItemStack.EMPTY;

    public SortingTunnelBlockEntity(BlockPos pos, BlockState state) {
        this(TecBlockEntities.SORTING_TUNNEL.get(), pos, state);
    }

    /** A tunnel of another kind on its belt and outlets: the Splitter Tunnels ({@link SplitterTunnelBlockEntity}). */
    protected SortingTunnelBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private SimpleContainer list() {
        return new SimpleContainer(LIST) {
            @Override
            public void setChanged() {
                super.setChanged();
                SortingTunnelBlockEntity.this.listsChanged();
            }
        };
    }

    /** A list or a switch changed: saved, and told to the client, which turns aside what it does. */
    protected void listsChanged() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public SorterTier tier() {
        return this.getBlockState().getBlock() instanceof SortingTunnelBlock tunnel ? tunnel.tier : SorterTier.ITEM;
    }

    /** Its right list (ghosts). */
    public Container rightList() {
        return this.right;
    }

    /** Its left list (ghosts). */
    public Container leftList() {
        return this.left;
    }

    public SorterSettings settings() {
        return this.settings;
    }

    /** Whether its Exact switch is on: the Precision Sorting Tunnel's, as the Precision Sorter's. */
    public boolean exact() {
        return this.tier().configurable && this.settings.get(SorterSettings.MATCH_COMPONENTS);
    }

    /** Its Exact switch thrown (the Precision Sorting Tunnel's only). */
    public void toggleExact() {
        if (this.tier().configurable) {
            this.settings.toggle(SorterSettings.MATCH_COMPONENTS);
            this.listsChanged();
        }
    }

    /** Whether its right list, or its left, is set to Exclude. */
    public boolean excludes(boolean right) {
        return right ? this.rightExclude : this.leftExclude;
    }

    /** Its right list's Exclude switch thrown, or its left's. */
    public void toggleExclude(boolean right) {
        if (right) {
            this.rightExclude = !this.rightExclude;
        } else {
            this.leftExclude = !this.leftExclude;
        }
        this.listsChanged();
    }

    public RedstoneMode redstoneMode() {
        return this.redstone;
    }

    public void setRedstoneMode(RedstoneMode mode) {
        this.redstone = mode;
        this.setChanged();
    }

    /** Why its entrance is shut, or NONE. */
    public Hold hold() {
        return this.hold;
    }

    /** What waits at its entrance for its side, or nothing. */
    public ItemStack waiting() {
        return this.waiting;
    }

    // ---- sorting ----

    /** Which side {@code stack} goes out at - its right, its left - or null to ride through. Right first. */
    public @Nullable Direction route(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (this.catches(this.right, stack) != this.rightExclude) {
            return this.facing().getClockWise();
        }
        return this.catches(this.left, stack) != this.leftExclude ? this.facing().getCounterClockWise() : null;
    }

    /** Whether {@code list} catches {@code stack}, as the sorter it follows matches. */
    public boolean catches(Container list, ItemStack stack) {
        SorterSettings rules = this.tier().configurable ? this.settings : PLAIN;
        int size = Math.min(LIST, list.getContainerSize());
        for (int i = 0; i < size; i++) {
            if (rules.matches(stack, list.getItem(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * What its lists turn aside, carried forward: an item one catches. Driven backward, nothing. Each item it turns aside
     * is counted once to its owner (TecStats#ITEMS_SORTED), by the entity, as it first rides its way out.
     */
    @Override
    protected @Nullable Direction aside(Entity entity, int sign) {
        Direction side = sign > 0 && entity instanceof ItemEntity item ? this.route(item.getItem()) : null;
        if (side != null && this.level instanceof ServerLevel server && this.sorted.add(entity.getId())) {
            if (this.sorted.size() > SORTED_KEPT) {
                this.sorted.clear();
                this.sorted.add(entity.getId());
            }
            dev.nooktech.advancement.TecStats.credit(server, this.owner(), dev.nooktech.advancement.TecStats.ITEMS_SORTED,
                    ((ItemEntity) entity).getItem().getCount());
        }
        return side;
    }

    /** The items it has counted as turned aside, by entity id (not saved: an id is the session's). */
    private final java.util.Set<Integer> sorted = new java.util.HashSet<>();
    /** How many ids it keeps before it starts afresh: far more than ride through it at once. */
    private static final int SORTED_KEPT = 512;

    @Override
    protected boolean handsDown() {
        return false;
    }

    /**
     * Whether {@code entity}, coming from the belt before it, comes in: not while its entrance is shut; else, an item for
     * one of its sides only if that side can take it now ({@link #takes}) - one that cannot shuts the entrance, held
     * before it ({@link Hold}). On the client, as the server last told it.
     */
    @Override
    protected boolean admits(Level level, Entity entity, int sign) {
        if (sign < 0) {
            return false;
        }
        if (this.hold != Hold.NONE || !(level instanceof ServerLevel server)) {
            return this.hold == Hold.NONE;
        }
        if (!(entity instanceof ItemEntity item)) {
            return true;
        }
        Direction aside = this.sideFor(server, item);
        if (aside == null || this.takes(server, aside, item.getItem())) {
            return true;
        }
        this.holdBack(aside == this.facing().getClockWise() ? Hold.RIGHT : Hold.LEFT, item.getItem());
        return false;
    }

    /**
     * Whether its side {@code aside} can take {@code stack} now: a belt beside it ({@link #sideBelt}) unless what lies
     * where things set on it pile up is pile enough, as a Long Hopper outlet sets no more down onto one then; a container
     * there, or a cart on the rail there or below, if it would take some of it; open ground; not a block standing there,
     * a belt that is no way on, or a rail with no cart - nor a drive meeting that side, whose housing closes the outlet
     * (a Motor's shaft, a Drive Wheel's axle or a line of Shafts, turning its belt as a belt's side is turned: the user,
     * 2026-11-29, a tunnel laid over the belt a Motor drove stopped the line).
     */
    public boolean takes(ServerLevel level, Direction aside, ItemStack stack) {
        BlockPos side = this.worldPosition.relative(aside);
        if (!level.isLoaded(side) || this.driveAt(aside)) {
            return false;
        }
        BlockPos belt = sideBelt(level, this.worldPosition, aside);
        if (belt != null) {
            return !crowded(level, belt);
        }
        if (level.getBlockState(side).getBlock() instanceof ConveyorBeltBlock) {
            return false; // a slope, or a belt running into its side: no way on
        }
        ResourceHandler<ItemResource> handler = this.target(level, 1, aside);
        if (handler != null) {
            // a container in a claim its owner may not break in takes nothing from it (mayHandInto): held, as before a full one
            return ItemUtil.insertItemReturnRemaining(handler, stack.copy(), true, null).getCount() < stack.getCount()
                    && this.mayHandInto(level, 1, aside);
        }
        // a rail there, or below where what it lets go would land, with no cart on it: shut, as before a full chest, till a
        // cart comes (r24 review, CX-04 / GM-02: it let things in to wait at its side's edge, a Splitter Tunnel's kept there
        // for good, piling up)
        return railUnder(level, side) == null && !blocks(level, side);
    }

    /** Whether a drive meets its side {@code aside}, its housing drawn across that outlet (ConveyorBeltBlock#LEFT_DRIVE). */
    public boolean driveAt(Direction aside) {
        BlockState state = this.getBlockState();
        return aside == this.facing().getClockWise() ? state.getValue(ConveyorBeltBlock.RIGHT_DRIVE)
                : aside == this.facing().getCounterClockWise() && state.getValue(ConveyorBeltBlock.LEFT_DRIVE);
    }

    /** The side {@code item}, coming in now, goes out at, or null to ride through: as its lists name it. */
    protected @Nullable Direction sideFor(ServerLevel level, ItemEntity item) {
        return this.route(item.getItem());
    }

    /** The side what waits at its entrance waits for, or null if nothing does any more: as its lists name it now. */
    protected @Nullable Direction heldSide() {
        return this.route(this.waiting);
    }

    /** Whether what lies where things set on the belt at {@code pos} pile up is pile enough to set no more on it (BeltDrop's measure). */
    static boolean crowded(ServerLevel level, BlockPos pos) {
        List<ItemEntity> lying = wayPile(level, pos);
        double stacks = 0;
        for (ItemEntity item : lying) {
            stacks += (double) item.getItem().getCount() / item.getItem().getMaxStackSize();
        }
        return lying.size() >= LongHopperOutletBlockEntity.MOST_LYING_ITEMS || stacks >= LongHopperOutletBlockEntity.MOST_LYING;
    }

    /** Its entrance shut for {@code why}, {@code stack} waiting at it (empty for none); told to the client. */
    protected void holdBack(Hold why, ItemStack stack) {
        if (this.hold != why || !ItemStack.matches(this.waiting, stack)) {
            this.hold = why;
            this.waiting = stack.copy();
            this.listsChanged();
        }
    }

    /** Its entrance open again, and the belts before it and itself woken: what lay still there is work again. */
    private void release(ServerLevel level) {
        this.hold = Hold.NONE;
        this.waiting = ItemStack.EMPTY;
        this.listsChanged();
        long now = level.getGameTime();
        this.droppedOn(now);
        BlockPos behind = ConveyorBeltBlock.previous(level, this.getBlockState(), this.worldPosition);
        if (behind != null && level.getBlockEntity(behind) instanceof ConveyorBeltBlockEntity belt) {
            belt.droppedOn(now);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SortingTunnelBlockEntity tunnel) {
        ConveyorBeltBlockEntity.serverTick(level, pos, state, tunnel);
        if (level instanceof ServerLevel server && !tunnel.isRemoved()) {
            tunnel.watch(server);
        }
    }

    /**
     * Each tick: shut while its redstone mode stops it or its run is driven backward, opened again when neither does;
     * and every few ticks, holding back an item, opened once its side can take it - or once nothing waits at its entrance
     * any more (taken off by hand), what it waited on gone.
     */
    protected void watch(ServerLevel level) {
        Hold stopped = !this.redstone.allows(level.hasNeighborSignal(this.worldPosition)) ? Hold.STOPPED
                : this.speed() < 0 ? Hold.BACKWARD : null;
        if (stopped != null) {
            this.holdBack(stopped, ItemStack.EMPTY);
            return;
        }
        if (this.hold == Hold.STOPPED || this.hold == Hold.BACKWARD) {
            this.release(level);
            return;
        }
        if (this.hold == Hold.NONE || Math.floorMod(level.getGameTime() + this.worldPosition.hashCode(), LOOK_EVERY) != 0) {
            return;
        }
        Direction aside = this.heldSide();
        if (aside == null || this.takes(level, aside, this.waiting) || !this.anyAtEntrance(level)) {
            this.release(level);
        }
    }

    /** Whether an item lies at its entrance, on the belt before it, waiting to come in. */
    private boolean anyAtEntrance(ServerLevel level) {
        Direction back = ConveyorBeltBlock.entrySide(this.getBlockState());
        double x = this.worldPosition.getX() + 0.5 + back.getStepX() * 0.5;
        double z = this.worldPosition.getZ() + 0.5 + back.getStepZ() * 0.5;
        double y = this.worldPosition.getY() + ConveyorBeltBlock.HEIGHT / 16.0;
        AABB near = new AABB(x - AT_ENTRANCE, y - 0.3, z - AT_ENTRANCE, x + AT_ENTRANCE, y + 0.5, z + AT_ENTRANCE);
        return !level.getEntitiesOfClass(ItemEntity.class, near, ItemEntity::isAlive).isEmpty();
    }

    // ---- read ----

    /**
     * What Jade shows of it (and an empty hand's click on a belt says): what holds its entrance shut, loud, first; then
     * its belt's lines - running, still, backed up; then its two lists in short.
     */
    @Override
    public void readout(Consumer<Component> lines) {
        this.readHold(lines);
        super.readout(lines);
        this.readSettings(lines);
    }

    /** What holds its entrance shut, if anything: loud, first. */
    protected void readHold(Consumer<Component> lines) {
        switch (this.hold) {
            case RIGHT, LEFT -> lines.accept(Component.translatable("gui.nooktech.sorting_tunnel.waiting." + this.hold.name().toLowerCase(java.util.Locale.ROOT),
                    this.waiting.getHoverName()).withColor(TecText.WARN));
            case STOPPED -> lines.accept(Component.translatable("gui.nooktech.sorting_tunnel.stopped").withColor(TecText.WARN));
            case BACKWARD -> lines.accept(Component.translatable("gui.nooktech.sorting_tunnel.backward").withColor(TecText.WARN));
            case NONE -> {
            }
        }
    }

    /** What it is set to do, after its belt's lines: its two lists in short. */
    protected void readSettings(Consumer<Component> lines) {
        lines.accept(summary("gui.nooktech.sorting_tunnel.right_list", this.right, this.rightExclude));
        lines.accept(summary("gui.nooktech.sorting_tunnel.left_list", this.left, this.leftExclude));
    }

    /**
     * A list in short: "Right: Iron Ingot, #Iron Ingots and 2 more", or that it is empty; set to Exclude, "Right: all but
     * Coal", or with nothing named "Right: everything".
     */
    private Component summary(String key, Container list, boolean exclude) {
        List<Component> names = new ArrayList<>();
        int size = Math.min(LIST, list.getContainerSize());
        for (int i = 0; i < size; i++) {
            ItemStack entry = list.getItem(i);
            if (!entry.isEmpty()) {
                names.add(entryName(entry));
            }
        }
        if (names.isEmpty()) {
            return Component.translatable(key, Component.translatable(exclude ? "gui.nooktech.sorting_tunnel.list_all"
                    : "gui.nooktech.sorting_tunnel.list_empty")).withColor(TecText.QUIET);
        }
        Component shown = names.size() == 1 ? names.getFirst()
                : Component.translatable("gui.nooktech.sorting_tunnel.list_two", names.get(0), names.get(1));
        if (names.size() > 2) {
            shown = Component.translatable("gui.nooktech.sorting_tunnel.list_more", shown, names.size() - 2);
        }
        if (exclude) {
            shown = Component.translatable("gui.nooktech.sorting_tunnel.list_except", shown);
        }
        return Component.translatable(key, shown).withColor(TecText.QUIET);
    }

    /** A list entry's name: its item's, a tag entry's tag ("#Iron Ingots"), a mod entry's mod ("@Minecraft"). */
    public static Component entryName(ItemStack entry) {
        TagKey<Item> tag = SorterTags.of(entry);
        if (tag != null) {
            return Component.literal("#").append(SorterTags.name(tag));
        }
        String mod = SorterTags.modOf(entry);
        return mod != null ? Component.literal("@" + SorterTags.modName(mod)) : entry.getHoverName();
    }

    // ---- its screen ----

    @Override
    public Component getDisplayName() {
        return this.getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new SortingTunnelMenu(containerId, inventory, this);
    }

    /** The client's stand-in is made from its tier, which shapes the screen, and where it stands. */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeEnum(this.tier());
        buffer.writeBlockPos(this.worldPosition);
    }

    // ---- saved, and told to the client ----

    private static final String RIGHT_KEY = "right_list";
    private static final String LEFT_KEY = "left_list";
    private static final String EXACT_KEY = "exact";
    private static final String RIGHT_EXCLUDE_KEY = "right_exclude";
    private static final String LEFT_EXCLUDE_KEY = "left_exclude";
    private static final String REDSTONE_KEY = "redstone_mode";
    private static final String OVER_BELT_KEY = "over_belt";
    /** Told to the client only: why its entrance is shut, and what waits at it. */
    private static final String HOLD_KEY = "hold";
    private static final String WAITING_KEY = "waiting";

    /**
     * Whether it was laid over a belt, which it covers (SortingTunnelItem): broken by a player it comes off it and the belt
     * stays (SortingTunnelBlock#onDestroyedByPlayer); gone any other way, the belt goes with it ({@link
     * #preRemoveSideEffects}). False for one set on its own, and for one laid over a belt before tunnels kept their belts
     * (the belt given back then). Saved; never in its item.
     */
    private boolean overBelt;
    /** Set as a player breaks it off its belt: the belt stays, so none is dropped. Not saved. */
    private boolean leavingBelt;

    public boolean overBelt() {
        return this.overBelt;
    }

    /** Laid over a belt, which it covers now (SortingTunnelItem); told to its clients, whose breaking it leaves the belt as the server's does. */
    public void setOverBelt(boolean overBelt) {
        this.overBelt = overBelt;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Never in its item: a creative pick of it copies its data, and one set down from that item on its own would leave a
     * belt that never was (the self-review of 2026-11-14). Laid over a belt, SortingTunnelItem sets it after.
     */
    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard(OVER_BELT_KEY);
    }

    /** It is coming off its belt, which stays where it is. */
    void leaveBelt() {
        this.leavingBelt = true;
    }

    /** Gone any way but off its belt by a player's hand (an explosion, a mod clearing it): the belt it covered drops too. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.overBelt && !this.leavingBelt && this.level != null && !this.level.isClientSide()) {
            Block.popResource(this.level, pos, new ItemStack(TecItems.CONVEYOR_BELT.get()));
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.saveLists(output);
        output.putString(REDSTONE_KEY, this.redstone.name());
        if (this.overBelt) {
            output.putBoolean(OVER_BELT_KEY, true);
        }
    }

    private void saveLists(ValueOutput output) {
        ContainerHelper.saveAllItems(output.child(RIGHT_KEY), this.right.getItems());
        ContainerHelper.saveAllItems(output.child(LEFT_KEY), this.left.getItems());
        output.putBoolean(EXACT_KEY, this.settings.get(SorterSettings.MATCH_COMPONENTS));
        output.putBoolean(RIGHT_EXCLUDE_KEY, this.rightExclude);
        output.putBoolean(LEFT_EXCLUDE_KEY, this.leftExclude);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.overBelt = input.getBooleanOr(OVER_BELT_KEY, false);
        // loaded over what it held, not added to it, as Nookworks' sorter loads its filter
        this.right.getItems().clear();
        this.left.getItems().clear();
        input.child(RIGHT_KEY).ifPresent(list -> ContainerHelper.loadAllItems(list, this.right.getItems()));
        input.child(LEFT_KEY).ifPresent(list -> ContainerHelper.loadAllItems(list, this.left.getItems()));
        this.rightExclude = input.getBooleanOr(RIGHT_EXCLUDE_KEY, false);
        this.leftExclude = input.getBooleanOr(LEFT_EXCLUDE_KEY, false);
        if (input.getBooleanOr(EXACT_KEY, false) != this.settings.get(SorterSettings.MATCH_COMPONENTS)) {
            this.settings.toggle(SorterSettings.MATCH_COMPONENTS);
        }
        String mode = input.getStringOr(REDSTONE_KEY, RedstoneMode.DEFAULT.name());
        this.redstone = RedstoneMode.DEFAULT;
        for (RedstoneMode each : RedstoneMode.values()) {
            if (each.name().equals(mode)) {
                this.redstone = each;
            }
        }
        input.getString(HOLD_KEY).ifPresent(name -> this.hold = Hold.byName(name));
        input.read(WAITING_KEY, ItemStack.OPTIONAL_CODEC).ifPresent(stack -> this.waiting = stack);
    }

    /**
     * The belt's speed, its lists and switch, what holds its entrance shut, and whether it covers a belt, for the client:
     * broken there, the client leaves the belt as the server will, not air for a moment (the self-review of 2026-11-14).
     */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        this.saveLists(output);
        output.putBoolean(OVER_BELT_KEY, this.overBelt);
        output.putString(HOLD_KEY, this.hold.name());
        output.store(WAITING_KEY, ItemStack.OPTIONAL_CODEC, this.waiting);
        tag.merge(output.buildResult());
        return tag;
    }
}
